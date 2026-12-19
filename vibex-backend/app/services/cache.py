from __future__ import annotations

import hashlib
import logging
import threading
import time
from dataclasses import dataclass

import redis.asyncio as redis
from pydantic import ValidationError
from redis.exceptions import RedisError

from app.config import settings
from app.schemas import StructuredAnswer

logger = logging.getLogger(__name__)

# Atomic fixed-window counter: increments key and sets TTL only on first creation.
# Returns [current_count, remaining_ttl_seconds].
_RATE_LIMIT_LUA = """
local current = redis.call("INCR", KEYS[1])
if current == 1 then
    redis.call("EXPIRE", KEYS[1], ARGV[1])
end
local ttl = redis.call("TTL", KEYS[1])
return {current, ttl}
"""


@dataclass(frozen=True)
class RateLimitResult:
    allowed: bool
    limit: int
    remaining: int
    reset_in_s: int


def hash_prompt(prompt: str) -> str:
    return hashlib.sha256(prompt.encode("utf-8")).hexdigest()


class CacheService:
    """Async Upstash Redis cache & atomic Lua fixed-window rate limiter with fail-open fallback."""

    def __init__(self, redis_url: str = "", default_ttl_s: int = 3600) -> None:
        self.default_ttl_s = default_ttl_s
        self._lock = threading.Lock()
        self._mem_cache: dict[str, tuple[float, str]] = {}
        self._mem_counters: dict[str, tuple[float, int]] = {}
        self._client: redis.Redis | None = None
        self._rate_limit_script = None

        cleaned_url = redis_url.strip()
        if cleaned_url:
            # Upstash uses TLS (rediss://...); decode_responses returns str instead of bytes
            self._client = redis.from_url(
                cleaned_url,
                decode_responses=True,
                socket_connect_timeout=3,
                socket_timeout=3,
            )
            self._rate_limit_script = self._client.register_script(_RATE_LIMIT_LUA)

    @property
    def backend_name(self) -> str:
        return "upstash-redis" if self._client is not None else "in-memory-fallback"

    async def aclose(self) -> None:
        """Close the Redis connection pool cleanly on FastAPI shutdown."""
        if self._client is not None:
            await self._client.aclose()

    async def ping(self) -> bool:
        """Lightweight connectivity check for GET /health."""
        if self._client is None:
            return True
        try:
            return bool(await self._client.ping())
        except RedisError:
            return False

    @staticmethod
    def build_prompt_key(
        prompt: str,
        model: str,
        system_instruction: str | None = None,
        temperature: float | None = None,
    ) -> str:
        """Normalize whitespace/case and hash the prompt into a fixed-length key."""
        normalized = " ".join(prompt.strip().lower().split())
        parts = [normalized]
        if system_instruction:
            parts.append(" ".join(system_instruction.strip().lower().split()))
        if temperature is not None:
            parts.append(f"t={round(temperature, 2)}")
        digest = hashlib.sha256("|".join(parts).encode("utf-8")).hexdigest()
        return f"cache:v1:{model}:{digest}"

    async def get_cached_json(self, key: str) -> str | None:
        """Fetch cached JSON string; fail open (return None) if Redis is unreachable."""
        if self._client is not None:
            try:
                return await self._client.get(key)
            except RedisError as exc:
                logger.warning("Redis GET failed for %s (failing open): %s", key, exc)
                return None

        with self._lock:
            entry = self._mem_cache.get(key)
            if entry is None:
                return None
            expires_at, stored = entry
            if expires_at > time.monotonic():
                return stored
            self._mem_cache.pop(key, None)
            return None

    async def set_cached_json(
        self,
        key: str,
        payload_json: str,
        ttl_s: int | None = None,
    ) -> None:
        """Store validated JSON response with a TTL."""
        ttl = ttl_s or self.default_ttl_s
        if self._client is not None:
            try:
                await self._client.set(key, payload_json, ex=ttl)
            except RedisError as exc:
                logger.warning("Redis SET failed for %s: %s", key, exc)
            return

        with self._lock:
            if len(self._mem_cache) >= 512:
                now = time.monotonic()
                expired = [k for k, (exp, _) in self._mem_cache.items() if exp <= now]
                for k in expired:
                    self._mem_cache.pop(k, None)
            self._mem_cache[key] = (time.monotonic() + ttl, payload_json)

    async def get_cached_answer(self, key: str) -> StructuredAnswer | None:
        """Fetch and validate cached JSON against StructuredAnswer; discard malformed entries."""
        raw = await self.get_cached_json(key)
        if not raw:
            return None
        try:
            return StructuredAnswer.model_validate_json(raw)
        except ValidationError:
            logger.warning("Discarding invalid cached entry for key=%s", key[:32])
            if self._client is not None:
                try:
                    await self._client.delete(key)
                except RedisError:
                    pass
            else:
                with self._lock:
                    self._mem_cache.pop(key, None)
            return None

    async def set_cached_answer(
        self,
        key: str,
        answer: StructuredAnswer,
        ttl_s: int | None = None,
    ) -> None:
        await self.set_cached_json(key, answer.model_dump_json(), ttl_s=ttl_s)

    async def check_rate_limit(
        self,
        user_id: int | str,
        limit: int = 20,
        window_s: int = 3600,
        scope: str = "user",
    ) -> RateLimitResult:
        """
        Enforce per-user (or per-scope/IP) request limits atomically via Lua script.
        Fails open on Redis outages so users aren't blocked by cache downtime.
        """
        key = f"ratelimit:v1:{scope}:{user_id}"
        if self._rate_limit_script is not None:
            try:
                count, ttl = await self._rate_limit_script(keys=[key], args=[window_s])
                count = int(count)
                ttl = max(int(ttl), 0)
                allowed = count <= limit
                remaining = max(limit - count, 0)
                return RateLimitResult(
                    allowed=allowed,
                    limit=limit,
                    remaining=remaining,
                    reset_in_s=ttl,
                )
            except RedisError as exc:
                logger.warning("Redis rate-limit check failed (failing open): %s", exc)
                return RateLimitResult(
                    allowed=True,
                    limit=limit,
                    remaining=limit,
                    reset_in_s=window_s,
                )

        return self._check_memory_rate_limit(key, limit, window_s)

    def _check_memory_rate_limit(
        self,
        key: str,
        limit: int,
        window_s: int,
    ) -> RateLimitResult:
        now = time.monotonic()
        with self._lock:
            entry = self._mem_counters.get(key)
            if entry is None or entry[0] <= now:
                expires_at = now + window_s
                count = 1
                self._mem_counters[key] = (expires_at, count)
            else:
                expires_at, prev = entry
                count = prev + 1
                self._mem_counters[key] = (expires_at, count)

            if len(self._mem_counters) > 2048:
                expired = [k for k, (exp, _) in self._mem_counters.items() if exp <= now]
                for k in expired:
                    self._mem_counters.pop(k, None)

        reset_in_s = max(int(expires_at - now), 0)
        return RateLimitResult(
            allowed=count <= limit,
            limit=limit,
            remaining=max(limit - count, 0),
            reset_in_s=reset_in_s,
        )


_default_cache: CacheService | None = None


def get_cache_service() -> CacheService:
    global _default_cache
    if _default_cache is None:
        _default_cache = CacheService(
            redis_url=settings.redis_url,
            default_ttl_s=settings.cache_ttl_s,
        )
    return _default_cache
