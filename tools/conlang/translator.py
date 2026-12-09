"""Compile a language spec into a transformer (every weight written by the program, none trained), run it, and
spell its output. `compile_spec` is the whole compiler: spec in, Model out."""
from __future__ import annotations

import hashlib

import numpy as np

import words as W
from progress import Bar
from keys import FIELDS, block_f, decoder
from nn import DT, Model
from program import block_a, block_b, block_c, block_d, block_e, embed, layout
from relative import block_r
from spec import PERSONS, Spec
from tokens import ASPECTS, DEFS, DERIVS, EVIDS, P, TENSES, Vocab, sentences


def compile_spec(s: Spec) -> tuple[Model, Vocab]:
    """Writes every weight; a progress bar shows each stage (there is no training: this is the whole build)."""
    with Bar(f"writing {s.name}", 10) as bar:
        V = Vocab.build(s)
        bar.step("vocabulary")
        L = layout(V)
        bar.step(f"layout, d_model {L.d}")
        blocks = []
        for name, make in (("A neighbours", lambda: block_a(L)), ("B clauses", lambda: block_b(L, V)),
                           ("C places", lambda: block_c(L)), ("D phrase heads", lambda: block_d(L, V)),
                           ("E decisions", lambda: block_e(L, V)), ("R relative hosts", lambda: block_r(L)),
                           ("F ranking", lambda: block_f(L, s))):
            blocks.append(make())
            bar.step("block " + name)
        dec = decoder(L)
        bar.step("decoder")
    return Model(L, blocks, dec, {}, P), V


def run(model: Model, V: Vocab, text: str, trace: dict | None = None) -> list[tuple[str, str]]:
    """English to (word, gloss) pairs."""
    L, s, out = model.L, V.spec, []
    q = s.g["question"]
    for toks in sentences(V, text):
        enc = model.encode(embed(L, V, toks), trace)
        qs = np.zeros((P, L.d), DT)
        qs[:, L.i("one")] = 1
        for t in range(P):
            qs[t, L.i("outpos", t)] = 1
        o = model.decode(enc, qs, trace)
        ws: list[tuple[str, str]] = []
        for t in range(P):
            f = {k: o[t, L[v]] for k, v in FIELDS.items()}
            if f["end"][0] > 0.5:
                break
            pick = lambda v, names: names[int(np.argmax(v))] if v.max() > 0.5 else names[0]  # noqa: E731
            slot = int(np.argmax(f["slot"])) if f["slot"].max() > 0.5 else -1
            root = pick(f["root"], V.roots)
            if slot >= 0:
                src = next(x for x in toks if x.slot == slot)
                root = src.slot_text
                coined = src.word is not None and not ({"name", "num"} & src.lex) and "ord" not in src.morph
                gloss = f"<{src.lemma}>" if coined else root
            else:
                gloss = V.english[int(np.argmax(f["lemma"]))] if f["lemma"].max() > 0.5 else root
            if root in ".!?;:":
                if root == "?" and q.get("word"):
                    if q.get("at") == "start":
                        ws.insert(0, (q["word"], "Q"))
                    else:
                        ws.append((q["word"], "Q"))
                ws.append((root, root))
                continue
            ws += W.inflect(s, root, neg=f["neg"][0] > 0.5, pl=f["pl"][0] > 0.5, deriv=pick(f["deriv"], DERIVS),
                            tense=pick(f["tense"], TENSES), case=pick(f["case"], V.cases), gloss=gloss,
                            definite=pick(f["def"], DEFS), gender=pick(f["gen"], s.gender_classes()),
                            agree=f["agr"][0] > 0.5, person=pick(f["pn"], PERSONS), cfirst=f["cfirst"][0] > 0.5,
                            clast=f["clast"][0] > 0.5, aspect=pick(f["asp"], ASPECTS),
                            evidence=pick(f["evid"], EVIDS), dual=f["du"][0] > 0.5,
                            rfirst=f["rfirst"][0] > 0.5, rlast=f["rlast"][0] > 0.5)
        if ws and ws[0][0]:
            ws[0] = (ws[0][0][0].upper() + ws[0][0][1:], ws[0][1])
        out += ws
    return out


def translate(model: Model, V: Vocab, text: str, gloss: bool = False) -> str:
    return W.render([w[1 if gloss else 0] for w in run(model, V, text)])


def weights_hash(model: Model) -> str:
    h = hashlib.sha256()
    for arr in weight_arrays(model).values():
        h.update(np.ascontiguousarray(arr).tobytes())
    return h.hexdigest()


def weight_arrays(model: Model) -> dict[str, np.ndarray]:
    arrays: dict[str, np.ndarray] = {}
    for blk in model.blocks:
        for hi, hd in enumerate(blk.heads):
            for n in ("WQ", "WK", "WV", "WO"):
                arrays[f"{blk.name}.h{hi}.{hd.name}.{n}"] = getattr(hd, n)
        for mi, m in enumerate(blk.mlps):
            for n in ("W1", "b1", "W2"):
                arrays[f"{blk.name}.mlp{mi}.{n}"] = getattr(m, n)
    for n in ("WQ", "WK", "WV", "WO"):
        arrays[f"decoder.{n}"] = getattr(model.decoder, n)
    return arrays


def explain(model: Model, V: Vocab, text: str) -> list[str]:
    """What every attention head picked, per token: the program's trace."""
    trace: dict = {}
    toks = sentences(V, text)[0]
    run(model, V, text, trace)
    names = ["<s>"] + [t.word.text for t in toks[1:]]
    lines = []
    for key, a in trace.items():
        if key != "decoder":
            picks = [f"{names[i]}->{names[int(np.argmax(a[i]))]}" for i in range(1, len(names))]
            lines.append(f"{key:28s} " + "  ".join(picks))
    return lines
