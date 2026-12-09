"""A plain transformer in numpy: residual stream, softmax attention heads, ReLU MLPs, a cross-attending decoder.
Nothing here knows about any language; program.py writes every weight by hand (weight-space programming, no training).

Builders let the program write weights by name: a Layout names slices of the residual stream, a HeadBuilder adds
bilinear score blocks (q . T . k) and value routes, a Logic builder compiles boolean AND-terms into ReLU units."""
from __future__ import annotations

from dataclasses import dataclass, field

import numpy as np

DT = np.float32


class Layout:
    """Named slices of the residual stream, allocated in order."""

    def __init__(self):
        self.slots: dict[str, tuple[int, int]] = {}
        self.d = 0

    def add(self, name: str, n: int = 1) -> slice:
        assert name not in self.slots, name
        self.slots[name] = (self.d, n)
        self.d += n
        return self[name]

    def __getitem__(self, name: str) -> slice:
        a, n = self.slots[name]
        return slice(a, a + n)

    def i(self, name: str, k: int = 0) -> int:
        a, n = self.slots[name]
        assert 0 <= k < n, (name, k, n)
        return a + k

    def n(self, name: str) -> int:
        return self.slots[name][1]


@dataclass
class Head:
    name: str
    WQ: np.ndarray
    WK: np.ndarray
    WV: np.ndarray
    WO: np.ndarray

    def __call__(self, xq: np.ndarray, xk: np.ndarray) -> tuple[np.ndarray, np.ndarray]:
        s = (xq @ self.WQ) @ (xk @ self.WK).T
        s = s - s.max(axis=1, keepdims=True)
        a = np.exp(s)
        a /= a.sum(axis=1, keepdims=True)
        return a @ (xk @ self.WV) @ self.WO, a


@dataclass
class MLP:
    W1: np.ndarray
    b1: np.ndarray
    W2: np.ndarray

    def __call__(self, x: np.ndarray) -> np.ndarray:
        return np.maximum(x @ self.W1 + self.b1, 0) @ self.W2


@dataclass
class Block:
    """Attention heads read the stream as it enters the block; then each MLP sublayer adds in turn."""
    name: str
    heads: list[Head] = field(default_factory=list)
    mlps: list[MLP] = field(default_factory=list)


class HeadBuilder:
    def __init__(self, L: Layout, name: str):
        self.L, self.name = L, name
        self.q: list[np.ndarray] = []
        self.k: list[np.ndarray] = []
        self.v: list[tuple[slice, slice, np.ndarray]] = []

    def bilinear(self, qs: str | slice, ks: str | slice, table: np.ndarray) -> "HeadBuilder":
        """Adds q[qs] . table . k[ks] to every score."""
        qs, ks = self._s(qs), self._s(ks)
        n, m = table.shape
        wq, wk = np.zeros((self.L.d, m), DT), np.zeros((self.L.d, m), DT)
        wq[qs] = table
        wk[ks] = np.eye(m)
        self.q.append(wq), self.k.append(wk)
        return self

    def const(self, ks: str | slice, weight: float, qs: str = "one") -> "HeadBuilder":
        """Adds weight * k[ks] (for every query, through the constant channel)."""
        return self.bilinear(qs, ks, np.full((1, self._len(ks)), weight))

    def slope(self, weight: float) -> "HeadBuilder":
        """Recency: weight * position of the key (positive picks the latest, negative the earliest)."""
        return self.const("pos_sc", weight)

    def route(self, src: str | slice, dst: str | slice, M: np.ndarray | None = None) -> "HeadBuilder":
        src, dst = self._s(src), self._s(dst)
        self.v.append((src, dst, np.eye(src.stop - src.start) if M is None else M))
        return self

    def build(self) -> Head:
        d = self.L.d
        dv = sum(M.shape[1] for _, _, M in self.v)
        WV, WO, c = np.zeros((d, dv), DT), np.zeros((dv, d), DT), 0
        for src, dst, M in self.v:
            WV[src, c:c + M.shape[1]] = M
            WO[c:c + M.shape[1], dst] = np.eye(M.shape[1])
            c += M.shape[1]
        return Head(self.name, np.hstack(self.q), np.hstack(self.k), WV, WO)

    def _s(self, s):
        return self.L[s] if isinstance(s, str) else s

    def _len(self, s):
        s = self._s(s)
        return s.stop - s.start


# A literal is (feature, k) for a bit of the stream, or ("!", feature, k) for its negation.
Lit = tuple


class Logic:
    """One MLP sublayer of boolean units: each unit is AND(literals) = ReLU(sum pos - sum neg - (n_pos - 1)) with
    the constant channel as a positive literal, so a unit with only negations works too. An output is a weighted sum
    of units (exclusive terms make an OR). Inputs must be 0/1; ramp() turns soft attention averages into 0/1."""

    def __init__(self, L: Layout):
        self.L = L
        self.cols: list[tuple[np.ndarray, float, list[tuple[int, float]]]] = []

    def term(self, lits: list[Lit], out: list[tuple[str, int, float]] | tuple[str, int, float]) -> None:
        w = np.zeros(self.L.d, DT)
        pos = 1  # the constant channel
        w[self.L.i("one")] += 1
        for lit in lits:
            if lit[0] == "!":
                w[self.L.i(lit[1], lit[2] if len(lit) > 2 else 0)] -= 1
            else:
                w[self.L.i(lit[0], lit[1] if len(lit) > 1 else 0)] += 1
                pos += 1
        outs = [out] if isinstance(out, tuple) else out
        self.cols.append((w, -(pos - 1), [(self.L.i(o[0], o[1]), o[2]) for o in outs]))

    def ramp(self, src: tuple[str, int], dst: tuple[str, int], gain: float) -> None:
        """dst += clip(gain * src, 0, 1): 1 for any average at or above 1/gain."""
        for b, sign in ((0.0, 1.0), (-1.0, -1.0)):
            w = np.zeros(self.L.d, DT)
            w[self.L.i(*src)] = gain
            self.cols.append((w, b, [(self.L.i(*dst), sign)]))

    def raw(self, w: np.ndarray, b: float, outs: list[tuple[int, float]]) -> None:
        self.cols.append((w, b, outs))

    def build(self) -> MLP:
        d, h = self.L.d, len(self.cols)
        W1, b1, W2 = np.zeros((d, h), DT), np.zeros(h, DT), np.zeros((h, d), DT)
        for j, (w, b, outs) in enumerate(self.cols):
            W1[:, j], b1[j] = w, b
            for i, v in outs:
                W2[j, i] += v
        return MLP(W1, b1, W2)


@dataclass
class Model:
    L: Layout
    blocks: list[Block]
    decoder: Head          # output position t (query, one-hot t) attends over the encoder's final stream
    out_fields: dict[str, list[str]]  # field -> the names of its one-hot slots, read by argmax
    P: int

    def encode(self, x: np.ndarray, trace: dict | None = None) -> np.ndarray:
        for blk in self.blocks:
            add = np.zeros_like(x)
            for h in blk.heads:
                o, a = h(x, x)
                add += o
                if trace is not None:
                    trace[f"{blk.name}/{h.name}"] = a
            x = x + add
            for m in blk.mlps:
                x = x + m(x)
        return x

    def decode(self, enc: np.ndarray, queries: np.ndarray, trace: dict | None = None) -> np.ndarray:
        o, a = self.decoder(queries, enc)
        if trace is not None:
            trace["decoder"] = a
        return o
