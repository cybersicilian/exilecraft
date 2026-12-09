"""script/: the language's writing system and its font, made by `tools/conlang/font/` from the spec and its
`# script.*` header lines (which the grammar section keeps, as written).

Files: script.json (every character, what it writes, its bitmap; enough to spell and read with no Python, as the
game's `names/Script.java` does), <Name>.ttf, specimen.png and minecraft/ (the bitmap font, its provider JSON).
Derived: the same spec always draws the same bytes, so `verify` rebuilds them and compares hashes.

The script hook for both directions of translation:

  spell(spec, text) -> glyph text         the language's words in its own characters
  read(spec, glyphs) -> text              the inverse; an abjad is read by its words (font/reader.py)
  readings(spec, glyphs) -> [[str]]        every reading of each token, for a caller that chooses by context
  looks_written(spec, text) -> bool        text holds the script's own characters, so `back` reads it first
  png(spec, text, path, scale)             a line of the script as a picture"""
from __future__ import annotations

import sys
from dataclasses import dataclass, field
from pathlib import Path

from sections._io import undump

FONT = Path(__file__).resolve().parent.parent / "font"
if str(FONT) not in sys.path:
    sys.path.insert(0, str(FONT))

KIND, VERSION = "script", 1
REQUIRES = ("lexicon", "grammar")
DERIVED = True
PUA = range(0xE000, 0xF900)


@dataclass
class Stored:
    """What a bundle holds: script.json read, and the files as they were."""
    meta: dict
    files: dict[str, bytes] = field(default_factory=dict)


_cache: dict[int, tuple[object, object]] = {}


def script_of(spec):
    """The language's Script (font/structures.py), built from the spec and its `# script.*` lines; cached per spec."""
    hit = _cache.get(id(spec))
    if hit and hit[0] is spec:
        return hit[1]
    from script import options
    from structures import build
    s = build(spec, options(spec, []))
    _cache.clear()
    _cache[id(spec)] = (spec, s)
    return s


def spell(spec, text: str) -> str:
    return script_of(spec).spell(text)


def read(spec, glyphs: str) -> str:
    return script_of(spec).read(glyphs)


def readings(spec, glyphs: str) -> list[list[str]]:
    return script_of(spec).readings(glyphs)


def looks_written(spec, text: str) -> bool:
    """True when the text holds characters only the script writes (its digraphs, syllables, blocks and signs live
    in the Private Use Area). Plain letters can be either, so `back --script` says so outright."""
    return any(ord(c) in PUA for c in text)


def png(spec, text: str, path: Path, scale: int = 4, spelled: bool = False) -> Path:
    """A line of text (romanised, or glyphs with spelled=True) drawn in the script, on a transparent ground."""
    from write import render
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    render(script_of(spec), text, scale, spelled=spelled).save(path)
    return path


# --- the section ---------------------------------------------------------------------------------------------------
def pack(lang) -> dict[str, bytes]:
    from script import make_font
    return make_font(lang.spec)


def load(files: dict[str, bytes]) -> Stored:
    return Stored(undump(files["script.json"]) if "script.json" in files else {}, dict(files))


def check(obj: Stored) -> list[str]:
    bad = []
    if not obj.meta:
        bad.append("no script.json")
    elif not obj.meta.get("units"):
        bad.append("script.json has no characters")
    if not any(p.endswith(".ttf") for p in obj.files):
        bad.append("no TrueType font")
    return bad


def describe(obj: Stored) -> str:
    m = obj.meta
    if not m:
        return ""
    return (f"{m.get('kind')}, {m.get('style')}, {m.get('cell')} px, {len(m.get('units', []))} characters; "
            f"Minecraft font {m.get('font')}")


def score(lang, obj: Stored, lines: list[str]) -> dict:
    """Spelled and read back: the language's words and its example sentences. (Not "lines" or "examples": the
    bundle's README reads those keys as the translator's.)"""
    import unicodedata
    s = script_of(lang.spec)
    words = s.inv.words
    texts = [unicodedata.normalize("NFC", e["out"].lower()) for e in lang.spec.examples if e.get("out")]
    return {"words": len(words), "words_read_back": sum(s.read(s.spell(w)) == w for w in words),
            "sentences": len(texts), "sentences_read_back": sum(s.read(s.spell(t)) == t for t in texts)}
