"""Reading a seed's [examples] against the compiler, to find where each unstated switch's value could come from.

The compiler translates each example's English with a probe grammar in which every ending switch (every route
marked `ending`: affixes, cases, persons, articles, gender marks, aspects, evidentials, the complementizer ...)
spells a stand-in of its own, `-q7z`. A recorder on `words.inflect` reads each word's root, and the stand-ins on
it say which switches the network put on that word, in the order they go on. Nothing here knows what a feature
means, so a switch the compiler learns tomorrow is read the same way once its route says it is an ending.

Each word of the example's own translation is then matched to the network's word whose root it holds; what is
left on it before and after the root, and the words nothing explains, are the evidence: a leftover "-en" on every
plural noun votes for `plural: -en`, a lone "ta" before every past verb for `past: ta+`, a lone "ku" at the start
of every question for `question: ku start`. Votes only propose; the search keeps a value only when the compiled
translator says the examples better with it."""
from __future__ import annotations

import re
from collections import Counter
from contextlib import contextmanager
from dataclasses import dataclass, field

import words
from english import BE, MODAL, REPORT, classify
from spec import Spec
from translator import compile_spec, translate

from infer.switches import Votes, get, is_ending, with_switches

STAND_IN = re.compile(r"q(\d+)z")
TOKENS = re.compile(r"[^\s.,;:!?]+")


@dataclass
class Unit:
    """One word the network said: its root, and the switches whose endings it carries, in the order they go on
    (each with its gendered form when the word has a gender: person.3sg and person.3sg.f); where it sits in the
    example's own line, and what is left on that word before and after the root."""
    root: str
    tags: list[tuple[str, ...]]
    tok: int = -1
    pre: str = ""
    suf: str = ""


@dataclass
class Line:
    en: str
    toks: list[str]
    units: list[Unit] = field(default_factory=list)
    loose: list[int] = field(default_factory=list)   # tokens no known root explains


def tokens(text: str) -> list[str]:
    return TOKENS.findall(text.casefold())


def probe(s: Spec, endings: list[str]) -> tuple[Spec, list[str]]:
    """The spec with a stand-in for every ending switch (a word, like an article said alone, stays), and the
    switch each stand-in number names."""
    g = s.g
    names: list[str] = []
    vals: dict[str, str] = {}
    for case in sorted(set(g["roles"].values()) - {""} - set(g["cases"])):   # a role's case, so the network marks it
        endings = endings + [f"case.{case}"]
    for k in dict.fromkeys(endings):
        v = get(g, k)
        if not v or is_ending(v):
            vals[k] = f"-q{len(names)}z"
            names.append(k)
    return with_switches(s, vals), names


@contextmanager
def recording(into: list[tuple[str, dict, list]]):
    """Every (root, features, spelled words) the translator spells while this is open."""
    orig = words.inflect

    def rec(s, root, **kw):
        out = orig(s, root, **kw)
        into.append((root, kw, out))
        return out
    words.inflect = rec
    try:
        yield
    finally:
        words.inflect = orig


def read_lines(s: Spec, endings: list[str]) -> list[Line]:
    """Every example, its words matched to the probe network's words."""
    p, names = probe(s, endings)
    model, V = compile_spec(p)
    out = []
    for ex in s.examples:
        rec: list[tuple[str, dict, list]] = []
        with recording(rec):
            translate(model, V, ex["en"])
        units = []
        for root, kw, spelled in rec:
            g = kw.get("gender", "none")
            keys = [names[int(i)] for text, _ in spelled for i in STAND_IN.findall(text)]
            units.append(Unit(root.casefold(), [(k,) + ((f"{k}.{g}",) if g != "none" and k.startswith(
                ("person.", "article.")) else ()) for k in keys]))
        line = Line(ex["en"], tokens(ex["out"]), units)
        _align(line)
        out.append(line)
    return out


def _align(line: Line) -> None:
    """Each unit to the token holding its root: longest roots first, the smallest leftover, then the nearest place."""
    toks, units = line.toks, line.units
    n, m = max(len(units) - 1, 1), max(len(toks) - 1, 1)
    used: set[int] = set()
    for i in sorted(range(len(units)), key=lambda i: -len(units[i].root)):
        u = units[i]
        best = None
        for j, t in enumerate(toks):
            k = t.find(u.root) if u.root else -1
            if j in used or k < 0 or (len(u.root) == 1 and t != u.root):
                continue
            cost = (len(t) - len(u.root), abs(j / m - i / n))
            if best is None or cost < best[0]:
                best = (cost, j, k)
        if best:
            _, j, k = best
            used.add(j)
            u.tok, u.pre, u.suf = j, toks[j][:k], toks[j][k + len(u.root):]
    line.loose = [j for j in range(len(toks)) if j not in used]


# --- votes --------------------------------------------------------------------------------------------------------
def votes(s: Spec, lines: list[Line], fixed: dict[str, str]) -> Votes:
    """Candidate values for each switch, weighted by how much of the examples they would explain."""
    out: Votes = {}
    _segment(s, [u for line in lines for u in line.units if u.tok >= 0 and u.tags], fixed, out)
    for line in lines:
        for u in line.units:
            if u.tok >= 0 and u.tags:
                _particle_votes(line, u, out)
        _word_votes(s, line, out)
    return out


def _cuts(text: str, n: int):
    """Every way to cut text into n pieces in order (pieces may be empty)."""
    if n == 1:
        yield (text,)
        return
    for i in range(len(text) + 1):
        for rest in _cuts(text[i:], n - 1):
            yield (text[:i],) + rest


