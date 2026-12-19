from __future__ import annotations

import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request, Response
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from app.config import settings
from app.db import check_db_health, engine, init_db
from app.routes import auth as auth_routes
from app.routes import generate as generate_routes
from app.schemas import HealthResponse
from app.services.cache import CacheService
from app.services.llm import LLMService

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s %(levelname)s [%(name)s] %(message)s",
)
logger = logging.getLogger(__name__)


@asynccontextmanager
async def lifespan(app: FastAPI):
    await init_db()
    cache = CacheService(
        redis_url=settings.redis_url,
        default_ttl_s=settings.cache_ttl_s,
    )
    llm = LLMService(
        api_key=settings.gemini_api_key,
        primary_model=settings.gemini_model,
        fallback_model=settings.gemini_fallback_model,
        max_retries=settings.gemini_max_retries,
        base_delay_s=settings.gemini_base_delay_seconds,
        max_retry_wait_s=settings.gemini_max_retry_wait_seconds,
        request_timeout_s=settings.gemini_timeout_seconds,
    )
    app.state.cache = cache
    app.state.llm = llm
    try:
        yield
    finally:
        await llm.aclose()
        await cache.aclose()
        await engine.dispose()


def create_app() -> FastAPI:
    app = FastAPI(
        title=settings.app_name,
        version="1.0.0",
        lifespan=lifespan,
        docs_url="/docs" if settings.app_env != "production" else None,
        redoc_url="/redoc" if settings.app_env != "production" else None,
    )

    safe_origins = [o.strip() for o in settings.cors_origins if o.strip() and o.strip() != "*"]
    app.add_middleware(
        CORSMiddleware,
        allow_origins=safe_origins or ["http://localhost:3000"],
        allow_credentials=True,
        allow_methods=["GET", "POST", "OPTIONS"],
        allow_headers=["Authorization", "Content-Type"],
    )

    @app.middleware("http")
    async def add_security_headers(request: Request, call_next) -> Response:
        response = await call_next(request)
        response.headers["X-Content-Type-Options"] = "nosniff"
        response.headers["Referrer-Policy"] = "strict-origin-when-cross-origin"
        if request.url.path.startswith("/auth"):
            response.headers["Cache-Control"] = "no-store"
        return response

    @app.exception_handler(Exception)
    async def unhandled_exception_handler(request: Request, exc: Exception) -> JSONResponse:
        logger.exception("Unhandled error on %s %s", request.method, request.url.path)
        return JSONResponse(
            status_code=500,
            content={"detail": "Internal server error."},
        )

    @app.get("/health", response_model=HealthResponse, tags=["health"])
    async def health(request: Request) -> HealthResponse:
        db_ok = await check_db_health()
        cache: CacheService = request.app.state.cache
        llm: LLMService = request.app.state.llm
        cache_ok = await cache.ping()
        return HealthResponse(
            status="ok" if (db_ok and cache_ok) else "degraded",
            service=settings.app_name,
            environment=settings.app_env,
            database="up" if db_ok else "down",
            cache_backend=cache.backend_name,  # type: ignore[arg-type]
            llm_configured=llm.is_configured,
        )

    app.include_router(auth_routes.router)
    app.include_router(generate_routes.router)
    return app


app = create_app()
