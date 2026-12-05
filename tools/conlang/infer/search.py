"""The search: try values for every switch the seed leaves open and keep each one the compiler says the examples
better with. Every candidate is run whole on every example through the hand-written network; nothing is fitted,
so the result is a grammar the network says exactly as it says the examples it gets right.

Score, compared in this order: examples translated exactly; examples (and [structure] mock-ups) whose known roots
come in the right order; fewer words wrong; fewer letters wrong. Coordinate descent: each sweep visits every open
switch in route order, keeps the best value for it at once, and the next switch is tried on top of that.

Speed: the network never reads an ending's sound or form (-x, x-, +x, x+), only whether it is there; both are
spelled afterwards by `words.inflect`. So two grammars that differ only in their endings' sounds and forms share
one compiled network and its decoded outputs (`Judge`), and trying one costs a re-spelling, not a compile.
tests/test_infer.py checks that premise on every example language."""
from __future__ import annotations

import copy
import hashlib
import json
import os
from collections import OrderedDict
from dataclasses import dataclass

from progress import Bar
from spec import Spec

from infer.align import read_lines, tokens, votes
from infer.routes import ROUTES, ending_keys
from infer.switches import get, is_ending, with_switches

SHOW = os.environ.get("CONLANG_PROGRESS") == "1" or (os.isatty(2) and not os.environ.get("CONLANG_QUIET"))
KEEP_NETS = 3   # compiled networks held at once (each is large; the 8 GB ceiling is shared)


@dataclass
class Score:
    exact: int
    order: int
    words: int
    letters: int
    lines: int

    def key(self) -> tuple[int, int, int, int]:
        return self.exact, self.order, -self.words, -self.letters

    def __str__(self) -> str:
        return f"{self.exact}/{self.lines} exact, {self.order}/{self.lines} in order"


@dataclass
class Change:
    key: str
    value: str
    before: str
    sweep: int
    gain: str      # what it bought, e.g. "exact 3 -> 5"


def edit(a, b) -> int:
    """Edit distance over two sequences (letters or words)."""
    prev = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        cur = [i]
        for j, y in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (x != y)))
        prev = cur
    return prev[-1]


def network_of(g: dict) -> str:
    """What the network is built from: the grammar with every ending (its sound and its form), the sandhi and the
    question word (which `translator.run` places and spells) blanked to whether they are there."""
    def blank(v):
        if isinstance(v, dict):
            return {k: blank(x) for k, x in v.items()}
        return ("~" if is_ending(v) else v) if isinstance(v, str) else v
    h = {k: (blank(v) if k not in ("order", "adposition", "case_on") else v) for k, v in g.items()}
    h["sandhi"] = {k: bool(v) for k, v in g.get("sandhi", {}).items()}
    h["question"] = bool(g.get("question", {}).get("word"))
    return json.dumps(h, sort_keys=True)


class Replay:
    """A compiled network that remembers what it decoded for each input, so a re-spelling skips the network."""

    def __init__(self, model):
        self.model, self.L, self.seen = model, model.L, {}

    def encode(self, x, trace=None):
        return hashlib.sha1(x.tobytes()).hexdigest(), x

    def decode(self, enc, queries, trace=None):
        key, x = enc
        if key not in self.seen or trace is not None:
            self.seen[key] = self.model.decode(self.model.encode(x, trace), queries, trace)
        return self.seen[key]


class Judge:
    """Scores a spec on its examples and mock-ups; remembers every grammar it has scored and the last few
    networks it compiled."""

    def __init__(self, s: Spec):
        self.examples = [(e["en"], e["out"]) for e in s.examples]
        self.mocks = [(m["en"], m["mock"]) for m in s.structure]
        self.seen: dict[str, Score] = {}
        self.nets: OrderedDict[str, tuple] = OrderedDict()
        self.compiled = self.spelled = 0

    def __call__(self, s: Spec) -> Score:
        k = json.dumps(s.grammar, sort_keys=True)
        if k not in self.seen:
            self.seen[k] = self._score(s)
        return self.seen[k]

    def net(self, s: Spec):
        """(network, vocabulary) for this spec: a held network when only endings' sounds differ, re-spelled."""
        os.environ["CONLANG_QUIET"] = "1"
        from translator import compile_spec
        k = network_of(s.grammar)
        if k in self.nets:
            self.nets.move_to_end(k)
            self.spelled += 1
        else:
            model, V = compile_spec(s)
            self.nets[k] = (Replay(model), V)
            self.compiled += 1
            while len(self.nets) > KEEP_NETS:
                self.nets.popitem(last=False)
        model, V = self.nets[k]
        V = copy.copy(V)
        V.spec = s
        return model, V

    def _score(self, s: Spec) -> Score:
        from translator import translate
        model, V = self.net(s)
        nb = s.g["numbers"]
        said = s.all_words() | set(s.names.values()) | set(nb.get("digits") or []) | set(nb.get("places") or [])
        roots = sorted({t for w in said | {nb.get("zero") or ""} for t in tokens(w)}, key=len, reverse=True)
        sc = Score(0, 0, 0, 0, len(self.examples) + len(self.mocks))
        for en, want in self.examples:
            got = translate(model, V, en)
            g, w = tokens(got), tokens(want)
            sc.exact += got == want
            sc.order += _rootseq(g, roots) == _rootseq(w, roots)
            sc.words += edit(g, w)
            sc.letters += edit(got.casefold(), want.casefold())
        if self.mocks:
            from structure import lemmatizer, units   # [structure] mock-ups, compared as structure.py does
            lemma = lemmatizer(s)
            for en, mock in self.mocks:
                want = units(mock, lemma)
                got = _cut_to(want, units(translate(model, V, en, True), lemma))
                d = edit(want, got)
                sc.order += d == 0
                sc.words += d
        return sc


