from __future__ import annotations

import asyncio
import logging
import random
import time
from dataclasses import dataclass
from typing import Generic, TypeVar

from google import genai
from google.genai import errors, types
from pydantic import BaseModel, ValidationError

from app.config import settings
from app.schemas import CodeAssistantResponse

logger = logging.getLogger(__name__)

T = TypeVar("T", bound=BaseModel)

# Retryable HTTP status codes from Gemini API
RETRYABLE_STATUS_CODES = {429, 500, 502, 503, 504}

DEFAULT_SYSTEM_INSTRUCTION = (
    "You are VibeX, an accurate engineering and reasoning assistant. "
    "Double-check all math, logic, edge cases, and code syntax before replying. "
    "Respond strictly as valid JSON matching the requested schema."
)

__all__ = [
    "CodeAssistantResponse",
    "LLMResult",
    "LLMService",
    "LLMServiceError",
    "RETRYABLE_STATUS_CODES",
    "get_llm_service",
]


@dataclass(frozen=True)
class LLMResult(Generic[T]):
    """Returned to routes so request_logs can persist latency and fallback telemetry."""

    data: T
    model_used: str
    latency_ms: int
    attempts: int
    fallback_used: bool
    input_tokens: int | None = None
    output_tokens: int | None = None


class LLMServiceError(Exception):
    """Raised when both primary and fallback models fail or a non-retryable error occurs."""

    def __init__(
        self,
        message: str,
        *,
        error_code: str = "llm_error",
        status_code: int = 502,
        attempts: int = 0,
        fallback_used: bool = False,
    ) -> None:
        super().__init__(message)
        self.error_code = error_code
        self.status_code = status_code
        self.attempts = attempts
        self.fallback_used = fallback_used


def _strip_code_fences(raw_text: str) -> str:
    cleaned = raw_text.strip()
    if cleaned.startswith("```"):
        lines = cleaned.splitlines()
        if lines and lines[0].startswith("```"):
            lines = lines[1:]
        if lines and lines[-1].strip() == "```":
            lines = lines[:-1]
        cleaned = "\n".join(lines).strip()
    return cleaned


