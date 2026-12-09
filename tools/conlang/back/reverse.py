#!/usr/bin/env python3
"""A conlang back into English, by a transformer whose every weight is written from the language's spec (weight-space
programming, no training): the reverse of conlang.py's compiler, for any spec it compiles.

  python3 tools/conlang/back/reverse.py examples/tazhri.txt "Ta mak rhun dovar."      English
  python3 tools/conlang/back/reverse.py urun "Einhar teru sel ruk marut piraka." -g    and the reading per word
  python3 tools/conlang/back/reverse.py urun --explain "..."                           what every head attended to
  python3 tools/conlang/back/reverse.py examples/tazhri.txt --check [FILE ...]        round trip on English lines
  python3 tools/conlang/back/reverse.py urun --save out.npz                           the weights, with their sha256

The check: English -> the language (the forward network) -> English (this one) -> the language again must give the
same sentence. Without FILE it uses the spec's [examples]."""
from __future__ import annotations

import argparse
import json
import sys
from dataclasses import dataclass, field, replace
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent), str(HERE.parent / "adapters")]
from analyse import EVIDS, PERSONAL, POSSESSIVE, Reader, Src, add_dropped, sentences  # noqa: E402
from clauses import gap, groups, relatives, spans, top  # noqa: E402
from conlang import load  # noqa: E402
from decide import FIELDS, block_e, decoder, extend, rank  # noqa: E402
from english_out import AGR, AUX, EVID_WORD, FORMS, Out, front_wh, possessives, render, spell  # noqa: E402
from net import Grammar, block_a, block_b, block_c, block_d, embed, layout  # noqa: E402
from nn import DT, Model  # noqa: E402
from progress import Bar  # noqa: E402
from spec import Spec  # noqa: E402
from translator import compile_spec, translate, weight_arrays, weights_hash  # noqa: E402

P, SLOTS = 32, 12
PUNCT = ".!?;:,"
RELATIVE = ("who", "that")
# when several prepositions stand for one case, English says the plainest
PREFERRED = ["in", "to", "from", "with", "of", "at", "on", "by", "for", "into", "toward", "out"]


@dataclass
class RVocab:
    spec: Spec
    reader: Reader
    pairs: list[tuple[str, str]]              # (reading, English lemma): a token's dictionary entry, multi-hot
    english: list[str]                        # output lemmas
    preps: list[str]                          # prepositions a case stands for ("" first)
    case_prep: dict[str, str]
    cases: list[str] = field(default_factory=list)
    pair_ix: dict[tuple[str, str], int] = field(default_factory=dict)
    eng_ix: dict[str, int] = field(default_factory=dict)

    @classmethod
    def build(cls, s: Spec) -> "RVocab":
        r = Reader.build(s)
        pairs = sorted({(rd, lemma) for d in r.roots.values() for rd, lemma in d.items() if not rd.startswith("cop_")}
                       | {("punct", p) for p in PUNCT}
                       | {("poss" if p in POSSESSIVE else "pron", p) for p in PERSONAL}  # a coined one reads too
                       | {("pron", p) for p in RELATIVE})  # the relative pronoun put back (#2957)
        english = sorted({lemma for _, lemma in pairs} | {"be"})
        case_prep: dict[str, str] = {}
        rank = {p: i for i, p in enumerate(PREFERRED)}
        for prep, v in sorted(s.lex("prepositions").items(), key=lambda e: rank.get(e[0], len(rank))):
            if v.startswith("@"):
                case_prep.setdefault(v[1:], prep)
        poss = s.role("possessor")
        if poss != "none":
            case_prep[poss] = "of"
        preps = [""] + sorted(set(case_prep.values()))
        v = cls(s, r, pairs, english, preps, case_prep, s.cases())
        v.pair_ix = {p: i for i, p in enumerate(pairs)}
        v.eng_ix = {w: i for i, w in enumerate(english)}
        return v


