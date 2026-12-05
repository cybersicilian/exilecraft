"""grammar/switches.json: every grammar switch, defaults filled in, as Spec.grammar holds it (word order, endings,
cases, articles, gender, numbers, ...; the Translation lane owns what the keys mean). Source: lossless."""
from __future__ import annotations

from sections._io import dump, undump

KIND, VERSION = "grammar", 1
SPEC_KEYS = ("grammar",)


def parse(text: str) -> dict:
    from spec import Spec
    return {"grammar": Spec.from_list(text, "_").grammar}


def pack(lang) -> dict[str, bytes]:
    return {"switches.json": dump(lang.spec.grammar)}


def load(files: dict[str, bytes]) -> dict:
    return {"grammar": undump(files["switches.json"])} if "switches.json" in files else {}


def check(obj: dict) -> list[str]:
    from spec import Spec
    try:
        Spec("_", obj.get("grammar") or {}, {})
    except ValueError as e:
        return [str(e)]
    return []


def describe(obj: dict) -> str:
    g = obj.get("grammar") or {}
    return f"order {g.get('order', '?')}, {len(g.get('cases') or {})} cases, {len(g.get('affixes') or {})} endings"
