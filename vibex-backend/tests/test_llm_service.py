from types import SimpleNamespace
from unittest.mock import AsyncMock, MagicMock, patch

import pytest
from google.genai import errors

from app.services.llm import (
    CodeAssistantResponse,
    LLMService,
    LLMServiceError,
)

VALID_JSON = """
{
  "summary": "Use two pointers to reverse the list in-place.",
  "code_snippet": "arr.reverse()",
  "language": "python",
  "edge_cases": ["Empty list", "Single-element list"]
}
"""


# ---------------------------------------------------------------------------
# Helpers & Fixtures
# ---------------------------------------------------------------------------
def make_mock_response(
    text: str,
    prompt_tokens: int = 120,
    output_tokens: int = 60,
) -> SimpleNamespace:
    return SimpleNamespace(
        text=text,
        usage_metadata=SimpleNamespace(
            prompt_token_count=prompt_tokens,
            candidates_token_count=output_tokens,
        ),
    )


def make_api_error(
    code: int,
    message: str = "Rate limit exceeded",
    retry_delay: str | None = None,
) -> errors.APIError:
    details = []
    if retry_delay is not None:
        details.append(
            {
                "@type": "type.googleapis.com/google.rpc.RetryInfo",
                "retryDelay": retry_delay,
            }
        )
    payload = {"error": {"code": code, "message": message, "details": details}}
    return errors.APIError(code=code, response_json=payload)


@pytest.fixture
def mocked_llm():
    """Returns (LLMService, mock_generate_content) with no real network client."""
    with patch("app.services.llm.genai.Client") as mock_client_cls:
        mock_generate = AsyncMock()
        mock_client = MagicMock()
        mock_client.aio.models.generate_content = mock_generate
        mock_client.aio.aclose = AsyncMock()
        mock_client_cls.return_value = mock_client

        service = LLMService(
            api_key="test-key",
            primary_model="gemini-3.8-flash",
            fallback_model="gemini-3.5-flash-lite",
            max_retries=3,
            base_delay_s=1.0,
            max_retry_wait_s=8.0,
        )
        yield service, mock_generate


# ---------------------------------------------------------------------------
# 1. Structured Output Validation
# ---------------------------------------------------------------------------
@pytest.mark.asyncio
async def test_generate_structured_success(mocked_llm):
    service, mock_generate = mocked_llm
    mock_generate.return_value = make_mock_response(VALID_JSON)

    result = await service.generate_structured("Reverse a list in Python")

    assert isinstance(result.data, CodeAssistantResponse)
    assert result.data.language == "python"
    assert len(result.data.edge_cases) == 2
    assert result.model_used == "gemini-3.8-flash"
    assert result.fallback_used is False
    assert result.attempts == 1
    assert result.input_tokens == 120
    assert result.output_tokens == 60


@pytest.mark.asyncio
async def test_structured_output_retries_on_malformed_json(mocked_llm):
    service, mock_generate = mocked_llm
    mock_generate.side_effect = [
        make_mock_response('{"summary": "incomplete json missing fields"}'),
        make_mock_response(VALID_JSON),
    ]

    with patch("app.services.llm.asyncio.sleep", new_callable=AsyncMock) as mock_sleep:
        result = await service.generate_structured("Reverse a list")

    assert result.model_used == "gemini-3.8-flash"
    assert result.fallback_used is False
    assert result.attempts == 2
    assert mock_generate.await_count == 2
    mock_sleep.assert_awaited_once()


# ---------------------------------------------------------------------------
# 2. 429 Exponential Backoff & Server RetryInfo
# ---------------------------------------------------------------------------
@pytest.mark.asyncio
async def test_429_exponential_backoff_and_recovery(mocked_llm):
    service, mock_generate = mocked_llm
    mock_generate.side_effect = [
        make_api_error(429, "Too many requests"),
        make_api_error(429, "Too many requests"),
        make_mock_response(VALID_JSON),
    ]

    with (
        patch("app.services.llm.asyncio.sleep", new_callable=AsyncMock) as mock_sleep,
        patch("app.services.llm.random.uniform", return_value=0.0),
    ):
        result = await service.generate_structured("Reverse a list")

    assert result.model_used == "gemini-3.8-flash"
    assert result.fallback_used is False
    assert result.attempts == 3
    sleep_delays = [call.args[0] for call in mock_sleep.await_args_list]
    assert sleep_delays == [1.0, 2.0]


