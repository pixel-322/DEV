# VibeX Backend

Production-ready **FastAPI** backend combining **Neon PostgreSQL**, **Upstash Redis** caching & rate limiting, **JWT + Argon2id** authentication, and a hardened async **Google GenAI (`google-genai`)** service with `RetryInfo` backoff, strict Pydantic schema validation, and automatic model failover.

## Architecture

```text
Client (Android / Web)
   │  Authorization: Bearer <JWT>
   ▼
FastAPI (app/main.py)
   ├─ CORS allowlist + security headers + clean shutdown (aclose)
   ├─ /health  ──► DB ping + cache backend + LLM config check
   ├─ /auth/*  ──► IP rate limit → Argon2id (pwdlib) → JWT
   └─ /api/generate
         │
         ├─ 1. Verify OAuth2 Bearer JWT & load active User
         ├─ 2. Fixed-window Rate Limit (async Redis Lua script INCR/EXPIRE, memory fallback)
         ├─ 3. Enforce Session ownership (session.user_id == current_user.id)
         ├─ 4. Cache Lookup (normalized SHA-256 key, model_used = "redis-cache" on hit)
         ├─ 5. Async LLMService (on cache miss)
         │        ├─ Primary: gemini-3.8-flash
         │        ├─ Backoff: RetryInfo.retryDelay + exponential w/ full jitter
         │        ├─ Immediate failover on daily quota exhaustion / budget exceed
         │        ├─ Fallback: gemini-3.5-flash-lite
         │        └─ Strict Pydantic validation (CodeAssistantResponse)
         └─ 6. Persist Message + RequestLog telemetry to async Neon PostgreSQL
```

## Key Metrics Tracked (`request_logs`)

| Column | Purpose |
| --- | --- |
| `model_used` | Actual model served (`gemini-3.8-flash`, `gemini-3.5-flash-lite`, or `redis-cache`) |
| `cache_hit` | Redis / memory cache hit rate |
| `fallback_used` | Percentage of traffic requiring failover or returning 503 |
| `latency_ms` | End-to-end request latency in milliseconds |
| `status_code` | HTTP status (`200`, `429`, `503`) |
| `input_tokens` / `output_tokens` | Upstream token usage |

## Key Design Trade-offs

1. **Argon2id via `pwdlib`**: Memory-hard, modern password hashing with no 72-byte truncation limitation and constant-time verification.
2. **Atomic Redis Lua fixed-window counter vs sliding window log**: Executes `INCR`, first-creation `EXPIRE`, and `TTL` in a single atomic round trip over Upstash TLS (`rediss://`) via `redis.asyncio`, failing open on Redis outages so cache downtime never blocks traffic.
3. **Bounded retries + immediate quota failover**: Retries transient `429`/`5xx`/timeout/schema errors with jittered backoff, while immediately failing over to `gemini-3.5-flash-lite` on hard quota exhaustion or when server `RetryInfo.retryDelay` exceeds `GEMINI_MAX_RETRY_WAIT_SECONDS`.
4. **In-memory fallback in local/test**: When `REDIS_URL` is absent, `CacheService` seamlessly falls back to a lock-protected in-memory store so CI and local development run zero-dependency.

## Local Quickstart

```bash
cd vibex-backend
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env  # Fill in DATABASE_URL, JWT_SECRET_KEY, GEMINI_API_KEY, Upstash keys

uvicorn app.main:app --reload
```

## Verify End-to-End Auth Flow at `/docs`

1. **`POST /auth/register`**: Send `{"email": "dev@example.com", "password": "strongpassword123"}` → returns `201 Created` (`id`, `email`, `created_at`) without exposing `password_hash`.
2. **Authorize**: Click **Authorize** in the top right of `http://127.0.0.1:8000/docs` and enter `dev@example.com` as `username` and `strongpassword123` as `password` (`POST /auth/login` uses OAuth2 form encoding).
3. **`GET /auth/me`**: Returns your authenticated `id`, `email`, and `created_at`.
4. **`POST /api/generate`**: Verifies the JWT, increments the per-user Redis rate-limit counter, calls Gemini on the first run, and returns `cached: true` (`model_used: "redis-cache"`) on identical repeats.

## Testing & Evaluations

```bash
# Run unit & integration tests (mocked LLM, in-memory SQLite)
pytest -v

# Run 25-prompt evaluation suite (dry-run when GEMINI_API_KEY is unset)
python evals/run_eval.py
```

CI runs automatically via `.github/workflows/ci.yml` on every push and pull request.
