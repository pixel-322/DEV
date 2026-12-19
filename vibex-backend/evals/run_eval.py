"""Benchmark schema pass rate, keyword accuracy, fallback rate, and p50/p95 latency."""

from __future__ import annotations

import asyncio
import json
import math
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))

from app.config import settings
from app.schemas import StructuredAnswer
from app.services.llm import LLMService, LLMServiceError


def percentile(values: list[float], p: float) -> float:
    if not values:
        return 0.0
    ordered = sorted(values)
    idx = max(0, min(len(ordered) - 1, math.ceil((p / 100.0) * len(ordered)) - 1))
    return ordered[idx]


async def run_benchmark(dataset_path: Path) -> int:
    cases = json.loads(dataset_path.read_text(encoding="utf-8"))
    if not settings.gemini_api_key.strip():
        print("GEMINI_API_KEY is not set; skipping live LLM benchmark (dry-run schema check).")
        print(f"Loaded {len(cases)} eval cases successfully from {dataset_path.name}.")
        return 0

    service = LLMService(
        api_key=settings.gemini_api_key,
        primary_model=settings.gemini_model,
        fallback_model=settings.gemini_fallback_model,
        max_retries=settings.gemini_max_retries,
        base_delay_s=settings.gemini_base_delay_seconds,
        max_retry_wait_s=settings.gemini_max_retry_wait_seconds,
        request_timeout_s=settings.gemini_timeout_seconds,
    )

    schema_passes = 0
    content_passes = 0
    fallback_count = 0
    latencies_ms: list[float] = []
    results: list[dict] = []

    try:
        for case in cases:
            started = time.perf_counter()
            row: dict = {
                "id": case["id"],
                "category": case["category"],
                "schema_ok": False,
                "content_ok": False,
                "fallback_used": False,
                "latency_ms": 0.0,
            }
            try:
                res = await service.generate_structured(
                    prompt=case["prompt"],
                    response_schema=StructuredAnswer,
                    temperature=0.0,
                )
                row["schema_ok"] = True
                row["model_used"] = res.model_used
                row["fallback_used"] = res.fallback_used
                row["attempts"] = res.attempts
                schema_passes += 1
                if res.fallback_used:
                    fallback_count += 1

                expected = case.get("expected_substring", "").lower()
                haystack = f"{res.data.summary} {res.data.answer}".lower()
                if not expected or expected in haystack:
                    row["content_ok"] = True
                    content_passes += 1
            except LLMServiceError as exc:
                row["error"] = f"{exc.error_code}: {exc}"
            finally:
                elapsed_ms = round((time.perf_counter() - started) * 1000.0, 2)
                row["latency_ms"] = elapsed_ms
                latencies_ms.append(elapsed_ms)
                results.append(row)
    finally:
        await service.aclose()

    total = len(cases)
    report = {
        "total_cases": total,
        "schema_pass_rate": round(schema_passes / max(1, total) * 100.0, 2),
        "content_pass_rate": round(content_passes / max(1, total) * 100.0, 2),
        "fallback_rate": round(fallback_count / max(1, total) * 100.0, 2),
        "p50_latency_ms": round(percentile(latencies_ms, 50), 2),
        "p95_latency_ms": round(percentile(latencies_ms, 95), 2),
        "results": results,
    }
    print(json.dumps(report, indent=2))
    return 0 if schema_passes == total else 1


if __name__ == "__main__":
    raise SystemExit(asyncio.run(run_benchmark(Path(__file__).with_name("dataset.json"))))
