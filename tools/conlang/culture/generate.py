"""Seeds -> motifs -> sayings, the same on every machine. `resolve` takes the authored culture and fills what it leaves
empty: default classes, levels by hierarchy (their forms coined from the language's sounds), titles, and per class a
few idioms and aphorisms built from the seeds' motifs, plus the people's oath, curse, insult and euphemism. Native
text is the language's own translation of the literal (a function passed in), so it reads back. Authored lines win."""
from __future__ import annotations

import hashlib
import re
from collections.abc import Callable
from dataclasses import replace

from .model import (DEFAULT_CLASSES, DOMAIN_SEED, FLAT_RANKS, SEED_KEYS, Culture, Klass, Level, Saying, _norm)
from .motifs import FALLBACK, LEVELS, MEANINGS, MOTIFS, OATHS, TITLES

SAME_PLURAL = {"sheep", "fish", "deer", "elk", "moss", "salt", "bread", "milk", "meat", "loot", "dust", "grass", "ore"}
IRREGULAR = {"ox": "oxen", "mouse": "mice", "goose": "geese", "wolf": "wolves", "leaf": "leaves", "knife": "knives"}
SLOT = re.compile(r"\{(\w+)(:pl)?\}")


def pick(seed: str, *key: object) -> int:
    return int.from_bytes(hashlib.sha256("|".join(map(str, (seed, *key))).encode()).digest()[:8], "big")


def plural(word: str) -> str:
    if word in SAME_PLURAL:
        return word
    if word in IRREGULAR:
        return IRREGULAR[word]
    return word + ("es" if re.search(r"(s|x|ch|sh)$", word) else "s")


def motif(c: Culture, seed: str, slot: str, categories: list[str], *key: object) -> str:
    """A word for a slot, from the seeds of the class's categories first, then any seed, then the fallback."""
    for cats in (categories, list(SEED_KEYS)):
        pool = sorted({MOTIFS[cat][v][slot] for cat in cats for v in c.seeds.get(cat, [])
                       if v in MOTIFS.get(cat, {}) and slot in MOTIFS[cat][v]})
        if pool:
            return pool[pick(seed, slot, *key) % len(pool)]
    return FALLBACK[slot]


def fill(c: Culture, seed: str, template: str, categories: list[str], *key: object) -> str:
    def one(m: re.Match) -> str:
        word = motif(c, seed, m.group(1), categories, *key)
        return plural(word) if m.group(2) else word
    return SLOT.sub(one, template.replace("{beast}s", "{beast:pl}"))


def resolve(c: Culture, seed: str, translate: Callable[[str], str] | None, coin: Callable[[str], str]) -> Culture:
    """The culture with what the seeds make added (unless `generate = no`). Pure: `c` is left as it was. With no
    `translate`, only classes, levels and titles (no network needed: what the register hook reads)."""
    if c.options.get("generate", "yes").lower() in ("no", "false", "0"):
        return c
    out = replace(c, classes=list(c.classes), levels=list(c.levels), address=list(c.address),
                  sayings=list(c.sayings), problems=list(c.problems))
    hierarchy = (c.seeds.get("hierarchy") or ["steep"])[0]
    if not out.classes:
        flat = hierarchy == "flat"
        out.classes = [Klass(n, FLAT_RANKS[n] if flat else r, d) for n, r, d in DEFAULT_CLASSES]
    if not out.levels:
        out.levels = _levels(LEVELS.get(hierarchy, LEVELS["steep"]), coin)
    for k in out.classes:
        if out.term(f"title.{k.name}") is None:
            eng = TITLES.get(k.name, k.name)
            out.address.append(Saying("address", _cap(coin(eng)), eng, key=f"title.{k.name}", generated=True))
    if translate is None:
        return out
    n = int(c.options.get("per_class", "2"))
    for k in out.classes:
        _class_sayings(out, seed, k, n, translate)
    for kind, template, meaning, english in OATHS:
        if any(s.kind == kind for s in out.sayings):
            continue
        literal = fill(out, seed, template, list(SEED_KEYS), kind)
        out.sayings.append(Saying(kind, translate(literal), literal, meaning, ("all",), english, generated=True))
    return out


