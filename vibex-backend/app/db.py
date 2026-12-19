from __future__ import annotations

from collections.abc import AsyncGenerator

from sqlalchemy import text
from sqlalchemy.ext.asyncio import (
    AsyncEngine,
    AsyncSession,
    async_sessionmaker,
    create_async_engine,
)
from sqlalchemy.orm import DeclarativeBase
from sqlalchemy.pool import StaticPool

from app.config import settings


def _to_async_psycopg_url(raw_url: str) -> str:
    """Convert Neon's standard postgresql:// URL to SQLAlchemy's async psycopg driver,
    or local SQLite URLs to aiosqlite for zero-dependency dev/test runs."""
    if raw_url.startswith("postgres://"):
        return raw_url.replace("postgres://", "postgresql+psycopg://", 1)
    if raw_url.startswith("postgresql://"):
        return raw_url.replace("postgresql://", "postgresql+psycopg://", 1)
    if raw_url.startswith("sqlite:///"):
        return raw_url.replace("sqlite:///", "sqlite+aiosqlite:///", 1)
    if raw_url == "sqlite://":
        return "sqlite+aiosqlite:///:memory:"
    return raw_url


def _build_async_engine(raw_url: str) -> AsyncEngine:
    async_url = _to_async_psycopg_url(raw_url)
    if async_url.startswith("sqlite+aiosqlite"):
        kwargs: dict = {
            "connect_args": {"check_same_thread": False},
        }
        if ":memory:" in async_url:
            kwargs["poolclass"] = StaticPool
        return create_async_engine(async_url, **kwargs)

    # Neon PostgreSQL serverless-safe pool settings
    return create_async_engine(
        async_url,
        pool_pre_ping=True,   # Tests connection liveness before handing it to a request
        pool_recycle=300,     # Recycles connections every 5 min (matches Neon idle timeout)
        pool_size=5,          # Keeps connection count safe for Neon free-tier limits
        max_overflow=5,
    )


engine: AsyncEngine = _build_async_engine(settings.database_url)

AsyncSessionLocal = async_sessionmaker(
    bind=engine,
    class_=AsyncSession,
    expire_on_commit=False,
)


class Base(DeclarativeBase):
    """Base class for all SQLAlchemy 2.0 ORM models."""


async def init_db() -> None:
    """Create tables if they do not exist (use Alembic migrations in production)."""
    import app.models  # noqa: F401

    async with engine.begin() as conn:
        await conn.run_sync(Base.metadata.create_all)


async def get_db() -> AsyncGenerator[AsyncSession, None]:
    """FastAPI dependency that yields a request-scoped DB session."""
    async with AsyncSessionLocal() as session:
        yield session


async def check_db_health() -> bool:
    """Lightweight connectivity check for GET /health."""
    try:
        async with engine.connect() as conn:
            await conn.execute(text("SELECT 1"))
        return True
    except Exception:
        return False
