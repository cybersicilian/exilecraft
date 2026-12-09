"""dialect/provenance.json: for a dialect, its base and what each step of dialect.py changed (shifts, header,
words, structure, samples). Present only when the language is a dialect. Source."""
from __future__ import annotations

from sections._io import dump, undump

KIND, VERSION = "dialect", 1


def parse(text: str) -> dict:  # a dialect list is resolved by dialect.py, which records this; nothing to read here
    return {}


def pack(lang) -> dict[str, bytes]:
    prov = lang.spec.extra.get(KIND)
    return {"provenance.json": dump(prov)} if prov else {}


def load(files: dict[str, bytes]) -> dict:
    return undump(files["provenance.json"]) if "provenance.json" in files else {}


def check(obj: dict) -> list[str]:
    return [] if not obj or obj.get("base") else ["a dialect's provenance names no base"]


def describe(obj: dict) -> str:
    base = obj.get("base") or {}
    return f"a dialect of {base.get('name', '?')} ({base.get('path', '')})" if obj else ""
