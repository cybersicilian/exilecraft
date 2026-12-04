"""The register hook both translation directions apply (docs/conlang-culture.md § Translation).

Forward: `forward_spec(level, spec)` writes the level's pronoun and word swaps into a copy of the lexicon (compile that),
then `dress(level, pairs, english, spec)` adds its affixes on the finite word, its particle and its vocative to the
network's (word, gloss) pairs. Back: `undress(culture, text, spec)` takes them off again and names the level, and the
plain text goes to the reverse translator. With no level every call hands its input back."""
from __future__ import annotations

import json
import re

import words as W
from english import guess_pos
from spec import Spec

from .model import Culture, Level

PERSON = re.compile(r"-([123])(SG|PL)(?:\.\w+)?\b")
FINITE_GLOSS = {"can", "must", "may", "shall", "will", "was", "were", "is", "are", "be", "am"}
TOKEN = re.compile(r"[\w'’-]+|[^\w\s]")
PUNCT = set(".!?;:,")


def copy(s: Spec) -> Spec:
    """A spec that shares nothing with `s` (Spec.to_json hands back its own dicts, and coining writes into them)."""
    return Spec.from_json(json.loads(json.dumps(s.to_json())))


def forward_spec(level: Level | None, s: Spec) -> Spec:
    """A copy of the spec with the level's pronoun and word swaps in its lexicon."""
    if level is None or not (level.pronouns or level.words):
        return s
    d = json.loads(json.dumps(s.to_json()))  # to_json shares the lexicon's dicts: copy before changing
    lex = d["lexicon"]
    for lemma, word in {**level.pronouns, **level.words}.items():
        sec = next((k for k, v in lex.items() if lemma in v), None)
        if sec is None:
            sec = "pronouns" if lemma in level.pronouns else {"noun": "nouns", "verb": "verbs",
                                                              "adj": "adjectives"}.get(guess_pos(lemma), "nouns")
        lex.setdefault(sec, {})[lemma] = word
    return Spec.from_json(d)


def finite(pairs: list[tuple[str, str]], s: Spec) -> int:
    """The word that carries person, else the modal or copula, else the first verb; -1 if none."""
    for i, (_, g) in enumerate(pairs):
        if PERSON.search(g):
            return i
    roots = [g.split("-")[0].strip("<>").lower() for _, g in pairs]
    for i, r in enumerate(roots):
        if r in FINITE_GLOSS or r in s.g["modals"]:
            return i
    verbs = s.lex("verbs")
    for i, (r, (_, g)) in enumerate(zip(roots, pairs)):
        if r in verbs or (g.startswith("<") and guess_pos(r) == "verb"):
            return i
    return -1


def subject_person(pairs: list[tuple[str, str]], english: str, at: int) -> str:
    """1, 2 or 3: from the finite word's person ending, else the English subject."""
    m = PERSON.search(pairs[at][1]) if at >= 0 else None
    if m:
        return m.group(1)
    ws = [w for w in re.findall(r"[a-z']+", english.lower()) if w not in ("did", "do", "does", "will", "shall")]
    first = ws[0] if ws else ""
    return "1" if first in ("i", "we") else "2" if first == "you" else "3"


def dress(level: Level | None, pairs: list[tuple[str, str]], english: str, s: Spec) -> list[tuple[str, str]]:
    if level is None:
        return pairs
    out = list(pairs)
    at = finite(out, s)
    person = subject_person(out, english, at)
    if at >= 0:
        for affix, tag, on in ((level.verb, "POL", True), (level.honorific, "HON", person == "2"),
                               (level.humble, "HUM", person == "1")):
            if affix and on:
                word, gloss = out[at]
                parts = W.attach(s, word, affix)
                if len(parts) == 1:
                    new = [(parts[0], f"{gloss}-{tag}")]
                elif affix.startswith("+"):
                    new = [(word, gloss), (parts[1], tag)]
                else:
                    new = [(parts[0], tag), (word, gloss)]
                out[at:at + 1] = new
                if affix.endswith("+"):
                    at += 1
    if level.particle:
        word = level.particle.strip("+")
        if level.particle.endswith("+"):
            out.insert(0, (word, "PRT"))
        else:
            end = len(out) - 1 if out and out[-1][0] in PUNCT else len(out)
            out.insert(end, (word, "PRT"))
    if level.vocative and level.title:
        out = [(level.title, "TITLE"), (",", ",")] + out
    return _capitals(out, s)


