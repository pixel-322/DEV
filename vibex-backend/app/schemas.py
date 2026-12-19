from __future__ import annotations

from datetime import datetime
from typing import Literal

from pydantic import BaseModel, ConfigDict, EmailStr, Field, field_validator


# ---------------------------------------------------------------------------
# Auth schemas
# ---------------------------------------------------------------------------


class RegisterRequest(BaseModel):
    email: EmailStr
    password: str = Field(min_length=8, max_length=128)
    display_name: str = Field(default="", max_length=120)

    @field_validator("email", mode="before")
    @classmethod
    def _normalize_email(cls, value: str) -> str:
        return value.strip().lower() if isinstance(value, str) else value

    @field_validator("display_name", mode="before")
    @classmethod
    def _strip_name(cls, value: str | None) -> str:
        return (value or "").strip()


class LoginRequest(BaseModel):
    email: EmailStr
    password: str = Field(min_length=1, max_length=128)

    @field_validator("email", mode="before")
    @classmethod
    def _normalize_email(cls, value: str) -> str:
        return value.strip().lower() if isinstance(value, str) else value


class UserPublic(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    email: str
    display_name: str
    created_at: datetime


class TokenResponse(BaseModel):
    access_token: str
    token_type: Literal["bearer"] = "bearer"
    expires_in: int
    user: UserPublic


# ---------------------------------------------------------------------------
# Structured LLM output schemas
# ---------------------------------------------------------------------------


class CodeAssistantResponse(BaseModel):
    """Structured code-assistant schema enforced on Gemini JSON outputs."""

    summary: str = Field(description="Concise 1-2 sentence explanation of the solution.")
    code_snippet: str = Field(description="Clean, runnable code snippet.")
    language: str = Field(description="Programming language of the snippet.")
    edge_cases: list[str] = Field(
        default_factory=list,
        description="Key edge cases or caveats the developer should watch for.",
    )


class StructuredAnswer(BaseModel):
    """Strict general-purpose schema validated on evaluation responses."""

    model_config = ConfigDict(extra="forbid")

    summary: str = Field(min_length=1, max_length=400, description="One-sentence TL;DR.")
    answer: str = Field(min_length=1, max_length=12000, description="Complete verified response.")
    confidence: float = Field(ge=0.0, le=1.0, description="Calibrated confidence score from 0 to 1.")
    key_points: list[str] = Field(default_factory=list, max_length=8)
    risks_or_caveats: list[str] = Field(default_factory=list, max_length=6)
    category: Literal["general", "math", "code", "reasoning", "security", "research"] = "general"


class HealthResponse(BaseModel):
    status: Literal["ok", "degraded"]
    service: str
    environment: str
    database: Literal["up", "down"]
    cache_backend: Literal["upstash-redis", "in-memory-fallback"]
    llm_configured: bool
