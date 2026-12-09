"""Fits a generated sprite sheet to the pixel grid (docs/sprite-style.md): key the magenta, cut the cells, snap every
draft pixel to a material ramp, then let each 16x16 cell vote. General: no pack names here.

A draft pixel belongs to the named ramp nearest in colour; each ramp's pixels are stretched over its shades. A cell is
solid when ink covers half of it. Its material is the one holding most of its lit ink, with a rarer material (an accent)
winning from a third; its shade is the median. Then the rim, in the darkest shade of the material it bounds.
"""
from __future__ import annotations

from pathlib import Path

import numpy as np
from PIL import Image

SIZE = 16
DARK = 62  # a draft pixel darker than this is its outline or an opening
LIT = 0.34  # share of a cell's ink that must be lit for it not to be dark
MOST = 16  # colours in a sprite
ACCENT = 0.34  # share of a cell's lit ink at which a rarer material takes it

Ramp = np.ndarray  # shades x 3, dark to light


def keyed(path: Path) -> np.ndarray:
    """A draft as RGBA floats, the magenta keyed out: the pure field, and the blended pixels within two of it (a purple
    object is neither)."""
    a = np.array(Image.open(path).convert("RGB")).astype(float)
    magenta = np.minimum(a[..., 0], a[..., 2]) - a[..., 1]
    field = magenta > 170
    for _ in range(2):
        p = np.pad(field, 1)
        near = p[:-2, 1:-1] | p[2:, 1:-1] | p[1:-1, :-2] | p[1:-1, 2:]
        field |= near & (magenta > 60)
    return np.dstack([a, np.where(field, 0.0, 255.0)])


