#!/usr/bin/env python3
"""English into Urun by a transformer whose weights were written by hand (weight-space programming; program.py).

  python3 tools/urun/wsp/urun_wsp.py "Einhar planted the great oak beside the road."   Urun
  python3 tools/urun/wsp/urun_wsp.py -g "..."                                          and the gloss
  python3 tools/urun/wsp/urun_wsp.py --explain "..."                                   what every head attended to
  python3 tools/urun/wsp/urun_wsp.py --compare cases/practice.txt                      against the rule translator
  python3 tools/urun/wsp/urun_wsp.py --save weights.npz                                the weights, with their hash
"""
from __future__ import annotations

import argparse
import hashlib
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent))
from grammar import Translator  # noqa: E402
from nn import DT, Model  # noqa: E402
from order import FIELDS, block_f, decoder  # noqa: E402
from program import block_a, block_b, block_c, block_d, block_e, embed, layout  # noqa: E402
from urun import render  # noqa: E402
from vocab import CASES, DERIVS, P, TENSES, Vocab, join, sentences  # noqa: E402

sys.path.append(str(HERE.parent.parent / "conlang"))  # last, so its nn.py and program.py never shadow these
from progress import Bar  # noqa: E402


def build(tr: Translator) -> tuple[Model, Vocab]:
    """Writes every weight, stage by stage (no training: this is the whole build)."""
    with Bar("writing Urun", 9) as bar:
        V = Vocab.build(tr.u)
        bar.step("vocabulary")
        L = layout(V)
        bar.step(f"layout, d_model {L.d}")
        blocks = []
        for name, make in (("A neighbours", lambda: block_a(L)), ("B clauses", lambda: block_b(L)),
                           ("C places", lambda: block_c(L)), ("D phrase heads", lambda: block_d(L)),
                           ("E decisions", lambda: block_e(L, V)), ("F ranking", lambda: block_f(L))):
            blocks.append(make())
            bar.step("block " + name)
        dec = decoder(L)
        bar.step("decoder")
    return Model(L, blocks, dec, {}, P), V


def run(model: Model, V: Vocab, tr: Translator, text: str, trace: dict | None = None) -> list[tuple[str, str]]:
    L, out = model.L, []
    for toks in sentences(tr, text):
        enc = model.encode(embed(L, V, toks), trace)
        q = np.zeros((P, L.d), DT)
        q[:, L.i("one")] = 1
        for t in range(P):
            q[t, L.i("outpos", t)] = 1
        o = model.decode(enc, q, trace)
        words = []
        for t in range(P):
            f = {k: o[t, L[v]] for k, v in FIELDS.items()}
            if f["end"][0] > 0.5:
                break
            pick = lambda v, names: names[int(np.argmax(v))] if v.max() > 0.5 else names[0]  # noqa: E731
            slot = int(np.argmax(f["slot"])) if f["slot"].max() > 0.5 else -1
            root = pick(f["root"], V.roots)
            lemma = pick(f["lemma"], [""] + V.english[1:]) if f["lemma"].max() > 0.5 else ""
            if slot >= 0:
                src = next(x for x in toks if x.slot == slot)
                root, gloss = src.slot_text, src.slot_text
            else:
                gloss = V.english[int(np.argmax(f["lemma"]))] if f["lemma"].max() > 0.5 else root
            if root == "?":
                words += [("ne", "Q"), ("?", "?")]
                continue
            if root in ".!;:":
                words.append((root, root))
                continue
            words.append(join(V.u, root, neg=f["neg"][0] > 0.5, pl=f["pl"][0] > 0.5, deriv=pick(f["deriv"], DERIVS),
                              tense=pick(f["tense"], TENSES), case=pick(f["case"], CASES), gloss=gloss or lemma))
        if words and words[0][0]:
            words[0] = (words[0][0][0].upper() + words[0][0][1:], words[0][1])
        out += words
    return out


