"""culture/: the language's sociolinguistics (#2176, docs/conlang-culture.md): classes, register levels, address
terms, idioms, aphorisms and oaths. culture.txt is the list's culture sections as written (the source, lossless);
culture.json is the culture resolved, authored and generated lines with their native text, for loaders that don't
run Python (the game). The translator applies the registers through culture.register."""
from __future__ import annotations

KIND, VERSION = "culture", 1
REQUIRES = ("lexicon", "grammar")
HEADS = ("culture", "classes", "registers", "address", "idioms", "aphorisms", "oaths")


def parse(text: str):
    from culture import parse as read
    return read(text)


def _tongue(spec, c):
    from culture import Tongue, steady
    from spec import Spec
    return Tongue(steady(Spec.from_json(spec.to_json())), c)


def pack(lang) -> dict[str, bytes]:
    from sections._io import dump
    c = lang.spec.extra.get(KIND)
    if c is None or c.empty:
        return {}
    return {"culture.txt": c.source.encode("utf-8"), "culture.json": dump(_tongue(lang.spec, c).culture.to_json())}


def load(files: dict[str, bytes]):
    from culture import parse as read
    return read(files.get("culture.txt", b"").decode("utf-8"))


def check(obj) -> list[str]:
    from culture.generate import lint
    return lint(obj)


def describe(obj) -> str:
    seeds = "; ".join(f"{k} {', '.join(v)}" for k, v in obj.seeds.items())
    return (f"{len(obj.classes) or 'default'} classes, {len(obj.levels) or 'generated'} register levels, "
            f"{len(obj.sayings)} authored sayings" + (f"; seeds {seeds}" if seeds else ""))


def score(lang, obj, lines: list[str]) -> dict:
    """Every saying both ways: its English (or literal) to its native line, and its native line back to its meaning."""
    t = _tongue(lang.spec, obj)
    c = t.culture
    ok = sum(1 for s in c.sayings if t.say(s.english[0] if s.english else s.literal)[0] == s.native
             and t.read(s.native).get("meaning") == s.meaning)
    return {"culture_sayings": f"{ok}/{len(c.sayings)}", "culture_levels": len(c.levels)}


def render(obj) -> str:
    """The culture's list sections again: the source as written (comments and order kept)."""
    return obj.source