@pytest.mark.asyncio
async def test_429_respects_server_retry_delay(mocked_llm):
    service, mock_generate = mocked_llm
    mock_generate.side_effect = [
        make_api_error(429, "Too many requests", retry_delay="3s"),
        make_mock_response(VALID_JSON),
    ]

    with (
        patch("app.services.llm.asyncio.sleep", new_callable=AsyncMock) as mock_sleep,
        patch("app.services.llm.random.uniform", return_value=0.2),
    ):
        await service.generate_structured("Reverse a list")

    mock_sleep.assert_awaited_once_with(3.2)


# ---------------------------------------------------------------------------
# 3. Automatic Fallback: gemini-3.8-flash -> gemini-3.5-flash-lite
# ---------------------------------------------------------------------------
@pytest.mark.asyncio
async def test_fallback_after_primary_exhausts_429_retries(mocked_llm):
    service, mock_generate = mocked_llm
    mock_generate.side_effect = [
        make_api_error(429),
        make_api_error(429),
        make_api_error(429),
        make_mock_response(VALID_JSON),
    ]

    with patch("app.services.llm.asyncio.sleep", new_callable=AsyncMock) as mock_sleep:
        result = await service.generate_structured("Reverse a list")

    assert result.model_used == "gemini-3.5-flash-lite"
    assert result.fallback_used is True
    assert mock_sleep.await_count == 2

    called_models = [call.kwargs["model"] for call in mock_generate.await_args_list]
    assert called_models == [
        "gemini-3.8-flash",
        "gemini-3.8-flash",
        "gemini-3.8-flash",
        "gemini-3.5-flash-lite",
    ]


@pytest.mark.asyncio
async def test_quota_exhausted_fails_over_immediately_without_sleeping(mocked_llm):
    service, mock_generate = mocked_llm
    mock_generate.side_effect = [
        make_api_error(429, "Daily quota exceeded for gemini-3.8-flash"),
        make_mock_response(VALID_JSON),
    ]

    with patch("app.services.llm.asyncio.sleep", new_callable=AsyncMock) as mock_sleep:
        result = await service.generate_structured("Reverse a list")

    assert result.model_used == "gemini-3.5-flash-lite"
    assert result.fallback_used is True
    mock_sleep.assert_not_awaited()
    assert [c.kwargs["model"] for c in mock_generate.await_args_list] == [
        "gemini-3.8-flash",
        "gemini-3.5-flash-lite",
    ]


# ---------------------------------------------------------------------------
# 4. Fail-Fast & Total Failure Paths
# ---------------------------------------------------------------------------
@pytest.mark.asyncio
async def test_non_retryable_401_fails_fast_without_fallback(mocked_llm):
    service, mock_generate = mocked_llm
    mock_generate.side_effect = make_api_error(401, "Invalid API key")

    with patch("app.services.llm.asyncio.sleep", new_callable=AsyncMock) as mock_sleep:
        with pytest.raises(LLMServiceError, match="Fatal Gemini API error"):
            await service.generate_structured("Reverse a list")

    assert mock_generate.await_count == 1
    mock_sleep.assert_not_awaited()


@pytest.mark.asyncio
async def test_all_models_exhausted_raises_llm_service_error(mocked_llm):
    service, mock_generate = mocked_llm
    mock_generate.side_effect = make_api_error(429, "Service overloaded")

    with patch("app.services.llm.asyncio.sleep", new_callable=AsyncMock):
        with pytest.raises(LLMServiceError, match="All models failed"):
            await service.generate_structured("Reverse a list")

    assert mock_generate.await_count == 6
