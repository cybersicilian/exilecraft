#!/usr/bin/env python3
"""Sentence structure by example: say how a sentence moves, in English, and let the grammar be found from it.

A language list may carry a `[structure]` section of English sentences and mock-ups of how the language says them,
written with English words in the language's order:

  [structure]
  The old king built a great hall.  =>  king old hall-ACC great PAST build
  The king did not see the stone.   =>  king stone-ACC NEG-see-PAST

A word is an English word (any form: "built" and "build" are the same word). Endings are written as tags in
capitals: `hall-ACC` is an ending, `NEG-see` a prefix, a capital word on its own (`PAST`) a particle. The tags are
the ones the gloss uses (PAST FUT IMP NEG PL DEF INDEF, a case's name, a person: 3SG). Tags are optional: a mock
without any compares the order of the words only, and articles are compared only where the mock writes one.

The program searches the grammar switches (word order, noun-phrase order, pre- or postpositions, where the case goes,
the verb group, where a question word stands, where a complement clause goes, and whether each ending the mocks
show is a suffix, a prefix or a particle) until the compiler's own gloss of every sentence matches its mock. It is
a search over programs, not training: every candidate is compiled and checked whole. What no setting can say is
listed as an oddity, word by word, so a new rule can be written for it.

  python3 tools/conlang/structure.py LIST                 search, report the switches and the oddities
  python3 tools/conlang/structure.py LIST --apply         and write the switches into the list's header lines
  python3 tools/conlang/structure.py LIST --selftest      forget the list's word order, find it again from the
                                                          gloss of its own [examples]"""
from __future__ import annotations

import argparse
import copy
import itertools
import os
import re
import sys
from dataclasses import dataclass, field
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE / "adapters")]
from english import classify  # noqa: E402
from progress import Bar  # noqa: E402
from spec import Spec  # noqa: E402
from translator import compile_spec, translate  # noqa: E402

ARTICLE_WORDS = {"the", "a", "an"}
# a gloss tag and the affix line it comes from
TAG_AFFIX = {"PAST": "past", "FUT": "future", "IMP": "imperative", "NEG": "negative", "PL": "plural",
             "PTCP": "participle", "GER": "gerund", "CMP": "comparative", "SUP": "superlative", "ADV": "adverb",
             "ORD": "ordinal"}
FORMS = ("-{}", "{}-", "+{}", "{}+")   # suffix, prefix, particle after, particle before
# the search draws one bar per sweep; the compiler's own bars (one per candidate) stay quiet
SHOW = os.environ.get("CONLANG_PROGRESS") == "1" or (sys.stderr.isatty() and not os.environ.get("CONLANG_QUIET"))
os.environ["CONLANG_QUIET"] = "1"


@dataclass
class Mock:
    en: str
    mock: str


@dataclass
class Result:
    exact: int
    distance: int
    rows: list[tuple[Mock, list[str], list[str]]] = field(default_factory=list)  # mock, wanted units, got units

    def key(self) -> tuple[int, int]:
        return self.exact, -self.distance


# --- reading a list with a [structure] section ----------------------------------------------------------------------
def read(path: Path) -> tuple[Spec, list[Mock], str]:
    """The spec, its mock-ups and the list's text. The section is cut out before the spec reader sees it."""
    text = path.read_text(encoding="utf-8")
    if path.suffix == ".json":
        import json
        d = json.loads(text)
        return Spec.from_json(d), [Mock(m["en"], m["mock"]) for m in d.get("structure", [])], text
    keep, mocks, section = [], [], ""
    for line in text.splitlines():
        m = re.match(r"\s*\[(\w+)\]\s*$", line)
        if m:
            section = m.group(1).lower()
        if section == "structure":
            if "=>" in line:
                en, mk = line.split("=>", 1)
                mocks.append(Mock(en.strip(), mk.strip()))
            continue
        keep.append(line)
    return Spec.from_list("\n".join(keep), path.stem), mocks, text


# --- comparing ----------------------------------------------------------------------------------------------------
def units(text: str, lemma) -> list[str]:
    """A gloss or mock as a flat list: prefix tags ("NEG-"), words (lemmas), suffix tags ("-ACC"), particles."""
    out: list[str] = []
    for tok in re.findall(r"[^\s.,;:!?]+", text):
        parts = [p for p in tok.split("-") if p]
        words = [i for i, p in enumerate(parts) if not p.isupper()]
        if not words:
            out += [p for p in parts]          # a particle (or a run of them)
            continue
        w = words[0]
        out += [p + "-" for p in parts[:w]] + [lemma(parts[w].lower())] + ["-" + p for p in parts[w + 1:]]
    return out


