"""Vanilla kit: derive block textures from Minecraft's own art, so ours sit beside vanilla without looking foreign.

General mechanism, no pack names in here: read textures out of a Minecraft client jar, then re-colour them onto a
new material while keeping Mojang's pixel structure exactly (every mortar line, grain streak and chisel mark stays
where vanilla put it; only the colours change). Kitbash helpers pick pixels out (the darkest level, pixels that
differ from another texture, saturated flecks) so a family can add glow, cracks or a second material.

Used by build_families.py with families.json; usable on its own from any Python tool:

    jar = VanillaJar.find()
    img = jar.texture("block/deepslate_bricks")
    out = gradient_map(img, parse_ramp(["361d1c", "713e3a", "955c57"]))
"""
from __future__ import annotations

import io
import os
import zipfile
from dataclasses import dataclass

import numpy as np
from PIL import Image

LUMA = np.array([0.2126, 0.7152, 0.0722])

JAR_CANDIDATES = (
    "~/Library/Application Support/minecraft/versions/1.21.1/1.21.1.jar",
    "~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar",
    "~/.minecraft/versions/1.21.1/1.21.1.jar",
)


@dataclass
class VanillaJar:
    """Read-only access to `assets/minecraft/textures/...` in a client jar."""
    path: str

    @classmethod
    def find(cls, explicit: str | None = None) -> "VanillaJar":
        for p in ([explicit] if explicit else []) + [os.path.expanduser(c) for c in JAR_CANDIDATES]:
            if p and os.path.isfile(p):
                return cls(p)
        raise FileNotFoundError("no Minecraft 1.21.1 client jar found; pass --jar")

    def raw(self, rel: str) -> bytes:
        with zipfile.ZipFile(self.path) as z:
            return z.read(f"assets/minecraft/textures/{rel}")

    def texture(self, rel: str) -> Image.Image:
        """`rel` is relative to textures/, without .png (e.g. 'block/spruce_log')."""
        return Image.open(io.BytesIO(self.raw(rel + ".png"))).convert("RGBA")

    def mcmeta(self, rel: str) -> bytes | None:
        try:
            return self.raw(rel + ".png.mcmeta")
        except KeyError:
            return None


# ---------------------------------------------------------------- colour

def parse_ramp(stops: list[str]) -> np.ndarray:
    """Hex stops, darkest first, as an (n, 3) float array."""
    return np.array([[int(s[i:i + 2], 16) for i in (0, 2, 4)] for s in stops], dtype=float)


def luminance(rgb: np.ndarray) -> np.ndarray:
    return rgb[..., :3] @ LUMA


def sample_ramp(ramp: np.ndarray, t: np.ndarray) -> np.ndarray:
    """Piecewise-linear colour at positions t in [0, 1] along the ramp."""
    t = np.clip(t, 0, 1) * (len(ramp) - 1)
    i = np.minimum(np.floor(t).astype(int), len(ramp) - 2)
    f = (t - i)[..., None]
    return ramp[i] * (1 - f) + ramp[i + 1] * f


def gradient_map(img: Image.Image, ramp: np.ndarray, mask: np.ndarray | None = None,
                 rank_weight: float = 0.5) -> Image.Image:
    """Re-colour the opaque pixels (or `mask`) of `img` onto `ramp`.

    Each distinct source colour keeps its own output colour, so the shade count and layout stay vanilla's. Its
    position on the ramp blends its luminance rank (uses the whole ramp) with its normalised luminance (keeps
    vanilla's spacing between shades); `rank_weight` sets the mix.
    """
    a = np.array(img, dtype=float)
    sel = (a[..., 3] > 0) if mask is None else (mask & (a[..., 3] > 0))
    if not sel.any():
        return img.copy()
    cols, inv = np.unique(a[sel][:, :3], axis=0, return_inverse=True)
    lum = luminance(cols)
    order = np.argsort(np.argsort(lum, kind="stable"), kind="stable")
    rank = order / max(len(cols) - 1, 1)
    span = lum.max() - lum.min()
    norm = (lum - lum.min()) / span if span > 0 else np.full_like(lum, 0.5)
    new = sample_ramp(ramp, rank_weight * rank + (1 - rank_weight) * norm)
    out = a.copy()
    out[sel, :3] = new[inv.reshape(-1)]
    return Image.fromarray(np.uint8(np.round(out)), "RGBA")


