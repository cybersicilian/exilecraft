"""A language's letters, from its spec: which letters (and digraphs) its words use, and what sound each one is.

The font generator draws a glyph from a letter's sound features, so this module's job is to turn a spec's words
(`Spec.all_words()`, its names and its `sounds`) into an inventory of graphemes, each with features:

- a consonant: (place, manner, voiced), place one of lab tip pal back glot;
- a vowel: (height, backness, rounded);
- a letter with an accent: its base letter's features plus the accent (from the Unicode decomposition);
- anything else: no features, so the generator gives it a fresh mark of its own.

Digraphs (sh, th, zh, ...) are one letter when the spec's sounds list them, when `# script.digraphs:` names them,
or when a common h-digraph appears in at least two words. `spell()` turns text into the font's characters: lower
case, each digraph as one private-use character."""
from __future__ import annotations

import re
import unicodedata
from collections import Counter
from dataclasses import dataclass, field

# --- sound features of the letters a romanised conlang uses (IPA letters too, for specs that write them) --------
CONSONANTS: dict[str, tuple[str, str, bool]] = {
    "p": ("lab", "stop", False), "b": ("lab", "stop", True), "m": ("lab", "nasal", False),
    "f": ("lab", "fric", False), "v": ("lab", "fric", True), "ph": ("lab", "fric", False),
    "w": ("lab", "glide", True),
    "t": ("tip", "stop", False), "d": ("tip", "stop", True), "n": ("tip", "nasal", False),
    "s": ("tip", "sib", False), "z": ("tip", "sib", True), "th": ("tip", "fric", False), "þ": ("tip", "fric", False),
    "θ": ("tip", "fric", False), "dh": ("tip", "fric", True), "ð": ("tip", "fric", True),
    "l": ("tip", "liquid", False), "r": ("lab", "liquid", False),
    "sh": ("pal", "sib", False), "ʃ": ("pal", "sib", False), "zh": ("pal", "sib", True), "ʒ": ("pal", "sib", True),
    "ch": ("pal", "stop", False), "c": ("pal", "stop", False), "j": ("pal", "stop", True),
    "ny": ("pal", "nasal", False), "ɲ": ("pal", "nasal", False), "y": ("pal", "glide", True),
    "k": ("back", "stop", False), "g": ("back", "stop", True), "q": ("back", "stop", False),
    "ng": ("back", "nasal", False), "ŋ": ("back", "nasal", False),
    "kh": ("back", "fric", False), "x": ("back", "fric", False), "χ": ("back", "fric", False),
    "gh": ("back", "fric", True), "ɣ": ("back", "fric", True),
    "h": ("glot", "fric", False),
}
VOWELS: dict[str, tuple[str, str, bool]] = {
    "i": ("close", "front", False), "e": ("mid", "front", False), "a": ("open", "central", False),
    "o": ("mid", "back", True), "u": ("close", "back", True), "ə": ("mid", "central", False),
    "æ": ("open", "front", False), "ɑ": ("open", "back", False), "ɛ": ("mid", "front", False),
    "ɔ": ("mid", "back", True), "ø": ("mid", "front", True), "œ": ("mid", "front", True),
    "ɨ": ("close", "central", False), "ʉ": ("close", "central", True), "ɪ": ("close", "front", False),
    "ʊ": ("close", "back", True),
}
ACCENTS = {"́": "acute", "̀": "grave", "̂": "circumflex", "̈": "diaeresis", "̄": "macron",
           "̃": "tilde", "̊": "ring", "̌": "caron", "̆": "breve", "̧": "cedilla"}
H_DIGRAPHS = ("sh", "zh", "ch", "th", "dh", "kh", "gh", "ph")
PUA = 0xE000   # digraphs take private-use characters from here, in inventory order
PUNCT = ".,;:!?-'\"()"


