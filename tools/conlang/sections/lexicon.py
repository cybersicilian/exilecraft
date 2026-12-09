"""lexicon/: the words. words.json (class -> english -> word), names.json, coined.json (words the compiler coined
and kept), genders.json (english -> gender class), sounds.json (the coinage seed and sound weights). Source:
lossless, so it reopens and saves back identical."""
from __future__ import annotations

from sections._io import dump, undump

KIND, VERSION = "lexicon", 1
SPEC_KEYS = ("lexicon", "names", "coined", "genders", "sounds", "seed")
FILES = {"words.json": ("lexicon",), "names.json": ("names",), "coined.json": ("coined",),
         "genders.json": ("genders",), "sounds.json": ("seed", "sounds")}


def parse(text: str) -> dict:
    from spec import Spec
    d = Spec.from_list(text, "_").to_json()
    return {k: d[k] for k in SPEC_KEYS}


def pack(lang) -> dict[str, bytes]:
    d = lang.spec.to_json()
    return {f: dump(d[keys[0]] if len(keys) == 1 else {k: d[k] for k in keys}) for f, keys in FILES.items()}


def load(files: dict[str, bytes]) -> dict:
    out: dict = {}
    for f, keys in FILES.items():
        if f not in files:
            continue
        v = undump(files[f])
        out |= {keys[0]: v} if len(keys) == 1 else {k: v.get(k) for k in keys}
    return out


def check(obj: dict) -> list[str]:
    out: list[str] = []
    spelled: dict[str, str] = {}
    for sec, words in (obj.get("lexicon") or {}).items():
        for en, w in words.items():
            if not w.strip():
                out.append(f"{sec}: {en!r} has no word")
            elif any(c.isspace() for c in w) and not w.startswith("@"):
                out.append(f"{sec}: {en} = {w!r} has a space in it (one word per line)")
    for en, w in (obj.get("coined") or {}).items():
        if w in spelled and spelled[w] != en:
            out.append(f"coined {w!r} spells both {spelled[w]} and {en}")
        spelled[w] = en
    return out


def describe(obj: dict) -> str:
    n = sum(len(v) for v in (obj.get("lexicon") or {}).values())
    return f"{n} words, {len(obj.get('names') or {})} names, {len(obj.get('coined') or {})} coined"