def _wanted(mock: list[str], got: list[str]) -> list[str]:
    """The gloss cut to what the mock speaks of: tags only if the mock writes tags, articles only if it writes one."""
    tags = any(u.isupper() or u.startswith("-") or u.endswith("-") for u in mock)
    arts = any(u in ARTICLE_WORDS for u in mock)
    return [u for u in got if (tags or not (u.isupper() or u.startswith("-") or u.endswith("-")))
            and (arts or u not in ARTICLE_WORDS)]


def distance(a: list[str], b: list[str]) -> int:
    """Edit distance, a moved word counting as two."""
    prev = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        cur = [i]
        for j, y in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (x != y)))
        prev = cur
    return prev[-1]


def lemmatizer(s: Spec):
    known = s.known
    cache: dict[str, str] = {}

    def lemma(w: str) -> str:
        if w not in cache:
            cache[w] = w if w in ARTICLE_WORDS else classify(w, False, known).lemma
        return cache[w]
    return lemma


def evaluate(s: Spec, mocks: list[Mock]) -> Result:
    model, V = compile_spec(s)
    lemma = lemmatizer(s)
    res = Result(0, 0)
    for m in mocks:
        want = units(m.mock, lemma)
        got = _wanted(want, units(translate(model, V, m.en, True), lemma))
        d = distance(want, got)
        res.exact += d == 0
        res.distance += d
        res.rows.append((m, want, got))
    return res


# --- the switches ---------------------------------------------------------------------------------------------------
def moves(s: Spec, mocks: list[Mock]) -> list[tuple[str, dict]]:
    """Every one-switch change to try: (what it says, grammar patch)."""
    g = s.g
    out: list[tuple[str, dict]] = []
    for p in itertools.permutations("SOVX"):
        if "".join(p) != g["order"]:
            out.append((f"order: {''.join(p)}", {"order": "".join(p)}))
    np_ = list(g["np"])
    seen = {tuple(np_)}
    for i, j in itertools.permutations(range(len(np_)), 2):  # move one part of the noun phrase elsewhere
        t = np_[:i] + np_[i + 1:]
        t.insert(j, np_[i])
        if tuple(t) not in seen:
            seen.add(tuple(t))
            out.append((f"np: {' '.join(t)}", {"np": t}))
    out.append((f"adposition: {'post' if g['adposition'] == 'pre' else 'pre'}",
                {"adposition": "post" if g["adposition"] == "pre" else "pre"}))
    out.append((f"case_on: {'head' if g['case_on'] == 'phrase_end' else 'phrase_end'}",
                {"case_on": "head" if g["case_on"] == "phrase_end" else "phrase_end"}))
    for p in itertools.permutations(["mod", "cop", "V"]):
        if list(p) != g["verb_group"]:
            out.append((f"verb_group: {' '.join(p)}", {"verb_group": list(p)}))
    q = g["question"]
    if q.get("word"):
        other = "start" if q.get("at", "end") == "end" else "end"
        out.append((f"question: {q['word']} {other}", {"question": {**q, "at": other}}))
    if g["complement"].get("mark"):
        for at in ("S", "X", "O", "V", "end"):
            if at != g["complement"]["at"]:
                out.append((f"complement: {at}", {"complement": {**g["complement"], "at": at}}))
    shown = {u.strip("-") for m in mocks for u in re.findall(r"[A-Z][A-Z0-9]+", m.mock)}
    for tag in sorted(shown):  # an ending the mocks show: suffix, prefix or particle
        key, where = (TAG_AFFIX[tag], "affixes") if tag in TAG_AFFIX else (tag.lower(), "cases")
        cur = g[where].get(key, "")
        sound = cur.strip("-+")
        if not sound:
            continue
        for f in FORMS:
            v = f.format(sound)
            if v != cur:
                out.append((f"{key}: {v}", {where: {**g[where], key: v}}))
    return out


def patched(s: Spec, patch: dict) -> Spec:
    d = copy.deepcopy(s.to_json())
    d["grammar"].update(copy.deepcopy(patch))
    return Spec.from_json(d)


def search(s: Spec, mocks: list[Mock], sweeps: int = 12) -> tuple[Spec, Result, list[str]]:
    """Coordinate descent over the switches: each sweep tries every one-switch change and keeps the best, until
    nothing helps or every mock matches."""
    best, res, said = s, evaluate(s, mocks), []
    for _ in range(sweeps):
        if res.exact == len(mocks):
            break
        cands = moves(best, mocks)
        top = None
        with Bar(f"sweep {len(said) + 1}: {res.exact}/{len(mocks)} match", len(cands)) as bar:
            bar.on = SHOW
            for label, patch in cands:
                try:
                    trial = patched(best, patch)
                except ValueError:
                    bar.step()
                    continue
                r = evaluate(trial, mocks)
                if r.key() > (top[1].key() if top else res.key()):
                    top = (trial, r, label)
                bar.step(label)
        if not top:
            break
        best, res = top[0], top[1]
        said.append(top[2])
    return best, res, said


