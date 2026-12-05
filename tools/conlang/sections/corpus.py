"""corpus/: the language's sentences. examples.json ([examples]: English and what the language says) and
structure.json ([structure]: English and its mock-up in the language's word order, for structure.py). Source."""
from __future__ import annotations

from sections._io import dump, undump

KIND, VERSION = "corpus", 1
SPEC_KEYS = ("examples", "structure")


def parse(text: str) -> dict:
    from spec import Spec
    s = Spec.from_list(text, "_")
    return {"examples": s.examples, "structure": s.structure}


def pack(lang) -> dict[str, bytes]:
    s = lang.spec
    return {"examples.json": dump(s.examples), "structure.json": dump(s.structure)}


def load(files: dict[str, bytes]) -> dict:
    return {k: undump(files[f"{k}.json"]) for k in SPEC_KEYS if f"{k}.json" in files}


def check(obj: dict) -> list[str]:
    out = [f"example {i + 1} has no English" for i, e in enumerate(obj.get("examples") or []) if not e.get("en")]
    out += [f"mock-up {i + 1} ({m.get('en', '')!r}) has no mock" for i, m in enumerate(obj.get("structure") or [])
            if not m.get("mock")]
    return out


def describe(obj: dict) -> str:
    return f"{len(obj.get('examples') or [])} examples, {len(obj.get('structure') or [])} structure mock-ups"