def compile_reverse(s: Spec) -> tuple[Model, RVocab]:
    """Writes every weight from the spec, stage by stage (no training: this is the whole build)."""
    with Bar(f"writing {s.name} -> English", 9) as bar:
        V = RVocab.build(s)
        G = Grammar(s)
        bar.step("readings")
        L = layout(V, P, SLOTS, 0, 0)
        extend(L, V)
        bar.step(f"layout, d_model {L.d}")
        blocks = []
        for name, make in (("A readings", lambda: block_a(L, G)), ("B clauses", lambda: block_b(L, G)),
                           ("C phrases", lambda: block_c(L, G)), ("D roles", lambda: block_d(L, G)),
                           ("E decisions", lambda: block_e(L, V, G)), ("F ranking", lambda: rank(L))):
            blocks.append(make())
            bar.step("block " + name)
        dec = decoder(L)
        bar.step("decoder")
    return Model(L, blocks, dec, {}, P), V


def run(model: Model, V: RVocab, text: str, trace: dict | None = None) -> list[tuple[str, str]]:
    """Conlang text to English, one (sentence, "") pair per sentence."""
    out = []
    for toks in sentences(V.reader, text, P, SLOTS):
        words = _sentence(model, V, toks, trace)
        out += [(render(front_wh([w for w, _ in words])), "")] if words else []
    return out


def _sentence(model: Model, V: RVocab, row: list[Src], trace: dict | None) -> list[tuple[str, Src | None]]:
    """A row's English with its relative clauses (#2957) said after their host nouns: the network reads the row
    without them, and each clause on its own with its unsaid pronoun put back where its role goes ("who" for a
    subject, "that" for an object), which English then says first."""
    found = relatives(V.spec, row)
    outer = [x for x in found if not any(o != x and o[0] <= x[0] and x[1] <= o[1] for o in found)]
    if not outer:
        return _clause(model, V, row, spans(V.spec, row), trace)
    held = {i for a, b, _ in outer for i in range(a, b + 1)}
    words = _sentence(model, V, [t for i, t in enumerate(row) if i not in held], trace)
    for a, b, h in outer:
        sub, pron = _relative_row(V, row, a, b, h)
        rel = [w for w in _sentence(model, V, sub, None) if w[1] is not sub[-1]]
        k = next((i for i, w in enumerate(rel) if w[1] is pron), None)
        rel.insert(0, rel.pop(k) if k is not None else (pron.text, pron))
        host = row[h] if h >= 0 else None
        ins = next((i + 1 for i in range(len(words) - 1, -1, -1) if host is not None and words[i][1] is host),
                   max(len(words) - 1, 0))
        words[ins:ins] = rel
    return words


def _relative_row(V: RVocab, row: list[Src], a: int, b: int, h: int) -> tuple[list[Src], Src]:
    """A relative clause as a clause of its own: its pronoun back in the role it plays, where the order puts it."""
    s, o = V.spec, V.spec.g["order"]
    vg = groups(row, a, b, s.g["verb_group"])
    if gap(s, row, a, b) == "S":
        many = h >= 0 and (row[h].pl or row[h].dual or "plpron" in row[h].kind)  # "the kings who sleep"
        pron = Src("who", lemmas={"pron": "who"}, kind={"wh"} | ({"plpron"} if many else set()))
        at = a if o.index("S") < o.index("V") or not vg else vg[0][1] + 1
    else:
        obj = s.role("object")
        pron = Src("that", lemmas={"pron": "that"}, case=obj if obj != "none" else "none")
        at = (vg[0][1] + 1 if vg else b + 1) if o.index("O") > o.index("V") else (vg[0][0] if vg else a)
    edge = lambda t: replace(t, rfirst=False, rlast=False) if t.rfirst or t.rlast else t  # noqa: E731  read once
    toks = [edge(t) for t in row[a:at]] + [pron] + [edge(t) for t in row[at:b + 1]]
    return [Src("", kind={"bos"})] + toks + [Src(".", root=".", kind={"close", "synth"})], pron