def _fits(s: Spec, piece: str, keys: tuple[str, ...], fixed: dict[str, str], side: str) -> bool:
    """A piece of leftover agrees with a switch the seed states (on that side of the root, or nothing there)."""
    vals = [fixed[k] for k in keys if k in fixed]
    if not vals:
        return True
    want = set()
    for v in vals:
        if side == "suf" and v.startswith("-"):
            want.add(v[1:])
        elif side == "pre" and v.endswith("-") and not v.startswith("-"):
            want.add(v[:-1])
        else:
            want.add("")   # said as a particle or a word, or on the other side: nothing here
    link = s.g["sandhi"].get("link", "")
    return piece in want or bool(link and piece in {link + w for w in want if w})


def _segment(s: Spec, units: list[Unit], fixed: dict[str, str], out: Votes) -> None:
    """How each word's leftover splits among the endings on it. Greedy and consistent: the (switch, value) that fits
    the most words wins (longest first on a tie), is fixed, and every later split must agree with it; then the next.
    "dareka darekan darekim velekum" fix past -ek first (four words), which leaves -a, -an, -im, -um to the
    persons; "-e" fits as many words but is shorter. Each pick gets a strong vote; every split also gives a small
    one, so the search has the runners-up to try."""
    obs = []
    for u in units:
        for side, text, tags in (("suf", u.suf, u.tags), ("pre", u.pre, list(reversed(u.tags)))):
            if text and len(text) <= 10 and len(tags) <= 6:
                obs.append((side, tags, list(_cuts(text, len(tags)))))
    note = lambda p, side: ("-" + p if side == "suf" else p + "-") if p else ""  # noqa: E731
    chosen: dict[str, str] = {}

    def one(k: str, piece: str, side: str) -> bool:
        if k in chosen:
            v = chosen[k]
            return piece == (v[1:] if side == "suf" and v.startswith("-") else
                             v[:-1] if side == "pre" and v.endswith("-") and not v.startswith("-") else "")
        return _fits(s, piece, (k,), fixed, side)

    def settled(k: str) -> bool:
        return k in chosen or k in fixed

    while True:
        tally: Counter = Counter()
        for side, tags, cuts in obs:
            fits = set()
            for cut in cuts:
                if all(any(one(k, p, side) for k in keys) for p, keys in zip(cut, tags)):
                    for p, keys in zip(cut, tags):   # a piece a settled switch explains credits no other
                        if p and not any(settled(k) and one(k, p, side) for k in keys):
                            fits |= {(k, note(p, side)) for k in keys if not settled(k)}
            tally.update(fits)
        if not tally:
            break
        # most words, then the longest value, then the more particular switch (person.3sg.f before person.3sg)
        (k, v), n = max(tally.items(), key=lambda kv: (kv[1], len(kv[0][1]), kv[0][0].count("."), kv[0]))
        chosen[k] = v
        out.setdefault(k, Counter())[v] += 10 + n
    for side, tags, cuts in obs:   # the small votes: every split, evenly
        for cut in cuts:
            for p, keys in zip(cut, tags):
                for k in keys:
                    if p and k not in fixed:
                        out.setdefault(k, Counter())[note(p, side)] += 1 / len(cuts)


def _particle_votes(line: Line, u: Unit, out: Votes) -> None:
    loose = set(line.loose)
    for step, form in ((-1, "{}+"), (1, "+{}")):
        j, d = u.tok + step, 1
        while j in loose and d <= 3:
            for keys in u.tags:
                for k in keys:
                    out.setdefault(k, Counter())[form.format(line.toks[j])] += 1 / (len(u.tags) * d)
            j, d = j + step, d + 1


def _word_votes(s: Spec, line: Line, out: Votes) -> None:
    """Words nothing explains, for the switches whose English trigger the sentence has: the copula in a sentence
    with "was", a modal with "can", an article with "the", the question word at either end of a question, the
    complementizer in a sentence with "that" or a verb of saying or knowing."""
    en = [w.lower() for w in re.findall(r"[A-Za-z]+", line.en)]
    loose = [line.toks[j] for j in line.loose]
    if not loose:
        return
    keys = set()
    for i, w in enumerate(en):
        if w in BE:
            keys.add("copula.past" if w in ("was", "were") else "copula.future" if i and en[i - 1] in ("will", "shall")
                     else "copula.present")
        if w in MODAL:
            keys.add(f"modal.{MODAL[w]}")
        if w == "the":
            keys.add("article.definite")
        if w in ("a", "an"):
            keys.add("article.indefinite")
    keys |= {f"{k}.{c}" for k in keys if k.startswith("article.") for c in s.g["gender"]["classes"]}
    for k in keys:
        for w in loose:
            out.setdefault(k, Counter())[w] += 1 / len(loose)
            for n in range(2, len(w)):
                out[k][w[:n]] += 0.5 / len(loose)
    if line.en.rstrip().endswith("?"):
        q = out.setdefault("question", Counter())
        if 0 in line.loose:
            q[f"{line.toks[0]} start"] += 1
        if len(line.toks) - 1 in line.loose:
            q[f"{line.toks[-1]} end"] += 1
    if "that" in en or any(classify(w, False, s.known).lemma in REPORT for w in en):
        c = out.setdefault("complementizer", Counter())
        for w in loose:
            c["+" + w] += 1 / len(loose)
            c[w + "+"] += 1 / len(loose)
