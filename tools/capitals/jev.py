"""A small Jev (TypeSafe System One) client with a running cost meter.

Stdlib only. The key is read from TYPESAFE_API_KEY at call time and only ever put in the Authorization header; it is
never logged or written. Pricing is input tokens only (docs.typesafe.ai/models: Jev 1.14, $0.042 per million input
tokens; output tokens free), so cost = usage.input_tokens * PRICE_PER_TOKEN.

Same contract as the pack's Java client (libs/exile-rules judge/JevJudge): POST <base>/v1/systemone with
{model, state, questions}; answers keyed by question id.
"""
from __future__ import annotations

import json
import os
import threading
import time
import urllib.error
import urllib.request
from dataclasses import dataclass, field
from typing import Any

BASE_URL = "https://api.typesafe.ai"
MODEL = "jev-latest"
PRICE_PER_MTOK = 0.042  # USD per million input tokens (models page, Jev 1.13 and 1.14)
PRICE_PER_TOKEN = PRICE_PER_MTOK / 1_000_000

Question = dict[str, Any]
Answer = dict[str, Any]


@dataclass
class Meter:
    """Running totals across every call in a run."""
    calls: int = 0
    input_tokens: int = 0
    output_tokens: int = 0
    seconds: float = 0.0
    log: list[dict[str, Any]] = field(default_factory=list)
    lock: threading.Lock = field(default_factory=threading.Lock, repr=False)

    @property
    def cost(self) -> float:
        return self.input_tokens * PRICE_PER_TOKEN

    def add(self, label: str, usage: dict[str, int], seconds: float, model: str) -> dict[str, Any]:
        with self.lock:
            return self._add(label, usage, seconds, model)

    def _add(self, label: str, usage: dict[str, int], seconds: float, model: str) -> dict[str, Any]:
        self.calls += 1
        tin = int(usage.get("input_tokens", 0))
        tout = int(usage.get("output_tokens", 0))
        self.input_tokens += tin
        self.output_tokens += tout
        self.seconds += seconds
        row = {"call": self.calls, "label": label, "model": model, "input_tokens": tin, "output_tokens": tout,
               "cost_usd": round(tin * PRICE_PER_TOKEN, 8), "running_usd": round(self.cost, 8),
               "seconds": round(seconds, 2)}
        self.log.append(row)
        return row


class JevError(RuntimeError):
    pass


def ask(state: Any, questions: dict[str, Question], meter: Meter, label: str, retries: int = 4) -> dict[str, Answer]:
    """One System One request. Retries 429/529/5xx with backoff; raises JevError on anything else."""
    key = os.environ.get("TYPESAFE_API_KEY", "").strip()
    if not key:
        raise JevError("TYPESAFE_API_KEY is not set")
    body = json.dumps({"model": MODEL, "state": state, "questions": questions}).encode()
    delay = 1.0
    for attempt in range(retries + 1):
        req = urllib.request.Request(BASE_URL + "/v1/systemone", data=body, method="POST", headers={
            "Authorization": "Bearer " + key, "Content-Type": "application/json", "Accept": "application/json"})
        t0 = time.monotonic()
        try:
            with urllib.request.urlopen(req, timeout=60) as res:
                data = json.loads(res.read())
            meter.add(label, data.get("usage", {}), time.monotonic() - t0, data.get("model", MODEL))
            return data["answers"]
        except urllib.error.HTTPError as e:
            detail = e.read()[:400].decode(errors="replace")
            if e.code in (429, 500, 502, 503, 529) and attempt < retries:
                time.sleep(float(e.headers.get("retry-after") or delay))
                delay *= 2
                continue
            raise JevError(f"HTTP {e.code}: {detail}") from None
        except (urllib.error.URLError, TimeoutError) as e:
            if attempt < retries:
                time.sleep(delay)
                delay *= 2
                continue
            raise JevError(f"network: {e}") from None
    raise JevError("unreachable")


def usd(x: float) -> str:
    return f"${x:.6f}"
