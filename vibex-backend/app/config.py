from __future__ import annotations

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    # Required secrets
    database_url: str
    redis_url: str
    gemini_api_key: str
    jwt_secret: str

    # Runtime metadata
    app_name: str = "VibeX Backend"
    app_env: str = "development"

    # Auth & security defaults
    jwt_algorithm: str = "HS256"
    jwt_expire_minutes: int = 60
    cors_origins: list[str] = ["http://localhost:3000"]

    # Rate-limit & cache tuning
    rate_limit_requests: int = 20
    rate_limit_window_s: int = 3600
    cache_ttl_s: int = 3600
    auth_rate_limit_requests: int = 10
    auth_rate_limit_window_s: int = 60

    # Gemini primary/fallback model tuning
    gemini_model: str = "gemini-3.8-flash"
    gemini_fallback_model: str = "gemini-3.5-flash-lite"
    gemini_timeout_seconds: float = 20.0
    gemini_max_retries: int = 3
    gemini_base_delay_seconds: float = 1.0
    gemini_max_retry_wait_seconds: float = 8.0


settings = Settings()
