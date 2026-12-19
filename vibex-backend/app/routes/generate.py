from __future__ import annotations

import time

from fastapi import APIRouter, Depends, HTTPException, Request, Response, status
from pydantic import BaseModel, Field, ValidationError
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.auth import get_current_user
from app.config import settings
from app.db import get_db
from app.models import ChatSession, Message, RequestLog, User
from app.services.cache import CacheService
from app.services.llm import CodeAssistantResponse, LLMService, LLMServiceError

router = APIRouter(prefix="/api", tags=["generate"])

SYSTEM_INSTRUCTION = (
    "You are a concise, accurate software engineering assistant. "
    "Return clean, runnable code and highlight critical edge cases."
)


class GenerateRequest(BaseModel):
    prompt: str = Field(min_length=1, max_length=4000)
    session_id: int | None = None


class GenerateResponse(BaseModel):
    session_id: int
    cached: bool
    model_used: str
    latency_ms: int
    data: CodeAssistantResponse


def get_cache_service(request: Request) -> CacheService:
    return request.app.state.cache


def get_llm_service(request: Request) -> LLMService:
    return request.app.state.llm


@router.post("/generate", response_model=GenerateResponse)
async def generate_code(
    payload: GenerateRequest,
    response: Response,
    current_user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
    cache: CacheService = Depends(get_cache_service),
    llm: LLMService = Depends(get_llm_service),
) -> GenerateResponse:
    start = time.perf_counter()

    # 1. Per-user atomic rate limiting via Upstash Redis
    rate = await cache.check_rate_limit(
        user_id=current_user.id,
        limit=settings.rate_limit_requests,
        window_s=settings.rate_limit_window_s,
    )
    rate_headers = {
        "X-RateLimit-Limit": str(rate.limit),
        "X-RateLimit-Remaining": str(rate.remaining),
        "X-RateLimit-Reset": str(rate.reset_in_s),
    }
    if not rate.allowed:
        latency_ms = int((time.perf_counter() - start) * 1000)
        db.add(
            RequestLog(
                user_id=current_user.id,
                cache_hit=False,
                fallback_used=False,
                latency_ms=latency_ms,
                status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            )
        )
        await db.commit()
        raise HTTPException(
            status_code=status.HTTP_429_TOO_MANY_REQUESTS,
            detail="Hourly request limit reached. Please try again later.",
            headers={**rate_headers, "Retry-After": str(rate.reset_in_s)},
        )

    for header_name, header_val in rate_headers.items():
        response.headers[header_name] = header_val

    # 2. Load existing session (with ownership check) or create a new one
    if payload.session_id is not None:
        res = await db.execute(
            select(ChatSession).where(
                ChatSession.id == payload.session_id,
                ChatSession.user_id == current_user.id,
            )
        )
        chat_session = res.scalar_one_or_none()
        if chat_session is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="Session not found.",
            )
    else:
        chat_session = ChatSession(
            user_id=current_user.id,
            title=payload.prompt.strip()[:80],
        )
        db.add(chat_session)
        await db.flush()  # Populates chat_session.id before inserting messages

    # 3. Check Upstash Redis prompt cache
    cache_key = cache.build_prompt_key(payload.prompt, llm.primary_model)
    cached_json = await cache.get_cached_json(cache_key)

    parsed_data: CodeAssistantResponse | None = None
    if cached_json is not None:
        try:
            parsed_data = CodeAssistantResponse.model_validate_json(cached_json)
        except ValidationError:
            parsed_data = None

    if parsed_data is not None:
        latency_ms = int((time.perf_counter() - start) * 1000)
        model_used = "redis-cache"
        cache_hit = True
        fallback_used = False
        input_tokens = 0
        output_tokens = 0
    else:
        # 4. Cache miss -> call hardened LLMService
        try:
            llm_result = await llm.generate_structured(
                prompt=payload.prompt,
                response_schema=CodeAssistantResponse,
                system_instruction=SYSTEM_INSTRUCTION,
            )
        except LLMServiceError as exc:
            latency_ms = int((time.perf_counter() - start) * 1000)
            db.add(
                RequestLog(
                    user_id=current_user.id,
                    model_used=llm.primary_model,
                    cache_hit=False,
                    fallback_used=True,
                    latency_ms=latency_ms,
                    status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                )
            )
            await db.commit()
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail="AI service is temporarily unavailable. Please retry shortly.",
            ) from exc

        parsed_data = llm_result.data
        latency_ms = int((time.perf_counter() - start) * 1000)
        model_used = llm_result.model_used
        cache_hit = False
        fallback_used = llm_result.fallback_used
        input_tokens = llm_result.input_tokens
        output_tokens = llm_result.output_tokens

        await cache.set_cached_json(
            cache_key,
            parsed_data.model_dump_json(),
            ttl_s=settings.cache_ttl_s,
        )

    # 5. Persist conversation messages & request telemetry to Neon PostgreSQL
    db.add_all(
        [
            Message(
                session_id=chat_session.id,
                role="user",
                content=payload.prompt,
            ),
            Message(
                session_id=chat_session.id,
                role="assistant",
                content=parsed_data.model_dump_json(),
            ),
            RequestLog(
                user_id=current_user.id,
                model_used=model_used,
                cache_hit=cache_hit,
                fallback_used=fallback_used,
                latency_ms=latency_ms,
                status_code=status.HTTP_200_OK,
                input_tokens=input_tokens,
                output_tokens=output_tokens,
            ),
        ]
    )
    await db.commit()

    return GenerateResponse(
        session_id=chat_session.id,
        cached=cache_hit,
        model_used=model_used,
        latency_ms=latency_ms,
        data=parsed_data,
    )