@dataclass
class Letter:
    grapheme: str            # as the language writes it: "a", "sh", "é"
    char: str                # the font's character for it: itself, or a private-use one for a digraph
    kind: str                # consonant | vowel | other
    features: tuple = ()     # (place, manner, voiced) or (height, backness, rounded)
    accent: str = ""         # for a letter with a diacritic: the accent's name
    count: int = 0           # how often the language's words use it
    folded_from: str = ""    # an accented letter's base, when the base is known

    def label(self) -> str:
        return self.grapheme


@dataclass
class Inventory:
    letters: list[Letter]
    digraphs: list[str]
    base: int
    words: list[str] = field(default_factory=list)

    def by_grapheme(self) -> dict[str, Letter]:
        return {l.grapheme: l for l in self.letters}

    def spell(self, text: str) -> str:
        return spell(text, self.digraphs, {l.grapheme: l.char for l in self.letters})


def spell(text: str, digraphs: list[str], chars: dict[str, str]) -> str:
    """Text in the language's romanisation to the font's characters: lower case, each digraph as one character."""
    s = unicodedata.normalize("NFC", text.lower())
    for dg in sorted(digraphs, key=len, reverse=True):
        s = s.replace(dg, chars[dg])
    return s


def _words(spec) -> list[str]:
    ws = set(spec.all_words()) | set(getattr(spec, "names", {}).values())
    out = []
    for w in ws:
        out += re.findall(r"[^\W\d_]+", unicodedata.normalize("NFC", w.lower()))
    return sorted(set(out))


def _sound_units(spec) -> set[str]:
    snd = spec.sounds or {}
    units: set[str] = set()
    for k in ("onsets", "nuclei", "codas"):
        v = snd.get(k) or {}
        units.update(x.lower() for x in (v if isinstance(v, (dict, list)) else []))
    return units


def find_digraphs(spec, words: list[str], opts: dict) -> list[str]:
    said = opts.get("digraphs", "").strip()
    if said:
        return [] if said.lower() == "none" else said.lower().split()
    found = {u for u in _sound_units(spec) if len(u) > 1 and u.isalpha()}
    for dg in H_DIGRAPHS:
        if sum(1 for w in words if dg in w) >= 2:
            found.add(dg)
    return sorted(found, key=lambda d: (-len(d), d))


def _describe(g: str) -> tuple[str, tuple, str, str]:
    """(kind, features, accent, base) for a grapheme."""
    if g in CONSONANTS:
        return "consonant", CONSONANTS[g], "", ""
    if g in VOWELS:
        return "vowel", VOWELS[g], "", ""
    d = unicodedata.normalize("NFD", g)
    base, marks = d[0], [ACCENTS.get(m, "") for m in d[1:]]
    if len(d) > 1 and all(marks) and (base in CONSONANTS or base in VOWELS):
        kind, feats, _, _ = _describe(base)
        return kind, feats, "+".join(marks), base
    return "other", (), "", ""


def inventory(spec, opts: dict | None = None) -> Inventory:
    """Every letter the language's words, names and sounds use, most used first, each with its sound features."""
    opts = opts or {}
    words = _words(spec)
    digraphs = find_digraphs(spec, words, opts)
    counts: Counter[str] = Counter()
    for w in words:
        i = 0
        while i < len(w):
            dg = next((d for d in digraphs if w.startswith(d, i)), None)
            counts[dg or w[i]] += 1
            i += len(dg) if dg else 1
    for u in _sound_units(spec):   # a sound the language may coin with, even if no listed word has it yet
        if u in digraphs or len(u) == 1:
            counts.setdefault(u, 0)
    for extra in opts.get("letters", "").lower().split():
        counts.setdefault(extra, 0)
    order = sorted(counts, key=lambda g: (-counts[g], g))
    letters = []
    pua = PUA
    for g in order:
        if len(g) > 1:
            ch, pua = chr(pua), pua + 1
        else:
            ch = g
        kind, feats, accent, base = _describe(g)
        letters.append(Letter(g, ch, kind, feats, accent, counts[g], base))
    base = int(spec.g.get("numbers", {}).get("base", 10) or 10)
    return Inventory(letters, digraphs, base, words)
