#!/usr/bin/env python3
"""Reads named flags out of the residual stream after the encoder, one row per token: the program's debugger.

  python3 tools/urun/wsp/probe.py "The colliers burned the rods." R_n R_v open z1 z2 bearer emitted
  python3 tools/urun/wsp/probe.py "..." @anchor @sub @key @rank_e          (@ reads a one-hot as its index)"""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from urun_wsp import Translator, build  # noqa: E402
from program import embed  # noqa: E402
from vocab import sentences  # noqa: E402


def main(text: str, names: list[str]) -> None:
    tr = Translator()
    model, V = build(tr)
    L = model.L
    toks = sentences(tr, text)[0]
    x = model.encode(embed(L, V, toks))
    words = ["<s>"] + [t.word.text for t in toks[1:]]
    print("token".ljust(12) + "".join(n.ljust(9) for n in names))
    for i, w in enumerate(words):
        row = []
        for n in names:
            if n.startswith("@"):
                v = x[i, L[n[1:]]]
                row.append(f"{int(np.argmax(v))}:{v.max():.2f}" if v.max() > 0.01 else "-")
            else:
                row.append(f"{x[i, L.i(n)]:.2f}")
        print(w[:11].ljust(12) + "".join(r.ljust(9) for r in row))


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2:])