def _capitals(pairs: list[tuple[str, str]], s: Spec) -> list[tuple[str, str]]:
    """Only the first word is capitalised; names keep their own capitals."""
    names = set(s.names.values()) | {w for n in s.names.values() for w in n.split()}
    fixed = []
    for i, (w, g) in enumerate(pairs):
        if i == 0:
            w = w[:1].upper() + w[1:]
        elif w not in names and w[:1].isupper() and g not in ("TITLE",):
            w = w[:1].lower() + w[1:]
        fixed.append((w, g))
    return fixed


def undress(c: Culture, text: str, s: Spec) -> tuple[str, str, list[str]]:
    """(text without the level's particle, title and affixes, the level that best explains the line or "", the marks
    found). Every level is tried; the one whose marks account for most of the line wins, and with none the line is
    plain. The level's pronouns and swapped words stay: back-translate with forward_spec(level)'s reverse network."""
    toks = TOKEN.findall(text)
    best: tuple[int, str, list[str], list[str]] = (0, "", toks, [])
    titles = {a.native.lower() for a in c.address if a.key.startswith("title.")}
    for lv in c.levels:
        got, notes = _strip(lv, list(toks), titles, s)
        if len(notes) > best[0]:
            best = (len(notes), lv.name, got, notes)
    if not best[1]:  # no marks: the line is in the level that marks nothing, when there is exactly one
        bare = [lv.name for lv in c.levels if not (lv.pronouns or lv.words or lv.verb or lv.honorific or lv.humble
                                                   or lv.particle or lv.vocative)]
        best = (0, bare[0] if len(bare) == 1 else "", best[2], best[3])
    plain = W.render(best[2]) if best[2] else ""
    return (plain[:1].upper() + plain[1:]), best[1], best[3]


def _strip(lv: Level, toks: list[str], titles: set[str], s: Spec) -> tuple[list[str], list[str]]:
    notes: list[str] = []
    if lv.vocative and len(toks) > 1 and toks[0].lower() in titles:
        notes.append(f"title {toks[0]}")
        toks = toks[2:] if toks[1] == "," else toks[1:]
    if lv.particle:
        word = lv.particle.strip("+").lower()
        idx = [i for i, t in enumerate(toks) if t.lower() == word]
        if idx:
            i = idx[0] if lv.particle.endswith("+") else idx[-1]
            notes.append(f"particle {toks[i]}")
            del toks[i]
    for k, v in {**lv.pronouns, **lv.words}.items():  # evidence only: the level's own reverse network reads them
        if any(tk.lower() == v.lower() or (len(v) >= 3 and tk.lower().startswith(v.lower())) for tk in toks):
            notes.append(f"{v} for {k}")
    known = {w.lower() for w in s.all_words()}
    for affix in (lv.humble, lv.honorific, lv.verb):  # the reverse of the order dress adds them
        if affix and not affix.startswith("+") and not affix.endswith("+"):
            for i, t in enumerate(toks):
                stem = _unaffix(s, t, affix)
                if stem and t.lower() not in known and _finite_root(s, stem, lv):
                    notes.append(f"{t} for {stem} ({affix})")
                    toks[i] = stem
                    break
        elif affix:
            word = affix.strip("+").lower()
            if word in (t.lower() for t in toks):
                notes.append(f"particle {word} ({affix})")
                toks = [t for t in toks if t.lower() != word]
    if toks:
        toks[0] = toks[0][:1].upper() + toks[0][1:]
    return toks, notes