def _clause(model: Model, V: RVocab, row: list[Src], found: list[tuple[int, int]], trace: dict | None):
    """A clause's English with its complement clauses in place: the network reads the clause without them, and
    each is said after the last of its main clause's words ahead of the next comma, conjunction or full stop, with
    "that" in front (and a comma after it when a conjunction follows)."""
    outer = top(found)
    held = {i for a, b in outer for i in range(a, b + 1)}
    words = _decode(model, V, add_dropped(V.reader, [t for i, t in enumerate(row) if i not in held]), trace)
    at = {id(t): i for i, t in enumerate(row)}
    for a, b in sorted(outer, reverse=True):
        inner = [(x - a + 1, y - a + 1) for x, y in found if a <= x and y <= b and (x, y) != (a, b)]
        sub = [Src("", kind={"bos"})] + row[a:b + 1] + [Src(".", root=".", kind={"close", "synth"})]
        comp = [w for w in _clause(model, V, sub, inner, None) if w[1] is not sub[-1]]
        stop = next((j for j in range(b + 1, len(row)) if row[j].kind & {"comma", "close"} or
                     "conj" in row[j].lemmas), len(row))
        ins = 1 + max((k for k, (_, src) in enumerate(words) if src is not None and at.get(id(src), -1) < stop),
                      default=-1)
        tail = [(",", None)] if stop < len(row) and "conj" in row[stop].lemmas and "comma" not in row[stop].kind \
            else []
        words[ins:ins] = [("that", None)] + comp + tail
    return words


def _decode(model: Model, V: RVocab, toks: list[Src], trace: dict | None) -> list[tuple[str, Src | None]]:
    """One clause row through the network: (English words, the source token they say) per said word."""
    L = model.L
    enc = model.encode(embed(L, V, toks), trace)
    q = np.zeros((P, L.d), DT)
    q[:, L.i("one")] = 1
    for t in range(P):
        q[t, L.i("outpos", t)] = 1
    o = model.decode(enc, q, trace)
    outs: list[tuple[Out, Src | None]] = []
    for t in range(P):
        f = {k: o[t, L[k]] for k in FIELDS + ("o_end", "o_src")}
        if f["o_end"][0] > 0.5:
            break
        pick = lambda v, names: names[int(np.argmax(v))] if v.max() > 0.5 else names[0]  # noqa: E731
        slot = int(np.argmax(f["slot"])) if f["slot"].max() > 0.5 else -1
        src = next((x for x in toks if x.slot == slot), None) if slot >= 0 else None
        lemma = src.english if src else pick(f["o_lemma"], V.english) if f["o_lemma"].max() > 0.5 else "?"
        w = Out(lemma, pick(f["o_form"], FORMS), pick(f["o_agr"], AGR), pick(f["o_aux"], AUX),
                f["o_not"][0] > 0.5, pick(f["o_prep"], V.preps), f["o_art"][0] > 0.5, f["o_negafter"][0] > 0.5,
                f["o_copafter"][0] > 0.5, f["o_comma"][0] > 0.5, indef=f["o_indef"][0] > 0.5,
                evid=EVID_WORD.get(pick(f["o_evid"], EVIDS), ""),
                two="before" if f["o_two"][0] > 0.5 else "after" if f["o_twoafter"][0] > 0.5 else "")
        if f["o_dslot"].max() > 0.5:
            d = next((x for x in toks if x.slot == int(np.argmax(f["o_dslot"]))), None)
            w.after = str(d.value) if d and d.value is not None else (d.english if d else "")
        if src and ("name" in src.kind or "num" in src.kind or "ord" in src.kind):
            w.form = "base"
        said = toks[int(np.argmax(f["o_src"]))] if f["o_src"].max() > 0.5 else None
        outs.append((w, said))
    nounish = lambda x: bool(x) and "pron" not in x.lemmas and ("noun" in x.lemmas or "name" in x.kind)  # noqa: E731
    marks = [(w, nounish(x), nounish(x) and x.case != "none") for w, x in outs]
    by_word = {id(w): x for w, x in outs}
    return [(" ".join(spell(w)), by_word[id(w)]) for w in possessives(marks)]


