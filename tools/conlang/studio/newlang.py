"""A new language from five choices (Ian, 2026-12-04): word order, adpositions, how words change, its sounds and
its genders. Every choice has a default; the list starts with the core words coined in the chosen sounds, so it
translates at once, and everything is editable after."""
from __future__ import annotations

import json
import re
from pathlib import Path

from spec import CORE, Spec
from studio.docs import LANGUAGES

ORDERS = {"SVO": "SVOX", "SOV": "SOVX", "VSO": "VSOX", "VOS": "VOSX", "OVS": "OVSX", "OSV": "OSVX"}
SOUNDS = {
    "soft": {"onsets": {"l": 3, "m": 3, "n": 3, "v": 2, "s": 2, "h": 1, "y": 1, "w": 1},
             "nuclei": {"a": 4, "e": 3, "i": 3, "o": 2, "u": 1, "ae": 1}, "codas": {"n": 3, "l": 2, "s": 1},
             "onset_chance": 0.7, "coda_chance": 0.2, "final_coda_chance": 0.4},
    "rough": {"onsets": {"k": 3, "g": 2, "r": 3, "d": 2, "t": 2, "kh": 1, "z": 1, "gr": 1, "dr": 1},
              "nuclei": {"a": 3, "o": 3, "u": 3, "e": 1}, "codas": {"k": 3, "r": 3, "g": 2, "t": 2, "z": 1},
              "onset_chance": 0.9, "coda_chance": 0.45, "final_coda_chance": 0.7},
    "flowing": {"onsets": {"l": 3, "r": 3, "s": 2, "th": 2, "n": 2, "v": 1, "f": 1},
                "nuclei": {"a": 3, "e": 3, "i": 3, "ia": 1, "ae": 1, "o": 1}, "codas": {"n": 2, "l": 2, "r": 1, "s": 1},
                "onset_chance": 0.6, "coda_chance": 0.25, "final_coda_chance": 0.3},
    "clipped": {"onsets": {"t": 3, "k": 3, "p": 2, "s": 2, "b": 1, "d": 1}, "nuclei": {"a": 3, "i": 3, "u": 2, "e": 1},
                "codas": {"t": 3, "k": 3, "p": 1, "s": 1}, "onset_chance": 0.9, "coda_chance": 0.5,
                "final_coda_chance": 0.8},
}
ENDINGS = {"suffix": "-{}", "prefix": "{}-", "particle": "{}+"}   # particles stand before the word they mark
GENDERS = {"none": [], "m/f": ["# genders: m f", "# gender.default: m"],
           "animate/inanimate": ["# genders: an in", "# gender.default: in"]}
CLOSED = {"pronouns": ["i", "me", "my", "we", "us", "our", "you", "your", "he", "him", "his", "she", "her", "it",
                       "its", "they", "them", "their", "this", "that", "who", "what"],
          "determiners": ["all", "every", "many", "some", "no", "other"],
          "conjunctions": ["and", "but", "or", "if", "when", "because"],
          "prepositions": ["of", "in", "at", "on", "to", "from", "with", "under", "over", "before", "after", "near"]}


def _syllable(spec: Spec, tag: str, taken: set[str]) -> str:
    from words import Rng
    snd = spec.sounds
    for attempt in range(40):
        r = Rng(f"{spec.seed}/affix/{tag}/{attempt}")
        w = r.pick(snd["onsets"]) + r.pick(snd["nuclei"])  # never a bare vowel: it reads as too many things
        if r.chance(0.4):
            w += r.pick(snd["codas"])
        if w not in taken:
            taken.add(w)
            return w
    raise ValueError(f"no syllable left for {tag}")


def _coin(spec: Spec, en: str) -> str:
    """words.coin, and when a small palette has no short word left for a short one (we, of), a longer word."""
    from words import coin
    try:
        return coin(spec, en)
    except ValueError:
        for i in range(8):
            try:
                w = coin(spec, f"{en}{'_' * (4 - min(len(en), 3))}{i}")
                spec.coined[en] = w
                return w
            except ValueError:
                continue
        raise


def make_text(name: str, order: str = "SVO", adposition: str = "pre", endings: str = "suffix",
              sounds: str = "rough", gender: str = "none") -> str:
    """The new language's list."""
    if not name.strip():
        raise ValueError("a language needs a name")
    if order not in ORDERS or adposition not in ("pre", "post") or endings not in ENDINGS or sounds not in SOUNDS \
            or gender not in GENDERS:
        raise ValueError("pick from the choices offered")
    snd = SOUNDS[sounds]
    base = Spec(name, {}, {}, sounds=snd, seed=name.lower())
    body: list[str] = []
    for sec, ws in list(CORE.items()) + list(CLOSED.items()):
        body.append(f"[{sec}]")
        body += [f"{en} = {_coin(base, en)}" for en in ws if en not in ("be", "have")]
    taken: set[str] = set(base.coined.values())
    form = ENDINGS[endings]
    affix = {k: form.format(_syllable(base, k, taken)) for k in ("plural", "past", "future", "negative")}
    if endings == "particle":
        affix["plural"] = "+" + affix["plural"].rstrip("+")   # a plural particle follows its noun
    digits = ["_"] + [_syllable(base, f"digit{i}", taken) for i in range(1, 10)]
    head = [f"# name: {name}", f"# seed: {name.lower()}", "# sounds: " + json.dumps(snd),
            f"# order: {ORDERS[order]}", f"# adposition: {adposition}"]
    head += [f"# {k}: {v}" for k, v in affix.items()]
    head += [f"# base: 10", f"# digits: {' '.join(digits)}", f"# zero: {_syllable(base, 'zero', taken)}"]
    head += GENDERS[gender]
    text = "\n".join(head + body) + "\n"
    Spec.from_list(text, name)  # it must read
    return text


def create(name: str, **choices: str) -> Path:
    LANGUAGES.mkdir(parents=True, exist_ok=True)
    slug = re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-") or "language"
    p = LANGUAGES / f"{slug}.txt"
    if p.exists():
        raise ValueError(f"{p.name} exists: open it, or pick another name")
    p.write_text(make_text(name, **choices), encoding="utf-8")
    return p


def create_dialect(base: Path, name: str, shifts: list[list[str]]) -> Path:
    """A dialect list of `base`: its name, the sound changes; its own words, samples and mock-ups come after."""
    LANGUAGES.mkdir(parents=True, exist_ok=True)
    slug = re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-") or "dialect"
    p = LANGUAGES / f"{slug}.txt"
    if p.exists():
        raise ValueError(f"{p.name} exists: open it, or pick another name")
    rel = Path(base).resolve()
    rel_s = str(rel.relative_to(LANGUAGES.resolve())) if rel.is_relative_to(LANGUAGES.resolve()) else \
        __import__("os").path.relpath(rel, LANGUAGES)
    lines = [f"# name: {name}", f"# dialect_of: {rel_s}"] + [f"# shift: {a} > {b}" for a, b in shifts if a]
    p.write_text("\n".join(lines) + "\n", encoding="utf-8")
    return p


def set_shifts(text: str, shifts: list[list[str]]) -> str:
    """A dialect list with its `# shift:` lines replaced (they come in order, after `# dialect_of:`)."""
    lines = [x for x in text.splitlines() if not re.match(r"\s*#\s*shift\s*:", x)]
    at = next((i + 1 for i, x in enumerate(lines) if re.match(r"\s*#\s*dialect_of\s*:", x)), len(lines))
    lines[at:at] = [f"# shift: {a} > {b}" for a, b in shifts if a]
    return "\n".join(lines) + "\n"