def text_of(words: list[tuple[str, str]], i: int = 0) -> str:
    class T:  # render() reads .urun
        def __init__(self, s): self.urun = s
    return render([T(w[i]) for w in words])


def weights_hash(model: Model) -> str:
    h = hashlib.sha256()
    for blk in model.blocks:
        for hd in blk.heads:
            for m in (hd.WQ, hd.WK, hd.WV, hd.WO):
                h.update(np.ascontiguousarray(m).tobytes())
        for m in blk.mlps:
            for a in (m.W1, m.b1, m.W2):
                h.update(np.ascontiguousarray(a).tobytes())
    for m in (model.decoder.WQ, model.decoder.WK, model.decoder.WV, model.decoder.WO):
        h.update(np.ascontiguousarray(m).tobytes())
    return h.hexdigest()


def compare(model, V, tr, lines: list[str]) -> int:
    same = 0
    with Bar("comparing", len(lines)) as bar:
        for line in lines:
            ref = render(tr.translate(line))
            got = text_of(run(model, V, tr, line))
            ok = ref == got
            same += ok
            bar.say(("ok   " if ok else "DIFF ") + line + ("" if ok else "\n     rule: " + ref + "\n     net:  " + got))
            bar.step(f"{same} identical")
    print(f"{same}/{len(lines)} sentences identical to the rule translator")
    return same


def explain(model, V, tr, text: str):
    trace: dict = {}
    toks = sentences(tr, text)[0]
    run(model, V, tr, text, trace)
    names = ["<s>"] + [t.word.text for t in toks[1:]]
    for key, a in trace.items():
        if key == "decoder":
            continue
        picks = [f"{names[i]}->{names[int(np.argmax(a[i]))]}" for i in range(1, len(names))]
        print(f"{key:28s} " + "  ".join(picks))


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("text", nargs="*")
    ap.add_argument("-g", "--gloss", action="store_true")
    ap.add_argument("--explain", action="store_true")
    ap.add_argument("--compare", type=Path)
    ap.add_argument("--fixtures", action="store_true", help="the rule translator's golden cases (tests/fixtures.json)")
    ap.add_argument("--save", type=Path)
    a = ap.parse_args()
    tr = Translator()
    model, V = build(tr)
    if a.save:
        arrays = {}
        for bi, blk in enumerate(model.blocks):
            for hi, hd in enumerate(blk.heads):
                for n in ("WQ", "WK", "WV", "WO"):
                    arrays[f"{blk.name}.h{hi}.{hd.name}.{n}"] = getattr(hd, n)
            for mi, m in enumerate(blk.mlps):
                for n in ("W1", "b1", "W2"):
                    arrays[f"{blk.name}.mlp{mi}.{n}"] = getattr(m, n)
        for n in ("WQ", "WK", "WV", "WO"):
            arrays[f"decoder.{n}"] = getattr(model.decoder, n)
        np.savez_compressed(a.save, **arrays)
        print(f"saved {a.save} ({sum(x.size for x in arrays.values()):,} weights, d_model {model.L.d}); "
              f"sha256 {weights_hash(model)}")
    if a.compare:
        lines = [x.strip() for x in a.compare.read_text().splitlines() if x.strip()]
        compare(model, V, tr, lines)
    if a.fixtures:
        import json
        cases = json.loads((HERE.parent / "tests" / "fixtures.json").read_text())
        same = 0
        with Bar("fixtures", len(cases)) as bar:
            for c in cases:
                got = text_of(run(model, V, tr, c["en"]))
                same += got == c["urun"]
                if got != c["urun"]:
                    bar.say(f"DIFF {c['en']}\n     gold: {c['urun']}\n     net:  {got}")
                bar.step(f"{same} identical")
        print(f"{same}/{len(cases)} golden cases")
    for t in a.text:
        if a.explain:
            explain(model, V, tr, t)
        words = run(model, V, tr, t)
        print(text_of(words))
        if a.gloss:
            print(text_of(words, 1))
    return 0


if __name__ == "__main__":
    sys.exit(main())
