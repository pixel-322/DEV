import asyncio
import os

# Set dummy env vars BEFORE importing app.main so GitHub Actions CI passes
# without real Neon, Upstash, or Gemini secrets.
os.environ.setdefault("DATABASE_URL", "postgresql://test:test@localhost:5432/test")
os.environ.setdefault("REDIS_URL", "rediss://localhost:6379")
os.environ.setdefault("GEMINI_API_KEY", "test-gemini-key")
os.environ.setdefault("JWT_SECRET", "test-jwt-secret-key-for-ci")

import pytest
from fastapi.testclient import TestClient
from sqlalchemy.ext.asyncio import AsyncSession, async_sessionmaker, create_async_engine
from sqlalchemy.pool import NullPool

from app.config import settings
from app.db import Base, get_db
from app.main import app
from app.routes.generate import get_cache_service, get_llm_service
from app.services.cache import CacheService, RateLimitResult
from app.services.llm import CodeAssistantResponse, LLMResult


# ---------------------------------------------------------------------------
# Stateful In-Memory Fakes for Redis & Gemini
# ---------------------------------------------------------------------------
class FakeCacheService:
    """In-memory stand-in for Upstash Redis supporting caching and rate limits."""

    def __init__(self) -> None:
        self.store: dict[str, str] = {}
        self.counters: dict[int | str, int] = {}

    @staticmethod
    def build_prompt_key(prompt: str, model: str) -> str:
        return CacheService.build_prompt_key(prompt, model)

    async def get_cached_json(self, key: str) -> str | None:
        return self.store.get(key)

    async def set_cached_json(
        self, key: str, payload_json: str, ttl_s: int | None = None
    ) -> None:
        self.store[key] = payload_json

    async def check_rate_limit(
        self,
        user_id: int | str,
        limit: int = 20,
        window_s: int = 3600,
    ) -> RateLimitResult:
        count = self.counters.get(user_id, 0) + 1
        self.counters[user_id] = count
        allowed = count <= limit
        return RateLimitResult(
            allowed=allowed,
            limit=limit,
            remaining=max(limit - count, 0),
            reset_in_s=window_s,
        )


class FakeLLMService:
    """Tracks call count and returns a valid structured CodeAssistantResponse."""

    def __init__(self) -> None:
        self.primary_model = "gemini-3.8-flash"
        self.call_count = 0

    async def generate_structured(
        self,
        prompt: str,
        response_schema=CodeAssistantResponse,
        system_instruction: str | None = None,
        temperature: float = 0.2,
    ) -> LLMResult[CodeAssistantResponse]:
        self.call_count += 1
        return LLMResult(
            data=CodeAssistantResponse(
                summary=f"Solution for: {prompt}",
                code_snippet="def solve(): return 42",
                language="python",
                edge_cases=["Empty input"],
            ),
            model_used=self.primary_model,
            latency_ms=120,
            attempts=1,
            fallback_used=False,
            input_tokens=50,
            output_tokens=30,
        )


# ---------------------------------------------------------------------------
# Pytest Fixture: Isolated DB + Dependency Overrides
# ---------------------------------------------------------------------------
@pytest.fixture
def integration_env(tmp_path):
    """
    Creates a fresh SQLite DB per test with NullPool (avoids cross-event-loop
    errors with TestClient) and wires FastAPI dependency_overrides.
    """
    db_file = tmp_path / "test_app.db"
    test_engine = create_async_engine(
        f"sqlite+aiosqlite:///{db_file}",
        poolclass=NullPool,
    )
    TestSessionLocal = async_sessionmaker(
        bind=test_engine,
        class_=AsyncSession,
        expire_on_commit=False,
    )

    async def init_tables() -> None:
        async with test_engine.begin() as conn:
            await conn.run_sync(Base.metadata.create_all)

    asyncio.run(init_tables())

    fake_cache = FakeCacheService()
    fake_llm = FakeLLMService()

    async def override_get_db():
        async with TestSessionLocal() as session:
            yield session

    app.dependency_overrides[get_db] = override_get_db
    app.dependency_overrides[get_cache_service] = lambda: fake_cache
    app.dependency_overrides[get_llm_service] = lambda: fake_llm

    # Instantiate TestClient without `with` so production lifespan (Neon/Upstash)
    # is skipped while all routes and dependency_overrides run normally.
    client = TestClient(app)
    try:
        yield client, fake_cache, fake_llm
    finally:
        app.dependency_overrides.clear()
        asyncio.run(test_engine.dispose())


def register_and_get_headers(
    client: TestClient,
    email: str = "dev@example.com",
    password: str = "strongpassword123",
) -> dict[str, str]:
    reg = client.post("/auth/register", json={"email": email, "password": password})
    assert reg.status_code == 201
    login = client.post(
        "/auth/login",
        data={"username": email, "password": password},
    )
    assert login.status_code == 200
    token = login.json()["access_token"]
    return {"Authorization": f"Bearer {token}"}


