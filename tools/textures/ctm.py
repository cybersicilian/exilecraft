"""Connected-texture sprites for Athena's `athena:ctm` loader, derived from one framed block texture.

Athena splits each face into quadrants and picks, per quadrant, one of five sprites by which neighbours match:
`particle` (none: the block's own framed texture), `vertical` (joined above or below: the left and right frame
stay), `horizontal` (joined left or right: the top and bottom frame stay), `center` (joined both ways but not on the
diagonal: only the frame's corner shows, an inner notch) and `empty` (joined all round: no frame). Every sprite here
is cut from the framed texture itself, so the faces stay the design's own pixels; it suits any texture whose frame
is the outer `b` rows and columns (polished slabs, panels, framed glass).
"""
from __future__ import annotations

import numpy as np
from PIL import Image


def _unframed(a: np.ndarray, b: int) -> np.ndarray:
    """The face with its frame replaced by the rows and columns just inside it."""
    e = a.copy()
    n = a.shape[0]
    e[:b], e[n - b:] = a[b:2 * b], a[n - 2 * b:n - b]
    e[:, :b], e[:, n - b:] = e[:, b:2 * b], e[:, n - 2 * b:n - b]
    return e


def sprites(img: Image.Image, b: int = 1) -> dict[str, Image.Image]:
    a = np.asarray(img.convert("RGBA"))
    n = a.shape[0]
    empty = _unframed(a, b)
    horizontal, vertical, center = empty.copy(), empty.copy(), empty.copy()
    rows, cols = np.r_[0:b, n - b:n], np.r_[0:b, n - b:n]
    horizontal[rows] = a[rows]                                       # keep the top and bottom frame ...
    horizontal[np.ix_(rows, cols)] = a[np.ix_(rows, np.r_[b:2 * b, n - 2 * b:n - b])]   # ... running on at the ends
    vertical[:, cols] = a[:, cols]
    vertical[np.ix_(rows, cols)] = a[np.ix_(np.r_[b:2 * b, n - 2 * b:n - b], cols)]
    center[np.ix_(rows, cols)] = a[np.ix_(rows, cols)]
    return {k: Image.fromarray(v, "RGBA") for k, v in
            (("empty", empty), ("horizontal", horizontal), ("vertical", vertical), ("center", center))}


def blockstate(ns: str, tex: str, state: dict) -> dict:
    """Wrap a blockstate in Athena's loader; `tex` is the framed texture's path under textures/ (block/...)."""
    t = f"{ns}:{tex}"
    return {"athena:loader": "athena:ctm",
            "ctm_textures": {"particle": t, **{k: f"{t}_ctm/{k}" for k in ("empty", "horizontal", "vertical",
                                                                         "center")}},
            **state}