def _class_sayings(c: Culture, seed: str, k: Klass, n: int, translate: Callable[[str], str]) -> None:
    """Up to n sayings for one class (authored ones count). A meaning another class already has is shared with this
    one only when nothing new is left, so each English idiom answers to one native line."""
    cats = sorted({DOMAIN_SEED[d] for d in k.domains}) or list(SEED_KEYS)
    mine = {_norm(s.meaning) for s in c.sayings if s.said_by(k.name)}
    english = {_norm(e) for s in c.sayings if not s.generated for e in s.english}
    fits = [m for m in MEANINGS if set(m[4]) & set(k.domains)] or list(MEANINGS)
    fits.sort(key=lambda m: pick(seed, k.name, m[0]))
    chosen: list = []
    for kind in ("idiom", "aphorism"):  # one of each first, then by the order drawn
        chosen += [m for m in fits if m[1] == kind][:1]
    chosen += [m for m in fits if m not in chosen]
    chosen = [m for m in chosen if _norm(m[3]) not in mine and not any(_norm(e) in english for e in m[5])]
    made = sum(1 for s in c.sayings if s.said_by(k.name) and not s.generated and "all" not in s.classes)
    others = {_norm(s.meaning): s for s in c.sayings if s.generated}
    for mid, kind, template, meaning, _, eng in [m for m in chosen if _norm(m[3]) not in others] + \
            [m for m in chosen if _norm(m[3]) in others]:
        if made >= n:
            break
        shared = others.get(_norm(meaning))
        if shared:
            shared.classes = (*shared.classes, k.name)
        else:
            literal = fill(c, seed, template, cats, k.name, mid)
            c.sayings.append(Saying(kind, translate(literal), literal, meaning, (k.name,), eng, generated=True))
        made += 1


def _levels(table, coin: Callable[[str], str]) -> list[Level]:
    """Default levels, their forms coined: a pronoun per level, a polite ending, a particle, a humble ending."""
    out = []
    for name, when, rules in table:
        lv = Level(name, when, generated=True)
        if "pronoun" in rules:
            lv.pronouns = {"you": _syllable(coin(f"{name} you"), 2), "your": _syllable(coin(f"{name} your"), 2)}
        if "verb" in rules:
            lv.verb = "-" + _syllable(coin(f"{name} politely"))
        if "humble" in rules:
            lv.humble = "-" + _syllable(coin("humbly"))
        if "particle" in rules:
            lv.particle = "+" + _syllable(coin(f"{name} pray"))
        lv.vocative = "vocative" in rules
        out.append(lv)
    return out


def _syllable(word: str, n: int = 1) -> str:
    """The word's first n syllables, closed by the next consonant when there is one ("snotatar", 2 -> "snotat")."""
    m = re.match(r"(?:[^aeiou]*[aeiou]+){%d}[^aeiou]?" % n, word.lower())
    return m.group(0) if m else word.lower()


def _cap(w: str) -> str:
    return w[:1].upper() + w[1:]


def lint(c: Culture) -> list[str]:
    """Problems a person should fix, read from the culture alone (no network): unknown seeds and domains, sayings
    and pairs naming classes or levels that aren't there, levels no pair of classes reaches."""
    out = list(c.problems)
    for k, vals in c.seeds.items():
        known = {"flat", "steep", "caste"} if k == "hierarchy" else set(MOTIFS.get(k, {}))
        out += [f"seed {k} = {v} is not one the generator knows ({', '.join(sorted(known))})" for v in vals
                if v not in known]
    classes = c.classes or [Klass(n, r, d) for n, r, d in DEFAULT_CLASSES]
    names, levels = {k.name for k in classes}, {lv.name for lv in c.levels}
    out += [f"the {s.kind} {s.native!r} names class {x}, which is not listed" for s in c.sayings for x in s.classes
            if x != "all" and x not in names]
    for (a, b), lv in c.pairs.items():
        out += [f"pair {a} -> {b}: no class {x}" for x in (a, b) if x not in names]
        out += [f"pair {a} -> {b}: no level {lv}" for _ in [0] if lv not in levels]
    if c.levels:
        probe = replace(c, classes=classes)
        used = {probe.level(a.name, b.name).name for a in classes for b in classes}
        out += [f"level {lv.name}: no pair of classes reaches it" for lv in c.levels if lv.name not in used]
    return out