def english(model: Model, V: RVocab, text: str) -> str:
    return " ".join(w for w, _ in run(model, V, text))


def _rows(V: RVocab, row: list[Src], found: list[tuple[int, int]]) -> list[list[Src]]:
    """Every clause row the network reads for a sentence row, main clause first (as _clause splits it)."""
    outer = top(found)
    held = {i for a, b in outer for i in range(a, b + 1)}
    out = [add_dropped(V.reader, [t for i, t in enumerate(row) if i not in held])]
    for a, b in outer:
        inner = [(x - a + 1, y - a + 1) for x, y in found if a <= x and y <= b and (x, y) != (a, b)]
        out += _rows(V, [Src("", kind={"bos"})] + row[a:b + 1] + [Src(".", root=".", kind={"close", "synth"})],
                     inner)
    return out


def explain(model: Model, V: RVocab, text: str) -> list[str]:
    """Where each attention head looks, per token, for every clause the network reads."""
    lines = []
    for row in sentences(V.reader, text, P, SLOTS):
        clauses = _rows(V, row, spans(V.spec, row))
        for n, toks in enumerate(clauses):
            trace: dict = {}
            words = _decode(model, V, toks, trace)
            names = ["<s>"] + [t.text for t in toks[1:]]
            if len(clauses) > 1:
                lines.append(f"-- clause {n + 1}{' (main)' if n == 0 else ''}: {' '.join(names[1:])}"
                             f"  =>  {' '.join(w for w, _ in words)}")
            for key, a in trace.items():
                if key != "decoder":
                    lines.append(f"{key:22s} " + "  ".join(f"{names[i]}->{names[int(np.argmax(a[i]))]}"
                                                          for i in range(1, len(names))))
    return lines


def check(s: Spec, lines: list[str], show: bool = True) -> int:
    """Round trip: English -> language (forward) -> English (reverse) -> language must repeat the language."""
    fwd, FV = compile_spec(s)
    rev, RV = compile_reverse(s)
    same = 0
    with Bar("round trips", len(lines)) as bar:
        for line in lines:
            x = translate(fwd, FV, line)
            back = english(rev, RV, x)
            again = translate(fwd, FV, back)
            ok = again == x
            same += ok
            if show:
                bar.say(("ok   " if ok else "DIFF ") + line + f"\n     {s.name}: {x}\n     back: {back}" +
                        ("" if ok else f"\n     again: {again}"))
            bar.step(f"{same} exact")
    print(f"{same}/{len(lines)} round trips")
    return same


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("spec")
    ap.add_argument("text", nargs="*")
    ap.add_argument("--explain", action="store_true")
    ap.add_argument("--check", nargs="*")
    ap.add_argument("--save", type=Path)
    a = ap.parse_args()
    s = load(a.spec)
    if a.check is not None:
        lines = [e["en"] for e in s.examples]
        if a.check:
            lines = []
            for f in a.check:
                text = Path(f).read_text()
                lines += [c["en"] for c in json.loads(text)] if f.endswith(".json") else \
                    [x.strip() for x in text.splitlines() if x.strip()]
        check(s, lines)
        return 0
    model, V = compile_reverse(s)
    if a.save:
        arrays = weight_arrays(model)
        np.savez_compressed(a.save, **arrays)
        print(f"saved {a.save} ({sum(x.size for x in arrays.values()):,} weights, d_model {model.L.d}); "
              f"sha256 {weights_hash(model)}")
    for t in a.text:
        if a.explain:
            print("\n".join(explain(model, V, t)))
        print(english(model, V, t))
    return 0


if __name__ == "__main__":
    sys.exit(main())