# ---------------------------------------------------------------------------
# 1. JWT Authentication & Protected Route Guards
# ---------------------------------------------------------------------------
def test_auth_register_login_me_and_duplicate_conflict(integration_env):
    client, _, _ = integration_env

    # Register new user
    reg = client.post(
        "/auth/register",
        json={"email": "Alice@Example.com", "password": "strongpassword123"},
    )
    assert reg.status_code == 201
    body = reg.json()
    assert body["email"] == "alice@example.com"  # Normalized to lowercase
    assert "password_hash" not in body

    # Duplicate email returns 409 Conflict
    dup = client.post(
        "/auth/register",
        json={"email": "alice@example.com", "password": "anotherpassword123"},
    )
    assert dup.status_code == 409

    # Wrong password returns 401
    bad_login = client.post(
        "/auth/login",
        data={"username": "alice@example.com", "password": "wrongpassword"},
    )
    assert bad_login.status_code == 401

    # Valid login returns JWT that unlocks /auth/me
    good_login = client.post(
        "/auth/login",
        data={"username": "alice@example.com", "password": "strongpassword123"},
    )
    assert good_login.status_code == 200
    token = good_login.json()["access_token"]

    me = client.get("/auth/me", headers={"Authorization": f"Bearer {token}"})
    assert me.status_code == 200
    assert me.json()["email"] == "alice@example.com"


def test_generate_rejects_missing_or_invalid_jwt(integration_env):
    client, _, fake_llm = integration_env

    no_auth = client.post("/api/generate", json={"prompt": "Binary search in Python"})
    assert no_auth.status_code == 401

    bad_auth = client.post(
        "/api/generate",
        json={"prompt": "Binary search in Python"},
        headers={"Authorization": "Bearer not-a-real-jwt"},
    )
    assert bad_auth.status_code == 401
    assert fake_llm.call_count == 0


# ---------------------------------------------------------------------------
# 2. Redis Prompt Caching (Miss -> Hit)
# ---------------------------------------------------------------------------
def test_generate_cache_miss_then_redis_cache_hit(integration_env):
    client, _, fake_llm = integration_env
    headers = register_and_get_headers(client)

    # First request: cache miss -> calls LLMService once
    r1 = client.post(
        "/api/generate",
        json={"prompt": "  Reverse a linked list in Python  "},
        headers=headers,
    )
    assert r1.status_code == 200
    data1 = r1.json()
    assert data1["cached"] is False
    assert data1["model_used"] == "gemini-3.8-flash"
    assert fake_llm.call_count == 1
    session_id = data1["session_id"]

    # Second request with different casing/spacing: normalized key hits Redis cache
    r2 = client.post(
        "/api/generate",
        json={
            "prompt": "reverse a linked   list in python",
            "session_id": session_id,
        },
        headers=headers,
    )
    assert r2.status_code == 200
    data2 = r2.json()
    assert data2["cached"] is True
    assert data2["model_used"] == "redis-cache"
    assert data2["session_id"] == session_id
    assert data2["data"] == data1["data"]
    assert fake_llm.call_count == 1  # LLM was NOT called a second time


# ---------------------------------------------------------------------------
# 3. Per-User 429 Rate Limiting & Headers
# ---------------------------------------------------------------------------
def test_generate_enforces_429_rate_limit(integration_env, monkeypatch):
    client, _, fake_llm = integration_env
    monkeypatch.setattr(settings, "rate_limit_requests", 2)
    monkeypatch.setattr(settings, "rate_limit_window_s", 3600)

    headers = register_and_get_headers(client)

    r1 = client.post("/api/generate", json={"prompt": "Prompt 1"}, headers=headers)
    assert r1.status_code == 200
    assert r1.headers["X-RateLimit-Limit"] == "2"
    assert r1.headers["X-RateLimit-Remaining"] == "1"

    r2 = client.post("/api/generate", json={"prompt": "Prompt 2"}, headers=headers)
    assert r2.status_code == 200
    assert r2.headers["X-RateLimit-Remaining"] == "0"

    # Third request within the window triggers 429 and never hits Gemini
    r3 = client.post("/api/generate", json={"prompt": "Prompt 3"}, headers=headers)
    assert r3.status_code == 429
    assert r3.headers["X-RateLimit-Remaining"] == "0"
    assert r3.headers["Retry-After"] == "3600"
    assert fake_llm.call_count == 2


# ---------------------------------------------------------------------------
# 4. Cross-User Session Isolation
# ---------------------------------------------------------------------------
def test_user_cannot_access_another_users_session(integration_env):
    client, _, _ = integration_env
    alice_headers = register_and_get_headers(client, email="alice@example.com")
    bob_headers = register_and_get_headers(client, email="bob@example.com")

    alice_res = client.post(
        "/api/generate", json={"prompt": "Alice private prompt"}, headers=alice_headers
    )
    alice_session_id = alice_res.json()["session_id"]

    # Bob tries to append to Alice's session_id -> 404 Not Found
    bob_res = client.post(
        "/api/generate",
        json={"prompt": "Bob snooping", "session_id": alice_session_id},
        headers=bob_headers,
    )
    assert bob_res.status_code == 404
