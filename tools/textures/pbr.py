"""LabPBR 1.3 maps from an albedo texture (the contract agreed with the Exile Lantern shader thread).

_n: R,G normal (DirectX, Y down), B AO (255 none), A height (1-255, never 0 on visible texels).
_s: R perceptual smoothness, G F0 (0-229 dielectric; 230 iron, 231 gold, 234 copper, 255 albedo metal),
    B porosity 0-64, A emission 0-254 (255 none).

Height comes from luminance with the darkest colours as cavities (mortar, cracks, grooves), so it follows whatever
vanilla structure the albedo was derived from. Ported from the art workspace's P1 generator and generalised to
take a material kind and an emission mask. Works on animation strips frame by frame.
"""
from __future__ import annotations

import numpy as np
from PIL import Image

from vanilla_kit import luminance

KINDS = {
    #         height base/span, cavity base/span, normal strength, smoothness, f0, porosity
    "stone": (231, 20, 198, 12, 0.045, 48, 10, 55),
    "wood": (235, 16, 212, 12, 0.035, 58, 10, 60),
    "leaves": (240, 12, 225, 10, 0.025, 40, 10, 140),
    "metal": (239, 13, 216, 10, 0.028, 190, 255, 0),
}


def _roll(a, y, x):
    return np.roll(np.roll(a, y, axis=0), x, axis=1)


def _frame(rgba: np.ndarray, kind: str, emissive: np.ndarray | None) -> tuple[np.ndarray, np.ndarray]:
    hb, hs, cb, cs, strength, smooth, f0, por = KINDS[kind]
    vis = rgba[..., 3] > 0
    lum = luminance(rgba.astype(float))
    vals = np.unique(lum[vis]) if vis.any() else np.array([0.0])
    dark = lum <= float(np.quantile(vals, 0.22))
    lo, hi = float(lum[vis].min()) if vis.any() else 0, float(lum[vis].max()) if vis.any() else 1
    norm = (lum - lo) / max(hi - lo, 1)
    height = hb + norm * hs
    height[dark] = cb + norm[dark] * cs
    dx = (_roll(height, -1, -1) + 2 * _roll(height, 0, -1) + _roll(height, 1, -1)
          - _roll(height, -1, 1) - 2 * _roll(height, 0, 1) - _roll(height, 1, 1)) / 8
    dy = (_roll(height, -1, -1) + 2 * _roll(height, -1, 0) + _roll(height, -1, 1)
          - _roll(height, 1, -1) - 2 * _roll(height, 1, 0) - _roll(height, 1, 1)) / 8
    nx, ny = -dx * strength, -dy * strength
    length = np.sqrt(nx * nx + ny * ny + 1)
    ao = np.clip(255 - (255 - height) * 0.65, 0, 255)
    n = np.stack(((nx / length * 0.5 + 0.5) * 255, (ny / length * 0.5 + 0.5) * 255, ao, np.clip(height, 1, 255)), -1)
    s = np.zeros_like(n)
    s[..., 0] = smooth
    s[..., 0][dark] = max(0, smooth - 25)
    s[..., 1], s[..., 2], s[..., 3] = f0, por, 255
    if emissive is not None:
        s[..., 3][emissive] = 254
        s[..., 0][emissive] = 20
    n[~vis] = 0
    s[~vis] = 0
    return np.uint8(np.round(n)), np.uint8(np.round(s))


def maps(albedo: Image.Image, kind: str, emissive: np.ndarray | None = None) -> tuple[Image.Image, Image.Image]:
    """(_n, _s) for an albedo or a vertical animation strip; `emissive` is a 16x16 mask applied to every frame."""
    a = np.array(albedo.convert("RGBA"))
    w = a.shape[1]
    ns, ss = [], []
    for i in range(a.shape[0] // w):
        n, s = _frame(a[i * w:(i + 1) * w], kind, emissive)
        ns.append(n)
        ss.append(s)
    return Image.fromarray(np.concatenate(ns), "RGBA"), Image.fromarray(np.concatenate(ss), "RGBA")