def tone_map(img: Image.Image, ramp: np.ndarray, key: np.ndarray, mask: np.ndarray | None = None) -> Image.Image:
    """Re-colour keeping vanilla's own contrast: each colour's luminance is scaled so the source's mean lands on
    `key`'s luminance, then takes the ramp colour of that luminance. The ramp supplies hue and saturation along
    luminance (it must run dark to light); out-of-range values clamp to its ends. Use this when the ramp spans more
    than one texture needs, e.g. a wood ramp shared by planks, stripped logs and doors."""
    a = np.array(img, dtype=float)
    sel = (a[..., 3] > 0) if mask is None else (mask & (a[..., 3] > 0))
    if not sel.any():
        return img.copy()
    lum = luminance(a[sel])
    target = lum * (luminance(key) / max(lum.mean(), 1))
    lr = luminance(ramp)
    t = np.interp(target, lr, np.linspace(0, 1, len(ramp)))
    out = a.copy()
    out[sel, :3] = sample_ramp(ramp, t)
    return Image.fromarray(np.uint8(np.round(out)), "RGBA")


def palette_of(img: Image.Image) -> np.ndarray:
    a = np.array(img, dtype=float)
    return np.unique(a[a[..., 3] > 0][:, :3], axis=0)


def classify(img: Image.Image, refs: list[Image.Image], max_dist: float = 40.0) -> np.ndarray:
    """Label each pixel with the index of the reference whose palette holds its nearest colour; -1 if none is
    within `max_dist` (RGB distance) or the pixel is transparent. Splits e.g. a log top into bark and wood."""
    a = np.array(img, dtype=float)[..., :3]
    best = np.full(a.shape[:2], np.inf)
    label = np.full(a.shape[:2], -1)
    for k, ref in enumerate(refs):
        pal = palette_of(ref)
        d = np.sqrt(((a[:, :, None, :] - pal[None, None]) ** 2).sum(-1)).min(-1)
        hit = d < best
        best[hit], label[hit] = d[hit], k
    label[(best > max_dist) | (np.array(img)[..., 3] == 0)] = -1
    return label


# ---------------------------------------------------------------- selections (kitbash masks)

def frames(img: Image.Image) -> list[Image.Image]:
    """Split a vertical animation strip into square frames."""
    w = img.width
    return [img.crop((0, i * w, w, (i + 1) * w)) for i in range(img.height // w)]


def darkest(img: Image.Image, levels: int = 1) -> np.ndarray:
    """Pixels in the `levels` darkest distinct luminance levels (mortar, carving grooves)."""
    a = np.array(img, dtype=float)
    lum = np.round(luminance(a))
    vals = np.unique(lum[a[..., 3] > 0])
    return (lum <= vals[min(levels, len(vals)) - 1]) & (a[..., 3] > 0)


def brightest_in(img: Image.Image, quantile: float) -> np.ndarray:
    lum = luminance(np.array(img, dtype=float))
    return lum >= np.quantile(lum, quantile)


def differs(img: Image.Image, other: Image.Image, darker_only: bool = True) -> np.ndarray:
    """Pixels where `img` differs from `other` (the cracks of cracked_* against its base)."""
    a, b = np.array(img, dtype=float), np.array(other, dtype=float)
    d = np.abs(a[..., :3] - b[..., :3]).sum(-1) > 6
    return d & (luminance(a) < luminance(b)) if darker_only else d


def saturated(img: Image.Image, threshold: float = 0.35) -> np.ndarray:
    """Pixels with HSV saturation above `threshold` (gold flecks in blackstone, ore in stone)."""
    a = np.array(img, dtype=float)[..., :3]
    mx, mn = a.max(-1), a.min(-1)
    return np.where(mx > 0, (mx - mn) / np.maximum(mx, 1), 0) > threshold


# ---------------------------------------------------------------- output

def strip(images: list[Image.Image]) -> Image.Image:
    """Stack frames into a vertical animation strip."""
    w = images[0].width
    out = Image.new("RGBA", (w, w * len(images)))
    for i, im in enumerate(images):
        out.paste(im, (0, i * w))
    return out


def contact_sheet(rows: list[tuple[str, list[tuple[str, Image.Image]]]], scale: int = 6) -> Image.Image:
    """One labelled row per member: e.g. [('vanilla', src), ('old', old), ('new', new)]."""
    from PIL import ImageDraw
    cell, lab, head = 16 * scale + 6, 12, 120
    cols = max(len(r[1]) for r in rows)
    sheet = Image.new("RGBA", (head + cols * cell, len(rows) * (cell + lab)), (34, 34, 38, 255))
    d = ImageDraw.Draw(sheet)
    for y, (name, cells) in enumerate(rows):
        oy = y * (cell + lab) + 3
        d.text((4, oy + cell // 2 - 6), name[:20], fill=(230, 230, 230, 255))
        for x, (label, im) in enumerate(cells):
            if im is None:
                continue
            t = im.crop((0, 0, im.width, im.width)).resize((16 * scale, 16 * scale), Image.NEAREST)
            sheet.alpha_composite(t, (head + x * cell, oy))
            d.text((head + x * cell, oy + 16 * scale + 1), label, fill=(170, 170, 170, 255))
    return sheet