def spans(filled: np.ndarray, n: int) -> list[tuple[int, int]]:
    """The n runs along an axis that hold ink: cut at the emptiest line near each even division."""
    size = len(filled)
    cuts = [0]
    for i in range(1, n):
        mid, reach = size * i // n, size // (n * 4)
        near = filled[mid - reach:mid + reach]
        empty = np.flatnonzero(near == near.min())
        cuts.append(mid - reach + int(empty[len(empty) // 2]))
    return list(zip(cuts, cuts[1:] + [size]))


def cells(a: np.ndarray, columns: int, rows: int):
    """Each object of a draft, trimmed to its ink, in reading order; None for an empty cell."""
    ink = a[..., 3] > 0
    for y0, y1 in spans(ink.sum(1), rows):
        for x0, x1 in spans(ink[y0:y1].sum(0), columns):
            part = a[y0:y1, x0:x1]
            ys, xs = np.flatnonzero((part[..., 3] > 0).sum(1) > 2), np.flatnonzero((part[..., 3] > 0).sum(0) > 2)
            yield part[ys[0]:ys[-1] + 1, xs[0]:xs[-1] + 1] if len(ys) and len(xs) else None


def ramp(shades: list[str]) -> Ramp:
    return np.array([[int(s[i:i + 2], 16) for i in (0, 2, 4)] for s in shades], float)


def lab(rgb: np.ndarray) -> np.ndarray:
    c = np.asarray(rgb, float) / 255
    c = np.where(c > 0.04045, ((c + 0.055) / 1.055) ** 2.4, c / 12.92)
    xyz = c @ np.array([[0.4124, 0.2126, 0.0193], [0.3576, 0.7152, 0.1192], [0.1805, 0.0722, 0.9505]]) / (0.9505, 1, 1.089)
    f = np.where(xyz > 0.008856, np.cbrt(xyz), 7.787 * xyz + 16 / 116)
    return np.stack([116 * f[..., 1] - 16, 500 * (f[..., 0] - f[..., 1]), 200 * (f[..., 1] - f[..., 2])], -1)


def snap(part: np.ndarray, ramps: list[Ramp], bias: np.ndarray | None = None) -> tuple[np.ndarray, np.ndarray]:
    """Each draft pixel's ramp (-1 for outline and empty) and its shade there, 0 to 1 over the ramp. `bias` (ramp x height
    x width, squared Lab) counts against a ramp where it is not expected."""
    light, lit = part[..., :3].mean(2), part[..., 3] > 0
    lit &= light > DARK
    family = np.full(light.shape, -1)
    if lit.any():
        px, weight = lab(part[..., :3][lit]), (0.6, 1.0, 1.0)
        far = [(((px[:, None] - lab(r)[None]) * weight) ** 2).sum(-1).min(1) + (0 if bias is None else bias[k][lit])
               for k, r in enumerate(ramps)]
        family[lit] = np.argmin(far, axis=0)
    shade = np.zeros(light.shape)
    for k in range(len(ramps)):
        mine = family == k
        if mine.any():
            low, high = np.percentile(light[mine], (4, 97))
            shade[mine] = np.clip((light[mine] - low) / max(24, high - low), 0, 1)
    return family, shade


def bared(part: np.ndarray) -> np.ndarray:
    """The object without the draft's own outline (dark pixels reached from outside, a twelfth of its size deep), for a
    sprite whose outline is drawn after the fit."""
    h, w = part.shape[:2]
    out = np.pad(part, ((1, 1), (1, 1), (0, 0)))
    dark = out[..., :3].mean(2) <= DARK
    for _ in range(max(h, w) // 12):
        solid = out[..., 3] > 0
        inner = solid.copy()
        inner[1:-1, 1:-1] &= solid[:-2, 1:-1] & solid[2:, 1:-1] & solid[1:-1, :-2] & solid[1:-1, 2:]
        out[solid & ~inner & dark] = 0
    solid = out[..., 3] > 0
    ys, xs = np.flatnonzero(solid.any(1)), np.flatnonzero(solid.any(0))
    return out[ys[0]:ys[-1] + 1, xs[0]:xs[-1] + 1] if len(ys) else part


def vote(part: np.ndarray, ramps: list[Ramp], size: int = SIZE, least: float = LIT,
         bias: np.ndarray | None = None) -> tuple[np.ndarray, np.ndarray]:
    """The object on the size x size grid: each pixel's ramp (-1 where empty) and its shade there, before any rim.
    A cell is dark (shade 0) unless more than `least` of it is lit."""
    h, w = part.shape[:2]
    scale = size / max(h, w)
    gw, gh = max(1, round(w * scale)), max(1, round(h * scale))
    left, top = (size - gw) // 2, (size - gh) // 2
    family, shade = snap(part, ramps, bias)
    share = np.array([(family == k).sum() for k in range(len(ramps))])
    main = int(share.argmax())
    mat, idx = np.full((size, size), -1), np.zeros((size, size), int)
    for y in range(gh):
        for x in range(gw):
            box = np.s_[h * y // gh:h * (y + 1) // gh, w * x // gw:w * (x + 1) // gw]
            solid = part[box][..., 3] > 0
            if solid.mean() < 0.5:
                continue
            fam, shd = family[box][solid], shade[box][solid]
            lit = fam >= 0
            counts = np.bincount(fam[lit], minlength=len(ramps)) if lit.any() else np.zeros(len(ramps))
            k = int(counts.argmax()) if lit.any() else main
            for j in np.argsort(share):  # the rarest first
                if lit.any() and share[j] < share[k] and counts[j] > ACCENT * len(fam):
                    k = int(j)
                    break
            mat[top + y, left + x] = k
            top_shade = len(ramps[k]) - 1
            if lit.mean() > least:
                idx[top + y, left + x] = 1 + round(float(np.median(shd[fam == k])) * (top_shade - 1))
    return mat, idx


def fit(part: np.ndarray, ramps: list[Ramp], paint: list[Ramp] | None = None, size: int = SIZE) -> Image.Image:
    """The object on the size x size grid, in its ramps' colours only, or in `paint`'s (the same shape, recoloured)."""
    mat, idx = vote(part, ramps, size)
    rimmed(mat, idx)
    capped(mat, idx)
    out = np.zeros((size, size, 4), np.uint8)
    for k, r in enumerate(paint or ramps):
        out[mat == k] = np.hstack([r[idx[mat == k]], np.full(((mat == k).sum(), 1), 255)])
    return Image.fromarray(out, "RGBA")


def rimmed(mat: np.ndarray, idx: np.ndarray) -> None:
    """The silhouette's edge in its material's darkest shade; a part one or two pixels thick keeps its lit side."""
    s = np.pad(mat >= 0, 1)
    up, down, west, east = s[:-2, 1:-1], s[2:, 1:-1], s[1:-1, :-2], s[1:-1, 2:]
    solid = s[1:-1, 1:-1]
    inner = solid & up & down & west & east
    p = np.pad(inner, 1)
    near = sum(p[1 + dy:p.shape[0] - 1 + dy, 1 + dx:p.shape[1] - 1 + dx] for dy in (-1, 0, 1) for dx in (-1, 0, 1)) > 0
    edge = solid & ~inner
    thin = edge & ~near
    idx[edge & ~thin] = 0
    idx[thin & (~down | ~east) & (up | west)] = 0


def capped(mat: np.ndarray, idx: np.ndarray, most: int = MOST) -> None:
    """At most that many colours: the rarest joins the nearest shade in use of its own ramp."""
    while True:
        used, counts = np.unique(np.stack([mat[mat >= 0], idx[mat >= 0]], 1), axis=0, return_counts=True)
        if len(used) <= most:
            return
        for k, i in used[np.argsort(counts, kind="stable")]:
            others = used[(used[:, 0] == k) & (used[:, 1] != i)][:, 1]
            if len(others):
                idx[(mat == k) & (idx == i)] = others[np.abs(others - i).argmin()]
                break
        else:
            return