def _rootseq(toks: list[str], roots: list[str]) -> list[str]:
    """The known roots (and number words) a line's words hold, in order: the longest in each word; words holding
    none are skipped."""
    out = []
    for t in toks:
        r = next((r for r in roots if (r in t if len(r) > 1 else r == t)), None)
        if r:
            out.append(r)
    return out


def _cut_to(mock: list[str], got: list[str]) -> list[str]:
    """A gloss cut to what a mock speaks of: tags only if the mock writes tags, articles only if it writes one."""
    tagged = lambda u: u.isupper() or u.startswith("-") or u.endswith("-")  # noqa: E731
    tags, arts = any(tagged(u) for u in mock), any(u in ("the", "a", "an") for u in mock)
    return [u for u in got if (tags or not tagged(u)) and (arts or u not in ("the", "a", "an"))]


def search(s: Spec, frozen: set[str], sweeps: int = 8) -> tuple[Spec, list[Change], Score, Judge]:
    """The spec with every open switch set to the value the examples bear out best; what changed, the score, and
    the judge (its counts say how many networks were compiled)."""
    judge = Judge(s)
    cur, best = s, judge(s)
    changes: list[Change] = []
    for sweep in range(1, sweeps + 1):
        if best.exact == len(judge.examples) and best.order == best.lines:
            break
        os.environ["CONLANG_QUIET"] = "1"
        ev = votes(cur, read_lines(cur, ending_keys(cur)), {k: get(cur.g, k) for k in frozen})
        before = cur
        cur, best = _together(cur, best, ev, judge, frozen, changes, sweep)
        plan = [(r, k) for r in ROUTES if not (r.order_only and best.order == best.lines)
                for k in r.keys(cur) if k not in frozen]
        moved = cur is not before
        with Bar(f"sweep {sweep}: {best}", len(plan)) as bar:
            bar.on = bar.on and SHOW
            for r, key in plan:
                top = None
                for patch in _patches(cur, key, r.values(cur, ev, key), frozen):
                    try:
                        trial = with_switches(cur, patch)
                    except (ValueError, KeyError, IndexError):
                        continue
                    sc = judge(trial)
                    if sc.key() > (top[1] if top else best).key():
                        top = (trial, sc, patch)
                bar.step(key)
                if top:
                    gain = _gain(best, top[1])
                    changes += [Change(k, v, get(cur.g, k), sweep, gain) for k, v in top[2].items()]
                    cur, best = top[0], top[1]
                    moved = True
                    bar.label = f"sweep {sweep}: {best}"
        if not moved:
            break
    return cur, _last(changes), best, judge


def _patches(s: Spec, key: str, moves: list, frozen: set[str]) -> list[dict[str, str]]:
    """A route's values as switch patches: each new, none touching a switch the seed settles."""
    out, seen = [], set()
    for m in moves:
        patch = m if isinstance(m, dict) else {key: m}
        sig = tuple(sorted(patch.items()))
        if sig in seen or any(k in frozen for k in patch) or all(get(s.g, k) == v for k, v in patch.items()):
            continue
        seen.add(sig)
        out.append(patch)
    return out


def _together(s: Spec, best: Score, ev, judge: Judge, frozen: set[str], changes: list[Change],
              sweep: int) -> tuple[Spec, Score]:
    """Every open ending at its best-voted value at once, if the examples read better so: endings that share a
    word (a tense and a person on one verb) are only right together, which one switch at a time can't reach."""
    patch = {}
    for k in ending_keys(s):
        top = sorted((ev.get(k) or {}).items(), key=lambda kv: -kv[1])
        if k not in frozen and top and top[0][0] != get(s.g, k):
            patch[k] = top[0][0]
    try:
        trial = with_switches(s, patch) if patch else s
    except (ValueError, KeyError, IndexError):
        return s, best
    sc = judge(trial)
    if sc.key() <= best.key():
        return s, best
    gain = f"{_gain(best, sc)} (the best-voted endings together)"
    changes += [Change(k, v, get(s.g, k), sweep, gain) for k, v in patch.items()]
    return trial, sc


def _gain(a: Score, b: Score) -> str:
    for name, x, y in (("exact", a.exact, b.exact), ("in order", a.order, b.order),
                       ("words wrong", a.words, b.words), ("letters wrong", a.letters, b.letters)):
        if x != y:
            return f"{name} {x} -> {y}"
    return "same"


def _last(changes: list[Change]) -> list[Change]:
    """One change per switch: its final value, with the first gain it brought (a later sweep may revise it)."""
    out: dict[str, Change] = {}
    for c in changes:
        first = out.get(c.key)
        out[c.key] = Change(c.key, c.value, first.before if first else c.before, c.sweep,
                            first.gain if first else c.gain)
    return [c for c in out.values() if c.value != c.before]