def _finite_root(s: Spec, stem: str, lv: Level) -> bool:
    """Whether a stem could be the finite word: it comes down to a verb, modal or copula root (the lexicon's or the
    level's own swaps) once the language's tense, person and other endings are taken off. Keeps a level's ending from
    being read off a noun that merely ends the same way (Tazhri busor-i, "of the prince", is not busor + -ri)."""
    g = s.g
    roots = {w.lower() for w in s.lex("verbs").values()} | {str(w).lower() for w in g["modals"].values() if w}
    roots |= {str(w).lower() for w in g["copula"].values() if w} | {w.lower() for w in lv.words.values()}
    marks = [a for a in [*g["affixes"].values(), *g["person"].values(), lv.verb, lv.honorific, lv.humble]
             if isinstance(a, str) and a and not a.startswith("+") and not a.endswith("+")]
    seen, todo = set(), [stem]
    while todo:
        w = todo.pop()
        if w.lower() in roots:
            return True
        if w in seen or len(seen) > 64:
            continue
        seen.add(w)
        todo += [x for x in (_unaffix(s, w, a) for a in marks) if x]
    return False


def _unaffix(s: Spec, word: str, affix: str) -> str:
    if affix.endswith("-"):
        pre = affix[:-1]
        return word[len(pre):] if word.lower().startswith(pre.lower()) and len(word) > len(pre) + 1 else ""
    end = affix.lstrip("-")
    for k in (len(end), len(end) + 1):
        stem = word[:-k] if len(word) > k + 1 else ""
        if stem and W.suffix(s, stem, end) == word:
            return stem
    return ""


__all__ = ["forward_spec", "dress", "undress", "finite", "Culture", "Level"]


# --- the translation lane's view: plain data per speaker and listener (tools/conlang/register.py applies it) -------
from dataclasses import dataclass, field  # noqa: E402


@dataclass(frozen=True)
class RegisterRules:
    """What a level does to a line, as plain data. Empty fields do nothing.

    roots: English lemma -> the language's root at this level, used where the network picks the root, so endings,
           case and agreement still apply (a formal "you", a high word for "hall"). Lemmas the lexicon lacks too.
    words: the same swaps as whole words, for those whose plain word the lexicon has (use roots or words, not both).
    verb_mark: affix on the finite word, whoever the subject. honorific_mark: on it when the subject is the listener
    (2nd person); humble_mark: when it is the speaker (1st person). particle: (word, "start" | "end").
    address: the listener's title, said first (followed by a comma)."""
    level: str = ""
    roots: dict[str, str] = field(default_factory=dict)
    words: dict[str, str] = field(default_factory=dict)
    verb_mark: str = ""
    honorific_mark: str = ""
    humble_mark: str = ""
    particle: tuple[str, ...] = ()
    address: str = ""


_resolved: dict[int, tuple[object, Culture]] = {}


def resolved(s: Spec) -> Culture:
    """The spec's culture (spec.extra["culture"]) with classes, levels and titles filled, coined the same way the
    sayings' generator coins them. Cached per spec object."""
    hit = _resolved.get(id(s))
    if hit and hit[0] is s:
        return hit[1]
    from . import generate, steady
    c = s.extra.get("culture") or Culture()
    scratch = steady(copy(s))
    out = generate.resolve(c, s.seed, None, lambda e: W.coin(scratch, e))
    _resolved[id(s)] = (s, out)
    return out


def classes(s: Spec) -> list[str]:
    return [k.name for k in resolved(s).classes]


def rules(s: Spec, speaker: str, listener: str) -> RegisterRules:
    """The rules a speaker of one class uses to a listener of another; RegisterRules() with no culture."""
    lvl = resolved(s).level(speaker, listener)
    if lvl is None:
        return RegisterRules()
    swaps = {**lvl.pronouns, **lvl.words}
    plain = {k: next((lex[k] for lex in s.lexicon.values() if k in lex), "") for k in swaps}
    p = lvl.particle
    return RegisterRules(lvl.name, swaps, {plain[k]: v for k, v in swaps.items() if plain[k]}, lvl.verb,
                         lvl.honorific, lvl.humble,
                         (p.strip("+"), "start" if p.endswith("+") else "end") if p else (),
                         lvl.title if lvl.vocative else "")