class LLMService:
    """Hardened async google-genai client with jittered backoff, RetryInfo parsing, and failover."""

    def __init__(
        self,
        api_key: str,
        primary_model: str = "gemini-3.8-flash",
        fallback_model: str = "gemini-3.5-flash-lite",
        max_retries: int = 3,
        base_delay_s: float = 1.0,
        max_retry_wait_s: float = 8.0,
        request_timeout_s: float = 20.0,
        client: genai.Client | None = None,
    ) -> None:
        self._api_key = api_key.strip()
        self._client: genai.Client | None = client
        self.primary_model = primary_model
        self.fallback_model = fallback_model
        self.max_retries = max(1, max_retries)
        self.base_delay_s = base_delay_s
        self.max_retry_wait_s = max_retry_wait_s
        self.request_timeout_s = request_timeout_s

    @property
    def is_configured(self) -> bool:
        return bool(self._api_key or self._client is not None)

    @property
    def model_name(self) -> str:
        return self.primary_model

    def _get_client(self) -> genai.Client:
        if self._client is not None:
            return self._client
        if not self._api_key:
            raise LLMServiceError(
                "GEMINI_API_KEY is not configured on the server.",
                error_code="llm_not_configured",
                status_code=503,
            )
        self._client = genai.Client(api_key=self._api_key)
        return self._client

    async def aclose(self) -> None:
        """Close underlying async HTTP sessions cleanly on FastAPI shutdown."""
        if self._client is not None:
            await self._client.aio.aclose()

    def _compute_backoff(self, attempt: int, err: Exception | None = None) -> float:
        """
        Exponential backoff with full jitter: prevents thundering-herd retries.
        Respects server-provided RetryInfo.retryDelay when small enough to fit
        within our request latency budget; otherwise lets the caller fail over.
        """
        server_delay = self._extract_retry_delay(err)
        if server_delay is not None and server_delay <= self.max_retry_wait_s:
            return server_delay + random.uniform(0.1, 0.4)

        exp_delay = self.base_delay_s * (2**attempt)
        jitter = random.uniform(0.0, 0.5)
        return min(exp_delay + jitter, self.max_retry_wait_s)

    @staticmethod
    def _extract_retry_delay(err: Exception | None) -> float | None:
        """Parse google.rpc.RetryInfo.retryDelay (e.g., '4s') from APIError details."""
        if not isinstance(err, errors.APIError) or not isinstance(err.details, dict):
            return None
        details = err.details.get("error", {}).get("details", [])
        for item in details:
            if item.get("@type") == "type.googleapis.com/google.rpc.RetryInfo":
                raw = str(item.get("retryDelay", "")).rstrip("s")
                try:
                    return float(raw)
                except ValueError:
                    return None
        return None

    @staticmethod
    def _is_quota_exhausted(err: errors.APIError) -> bool:
        """Distinguish hard daily/plan quota exhaustion from temporary RPM bursts."""
        msg = (getattr(err, "message", None) or str(err)).lower()
        return err.code == 429 and "quota" in msg and "exceeded" in msg

    async def _call_model_with_retries(
        self,
        model: str,
        prompt: str,
        response_schema: type[T],
        system_instruction: str | None,
        temperature: float,
    ) -> tuple[T, int, int | None, int | None]:
        """Execute a single model with bounded retries and strict Pydantic validation."""
        client = self._get_client()
        config = types.GenerateContentConfig(
            system_instruction=system_instruction,
            temperature=temperature,
            response_mime_type="application/json",
            response_schema=response_schema,
        )

        last_error: Exception | None = None

        for attempt in range(self.max_retries):
            try:
                response = await asyncio.wait_for(
                    client.aio.models.generate_content(
                        model=model,
                        contents=prompt,
                        config=config,
                    ),
                    timeout=self.request_timeout_s,
                )

                raw_text = getattr(response, "text", None) or ""
                if not raw_text.strip():
                    raise ValueError(f"Empty response text returned by {model}")

                # Explicitly validate JSON against the Pydantic schema
                parsed = response_schema.model_validate_json(_strip_code_fences(raw_text))

                usage = getattr(response, "usage_metadata", None)
                in_tokens = getattr(usage, "prompt_token_count", None)
                out_tokens = getattr(usage, "candidates_token_count", None)
                return parsed, attempt + 1, in_tokens, out_tokens

            except errors.APIError as e:
                last_error = e
                # Fail fast on 400/401/403 (bad request or invalid key) — retrying won't help
                if e.code not in RETRYABLE_STATUS_CODES:
                    logger.error("Non-retryable Gemini APIError (%s) on %s: %s", e.code, model, e)
                    raise

                # If daily quota is completely exhausted, skip waiting and fail over immediately
                if self._is_quota_exhausted(e):
                    logger.warning("Quota exhausted on %s; failing over immediately.", model)
                    raise

                if attempt < self.max_retries - 1:
                    server_delay = self._extract_retry_delay(e)
                    if server_delay is not None and server_delay > self.max_retry_wait_s:
                        logger.warning(
                            "Server retryDelay (%.1fs) exceeds budget (%.1fs) on %s; failing over.",
                            server_delay,
                            self.max_retry_wait_s,
                            model,
                        )
                        raise
                    delay = self._compute_backoff(attempt, e)
                    logger.warning(
                        "Retryable Gemini APIError (%s) on %s (attempt %d/%d); retrying in %.2fs",
                        e.code,
                        model,
                        attempt + 1,
                        self.max_retries,
                        delay,
                    )
                    await asyncio.sleep(delay)

            except (asyncio.TimeoutError, ValidationError, ValueError) as e:
                last_error = e
                if attempt < self.max_retries - 1:
                    delay = self._compute_backoff(attempt, e)
                    logger.warning(
                        "%s on %s (attempt %d/%d); retrying in %.2fs",
                        type(e).__name__,
                        model,
                        attempt + 1,
                        self.max_retries,
                        delay,
                    )
                    await asyncio.sleep(delay)

        assert last_error is not None
        raise last_error

    async def generate_structured(
        self,
        prompt: str,
        response_schema: type[T] = CodeAssistantResponse,  # type: ignore[assignment]
        system_instruction: str | None = DEFAULT_SYSTEM_INSTRUCTION,
        temperature: float = 0.2,
    ) -> LLMResult[T]:
        """Try primary_model with retries, then automatically fail over to fallback_model."""
        started = time.perf_counter()
        total_attempts = 0
        primary_error: Exception | None = None

        try:
            data, attempts, in_tokens, out_tokens = await self._call_model_with_retries(
                model=self.primary_model,
                prompt=prompt,
                response_schema=response_schema,
                system_instruction=system_instruction,
                temperature=temperature,
            )
            return LLMResult(
                data=data,
                model_used=self.primary_model,
                latency_ms=int((time.perf_counter() - started) * 1000),
                attempts=attempts,
                fallback_used=False,
                input_tokens=in_tokens,
                output_tokens=out_tokens,
            )
        except LLMServiceError:
            raise
        except errors.APIError as e:
            if e.code not in RETRYABLE_STATUS_CODES:
                raise LLMServiceError(
                    f"Fatal Gemini API error ({e.code}) on {self.primary_model}.",
                    error_code=f"api_error_{e.code}",
                    status_code=502 if e.code in (401, 403) else 400,
                    attempts=1,
                ) from e
            primary_error = e
            total_attempts += 1 if self._is_quota_exhausted(e) else self.max_retries
        except Exception as e:
            primary_error = e
            total_attempts += self.max_retries

        logger.warning(
            "Primary model %s failed (%s); failing over to %s",
            self.primary_model,
            type(primary_error).__name__,
            self.fallback_model,
        )

        if not self.fallback_model or self.fallback_model == self.primary_model:
            self._raise_classified(primary_error, total_attempts)

        try:
            data, fb_attempts, in_tokens, out_tokens = await self._call_model_with_retries(
                model=self.fallback_model,
                prompt=prompt,
                response_schema=response_schema,
                system_instruction=system_instruction,
                temperature=temperature,
            )
            return LLMResult(
                data=data,
                model_used=self.fallback_model,
                latency_ms=int((time.perf_counter() - started) * 1000),
                attempts=total_attempts + fb_attempts,
                fallback_used=True,
                input_tokens=in_tokens,
                output_tokens=out_tokens,
            )
        except Exception as fallback_error:
            total_attempts += self.max_retries
            self._raise_classified(fallback_error, total_attempts, fallback_used=True)

    @staticmethod
    def _raise_classified(
        err: Exception | None,
        attempts: int,
        fallback_used: bool = False,
    ) -> None:
        if isinstance(err, LLMServiceError):
            raise err
        if isinstance(err, (ValidationError, ValueError)):
            raise LLMServiceError(
                "All models failed: output did not satisfy the required JSON schema.",
                error_code="schema_validation_failed",
                status_code=502,
                attempts=attempts,
                fallback_used=fallback_used,
            ) from err
        if isinstance(err, asyncio.TimeoutError):
            raise LLMServiceError(
                "All models failed: upstream LLM request timed out.",
                error_code="upstream_timeout",
                status_code=504,
                attempts=attempts,
                fallback_used=fallback_used,
            ) from err
        if isinstance(err, errors.APIError) and err.code == 429:
            raise LLMServiceError(
                "All models failed: upstream LLM quota or rate limit exceeded.",
                error_code="upstream_rate_limit",
                status_code=429,
                attempts=attempts,
                fallback_used=fallback_used,
            ) from err
        raise LLMServiceError(
            "All models failed: unable to generate a response from the LLM provider.",
            error_code="upstream_unavailable",
            status_code=502,
            attempts=attempts,
            fallback_used=fallback_used,
        ) from err


_default_llm: LLMService | None = None


def get_llm_service() -> LLMService:
    global _default_llm
    if _default_llm is None:
        _default_llm = LLMService(
            api_key=settings.gemini_api_key,
            primary_model=settings.gemini_model,
            fallback_model=settings.gemini_fallback_model,
            max_retries=settings.gemini_max_retries,
            base_delay_s=settings.gemini_base_delay_seconds,
            max_retry_wait_s=settings.gemini_max_retry_wait_seconds,
            request_timeout_s=settings.gemini_timeout_seconds,
        )
    return _default_llm
