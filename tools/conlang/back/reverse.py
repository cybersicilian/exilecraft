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
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent), str(HERE.parent / "adapters")]
from analyse import Reader, sentences  # noqa: E402
from conlang import load  # noqa: E402
from decide import FIELDS, block_e, decoder, extend, rank  # noqa: E402
from english_out import AGR, AUX, FORMS, Out, render, spell  # noqa: E402
from net import Grammar, block_a, block_b, block_c, block_d, embed, layout  # noqa: E402
from nn import DT, Model  # noqa: E402
from progress import Bar  # noqa: E402
from spec import Spec  # noqa: E402
from translator import compile_spec, translate, weight_arrays, weights_hash  # noqa: E402

P, SLOTS = 32, 12
PUNCT = ".!?;:,"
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
                       | {("punct", p) for p in PUNCT})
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
    """Conlang text to (English words, the source word they came from) pairs, one per said word."""
    L, out = model.L, []
    for toks in sentences(V.reader, text, P, SLOTS):
        enc = model.encode(embed(L, V, toks), trace)
        q = np.zeros((P, L.d), DT)
        q[:, L.i("one")] = 1
        for t in range(P):
            q[t, L.i("outpos", t)] = 1
        o = model.decode(enc, q, trace)
        words: list[tuple[str, str]] = []
        for t in range(P):
            f = {k: o[t, L[k]] for k in FIELDS + ("o_end",)}
            if f["o_end"][0] > 0.5:
                break
            pick = lambda v, names: names[int(np.argmax(v))] if v.max() > 0.5 else names[0]  # noqa: E731
            slot = int(np.argmax(f["slot"])) if f["slot"].max() > 0.5 else -1
            src = next((x for x in toks if x.slot == slot), None) if slot >= 0 else None
            lemma = src.english if src else pick(f["o_lemma"], V.english) if f["o_lemma"].max() > 0.5 else "?"
            w = Out(lemma, pick(f["o_form"], FORMS), pick(f["o_agr"], AGR), pick(f["o_aux"], AUX),
                    f["o_not"][0] > 0.5, pick(f["o_prep"], V.preps), f["o_art"][0] > 0.5, f["o_negafter"][0] > 0.5,
                    f["o_copafter"][0] > 0.5, f["o_comma"][0] > 0.5, indef=f["o_indef"][0] > 0.5)
            if f["o_dslot"].max() > 0.5:
                d = next((x for x in toks if x.slot == int(np.argmax(f["o_dslot"]))), None)
                w.after = str(d.value) if d and d.value is not None else (d.english if d else "")
            if src and ("name" in src.kind or "num" in src.kind or "ord" in src.kind):
                w.form = "base"
            words.append((" ".join(spell(w)), src.text if src else ""))
        out += [(render([w for w, _ in words]), "")] if words else []
    return out


def english(model: Model, V: RVocab, text: str) -> str:
    return " ".join(w for w, _ in run(model, V, text))


def explain(model: Model, V: RVocab, text: str) -> list[str]:
    trace: dict = {}
    toks = sentences(V.reader, text, P, SLOTS)[0]
    run(model, V, text, trace)
    names = ["<s>"] + [t.text for t in toks[1:]]
    lines = []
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
