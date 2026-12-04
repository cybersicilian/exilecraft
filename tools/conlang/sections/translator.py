"""translator/: both hand-written networks' weights. forward.npz (English -> the language), back.npz (the language
-> English), layout.json (each one's weight hash, size and d_model). Derived: rebuilt from the spec with no
training, so `verify` writes them again and compares hashes. Loading runs the stored weights in a network laid out
from the spec, so a bundle keeps working when the compiler's rules move on, as long as the layout is the same."""
from __future__ import annotations

from dataclasses import dataclass, field

import numpy as np

from sections._io import dump, npz, undump, unnpz

KIND, VERSION = "translator", 1
REQUIRES = ("lexicon", "grammar")
DERIVED = True
WHICH = ("forward", "back")


@dataclass
class Weights:
    layout: dict
    arrays: dict[str, dict[str, np.ndarray]] = field(default_factory=dict)  # "forward"/"back" -> weight arrays


_cache: dict[int, tuple[object, tuple]] = {}


def compiled(spec) -> tuple:
    """(forward model, its vocab, back model, its vocab), compiled from the spec (cached for this spec object)."""
    hit = _cache.get(id(spec))
    if hit and hit[0] is spec:
        return hit[1]
    from reverse import compile_reverse
    from translator import compile_spec
    nets = (*compile_spec(spec), *compile_reverse(spec))
    _cache.clear()
    _cache[id(spec)] = (spec, nets)
    return nets


def _fit(model, arrays: dict[str, np.ndarray]) -> None:
    """Put stored weights into a network laid out from the spec (the inverse of translator.weight_arrays)."""
    from translator import weight_arrays
    want = weight_arrays(model)
    if want.keys() != arrays.keys() or any(want[k].shape != arrays[k].shape for k in want):
        raise ValueError("this bundle's weights don't fit the network this compiler lays out from its spec "
                         "(it was written by another version: see manifest.json's compiler commit)")
    for blk in model.blocks:
        for hi, hd in enumerate(blk.heads):
            for n in ("WQ", "WK", "WV", "WO"):
                setattr(hd, n, arrays[f"{blk.name}.h{hi}.{hd.name}.{n}"])
        for mi, m in enumerate(blk.mlps):
            for n in ("W1", "b1", "W2"):
                setattr(m, n, arrays[f"{blk.name}.mlp{mi}.{n}"])
    for n in ("WQ", "WK", "WV", "WO"):
        setattr(model.decoder, n, arrays[f"decoder.{n}"])


def network(spec, which: str) -> tuple:
    """(model, vocab) for "forward" or "back": the stored weights when the language came from a bundle that has
    them, else compiled from the spec."""
    from reverse import compile_reverse
    from translator import compile_spec
    w = spec.extra.get(KIND)
    if isinstance(w, Weights) and which in w.arrays:
        model, V = (compile_spec if which == "forward" else compile_reverse)(spec)
        _fit(model, w.arrays[which])
        return model, V
    f, FV, r, RV = compiled(spec)
    return (f, FV) if which == "forward" else (r, RV)


def pack(lang) -> dict[str, bytes]:
    from translator import weight_arrays, weights_hash
    fwd, _, rev, _ = compiled(lang.spec)
    out: dict[str, bytes] = {}
    layout: dict = {}
    for which, model, frm, to in (("forward", fwd, "English", lang.spec.name), ("back", rev, lang.spec.name, "English")):
        arrays = weight_arrays(model)
        out[f"{which}.npz"] = npz(arrays)
        layout[which] = {"from": frm, "to": to, "file": f"{which}.npz", "weights_sha256": weights_hash(model),
                         "weights": int(sum(a.size for a in arrays.values())), "d_model": model.L.d}
    out["layout.json"] = dump(layout)
    return out


def load(files: dict[str, bytes]) -> Weights:
    layout = undump(files["layout.json"]) if "layout.json" in files else {}
    return Weights(layout, {w: unnpz(files[f"{w}.npz"]) for w in WHICH if f"{w}.npz" in files})


def check(obj: Weights) -> list[str]:
    return [f"no {w} weights" for w in WHICH if w not in obj.arrays]


def describe(obj: Weights) -> str:
    return "; ".join(f"{w}: {v['from']} to {v['to']}, {v['weights']:,} weights, d_model {v['d_model']}"
                     for w, v in obj.layout.items())


def same_english(a: str, b: str) -> bool:
    """Two English lines the same, case and punctuation aside."""
    import re
    norm = lambda x: " ".join(re.sub(r"[^\w\s']", " ", x.lower()).split())  # noqa: E731
    return norm(a) == norm(b)


def score(lang, obj: Weights, lines: list[str]) -> dict:
    """The spec's examples: forward exact, the language read back to the same English (back_english), and the
    round trip English -> language -> English -> language; the same
    round trip on any further English lines; and the [structure] mock-ups as structure.py scores them."""
    from reverse import english
    from translator import translate
    s = lang.spec
    fwd, FV = network(s, "forward")
    rev, RV = network(s, "back")

    def trip(en: str) -> tuple[str, bool]:
        x = translate(fwd, FV, en)
        return x, translate(fwd, FV, english(rev, RV, x)) == x
    exact = trips = back = 0
    for ex in s.examples:
        x, ok = trip(ex["en"])
        exact += x == ex.get("out", x)
        trips += ok
        back += same_english(english(rev, RV, x), ex["en"])
    out = {"examples": len(s.examples), "forward_exact": exact, "back_english": back, "round_trips": trips}
    if lines:
        out |= {"lines": len(lines), "line_round_trips": sum(trip(en)[1] for en in lines)}
    if s.structure:
        import structure
        res = structure.evaluate(s, [structure.Mock(m["en"], m["mock"]) for m in s.structure])
        out |= {"structure": len(s.structure), "structure_exact": res.exact}
    return out