# --- writing the switches back into the list ------------------------------------------------------------------------
def header_lines(s: Spec, said: list[str]) -> dict[str, str]:
    """The final value of every switch the search changed, as `# key: value` lines."""
    g, out = s.g, {}
    for label in said:
        key = label.split(":", 1)[0]
        if key in ("np", "verb_group"):
            out[key] = " ".join(g[key])
        elif key == "question":
            out[key] = f"{g['question']['word']} {g['question']['at']}"
        elif key == "complement":
            out[key] = g["complement"]["at"]
        elif key in ("order", "adposition", "case_on"):
            out[key] = g[key]
        elif key in g["affixes"]:
            out[key] = g["affixes"][key]
        else:
            out[f"case.{key}"] = g["cases"][key]
    return out


def apply(path: Path, text: str, lines: dict[str, str]) -> None:
    out, done = [], set()
    rows = text.splitlines()
    last_header = max((i for i, r in enumerate(rows) if re.match(r"#\s*[\w.]+\s*:", r.strip())), default=-1)
    for i, r in enumerate(rows):
        m = re.match(r"\s*#\s*([\w.]+)\s*:", r)
        if m and m.group(1).lower() in lines:
            k = m.group(1).lower()
            out.append(f"# {k}: {lines[k]}")
            done.add(k)
        else:
            out.append(r)
        if i == last_header:
            out += [f"# {k}: {v}" for k, v in lines.items() if k not in done and not _later(rows, i, k)]
    path.write_text("\n".join(out) + "\n", encoding="utf-8")


def _later(rows: list[str], i: int, key: str) -> bool:
    return any(re.match(rf"\s*#\s*{re.escape(key)}\s*:", r, re.I) for r in rows[i + 1:])


# --- report -------------------------------------------------------------------------------------------------------
def report(res: Result) -> list[str]:
    out = []
    for m, want, got in res.rows:
        if want == got:
            out.append(f"ok   {m.en}\n     {' '.join(want)}")
            continue
        moved = [u for u in want if u in got and _rank(want, u) != _rank(got, u)]
        missing = [u for u in want if u not in got]
        extra = [u for u in got if u not in want]
        why = "; ".join(x for x in (f"placed elsewhere: {' '.join(moved)}" if moved else "",
                                    f"not made: {' '.join(missing)}" if missing else "",
                                    f"made but not in the mock: {' '.join(extra)}" if extra else "") if x)
        out.append(f"ODD  {m.en}\n     mock: {' '.join(want)}\n     gets: {' '.join(got)}\n     {why}")
    return out


def _rank(seq: list[str], u: str) -> float:
    return seq.index(u) / max(len(seq) - 1, 1)


FORGET = {"order": "SVOX", "np": ["det", "owner", "num", "adj", "N", "of"], "adposition": "pre",
          "verb_group": ["mod", "cop", "V"]}


def selftest(s: Spec) -> int:
    """Gloss the list's own examples as mocks, reset the word order to English's, and search for it again."""
    model, V = compile_spec(s)
    mocks = [Mock(e["en"], translate(model, V, e["en"], True)) for e in s.examples]
    truth = {k: s.g[k] for k in FORGET}
    start = patched(s, {k: v for k, v in FORGET.items() if not (k == "np" and "art" in s.g["np"])})
    found, res, said = search(start, mocks)
    print(f"{s.name}: {res.exact}/{len(mocks)} mock-ups matched after {len(said)} change(s): {', '.join(said) or '-'}")
    for k, v in truth.items():
        print(f"  {k:11s} true {v}  found {found.g[k]}" + ("" if found.g[k] == v else "   (differs)"))
    return res.exact


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("list", type=Path)
    ap.add_argument("--apply", action="store_true", help="write the switches found into the list")
    ap.add_argument("--selftest", action="store_true")
    a = ap.parse_args()
    s, mocks, text = read(a.list)
    if a.selftest:
        selftest(s)
        return 0
    if not mocks:
        print(f"{a.list} has no [structure] section: add lines like\n  The king built the hall. => king hall-ACC build")
        return 1
    found, res, said = search(s, mocks)
    print("\n".join(report(res)))
    print(f"\n{res.exact}/{len(mocks)} mock-ups matched.")
    lines = header_lines(found, said)
    if lines:
        print("Switches:\n" + "\n".join(f"  # {k}: {v}" for k, v in lines.items()))
        if a.apply:
            apply(a.list, text, lines)
            print(f"written into {a.list}")
    else:
        print("The list's grammar already says this; no switch changed.")
    if res.exact < len(mocks):
        print("ODD lines are what no switch can say: each needs a rule the grammar doesn't have yet.")
    return 0 if res.exact == len(mocks) else 2


if __name__ == "__main__":
    sys.exit(main())
