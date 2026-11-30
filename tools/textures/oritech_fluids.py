"""Oritech's fluid textures redrawn by the pack's pixel rules (#800): clumpy shades that churn, never gradients.

Vanilla's still fluids are a 16 px strip of frames whose clumps drift and reform; its flowing ones are 32 px and
scroll down. Each texture here is a looping field of clumps: two smooth tiling noise fields mixed by the frame's
phase (cos, sin), cut into a few shades by rank so every frame keeps the same share of each shade, then coloured
through one ramp. Frame counts match the shipped .mcmeta files, which stay as they are.

- molten_metal (tinted per metal and for mineral slurry): pale greys, so the tint carries the colour; slow churn.
- molten_metal_flow: the same greys, stretched down the flow and scrolling 2 px a frame.
- fluid_roiling_plasma (Sheol fire): the ember ramp, heat being the one colour that may glow; fast churn.
- fluid_strange_mixture (strange matter, and the Shrinker's surface): its own plum ramp, slow swirl.
- fluid_molten (heavy oil, naphtha), fluid_steam (steam, diesel) and fluid_strange_pale_2 (fuel, biofuel): tinted
  by Oritech per fluid, so drawn in the tint greys too (#1067). Steam keeps to the pale end and broad pools.

    python3 tools/textures/oritech_fluids.py                      # write the textures
    python3 tools/textures/oritech_fluids.py --sheet review.png   # plus before/after frames at 4x
    python3 tools/textures/oritech_fluids.py --check              # exit 1 if any output is stale
"""
from __future__ import annotations

import argparse
import io
import json
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
REL = "mods/oritech/common/src/main/resources/assets/oritech/textures/block/fluid"
RAMPS: dict[str, list[str]] = json.load(open(HERE / "palette.json"))["ramps"]
# A tinted texture is drawn in neutral greys (not a material), bright enough that the tint shows its hue.
TINT_GREY = ["7a7a7a", "939393", "aaaaaa", "c0c0c0", "d6d6d6", "ececec"]


@dataclass(frozen=True)
class Fluid:
    ramp: list[str]
    weights: list[float]   # share of each shade, darkest first
    frames: int
    size: int = 16
    grain: int = 2         # smoothing passes: 1 = stone-sized clumps, 3 = broad pools
    stretch: int = 0       # extra vertical smoothing passes (flowing fluids run downhill)
    scroll: int = 0        # px the field moves down per frame
    seed: int = 0


FLUIDS: dict[str, Fluid] = {
    "molten_metal": Fluid(TINT_GREY, [1, 2, 4, 4, 2, 1], 20, grain=2, seed=8001),
    "molten_metal_flow": Fluid(TINT_GREY, [1, 2, 4, 4, 2, 1], 16, size=32, grain=1, stretch=3, scroll=2, seed=8002),
    "fluid_roiling_plasma": Fluid(RAMPS["ember"], [1, 2, 3, 3, 3, 1], 30, grain=2, seed=8003),
    "fluid_strange_mixture": Fluid(RAMPS["strange_matter"], [3, 4, 4, 2, 1, 1, 0.5], 30, grain=3, seed=8004),
    "fluid_molten": Fluid(TINT_GREY, [1, 2, 4, 4, 2, 1], 30, grain=2, seed=8005),
    "fluid_steam": Fluid(TINT_GREY[2:], [1, 3, 4, 2], 30, grain=3, seed=8006),
    "fluid_strange_pale_2": Fluid(TINT_GREY, [1, 2, 4, 4, 2, 1], 30, grain=3, seed=8007),
}


def smooth(f: np.ndarray, passes: int, axis: int | None = None) -> np.ndarray:
    """Wrapping box blur (so the texture tiles); along one axis only when `axis` is given."""
    for _ in range(passes):
        if axis is None:
            f = (f * 2 + np.roll(f, 1, 0) + np.roll(f, -1, 0) + np.roll(f, 1, 1) + np.roll(f, -1, 1)) / 6
        else:
            f = (f * 2 + np.roll(f, 1, axis) + np.roll(f, -1, axis)) / 4
    return f


def by_rank(f: np.ndarray, weights: list[float]) -> np.ndarray:
    """Cut a field into shade indices so each shade covers its weight exactly (as pixel_style.clumps does)."""
    order = np.argsort(f, axis=None, kind="stable")
    cuts = np.round(np.cumsum([0] + list(weights)) / sum(weights) * f.size).astype(int)
    out = np.empty(f.size, dtype=int)
    for lv, (a, b) in enumerate(zip(cuts[:-1], cuts[1:])):
        out[order[a:b]] = lv
    return out.reshape(f.shape)


def strip(fl: Fluid) -> Image.Image:
    r = np.random.default_rng(fl.seed)
    a, b = (smooth(smooth(r.random((fl.size, fl.size)), fl.grain), fl.stretch, 0) for _ in range(2))
    ramp = np.array([[int(h[i:i + 2], 16) for i in (0, 2, 4)] for h in fl.ramp], np.uint8)
    out = np.zeros((fl.size * fl.frames, fl.size, 4), np.uint8)
    for k in range(fl.frames):
        t = 2 * np.pi * k / fl.frames
        f = np.roll(np.cos(t) * a + np.sin(t) * b, k * fl.scroll, 0)
        out[k * fl.size:(k + 1) * fl.size, :, :3] = ramp[by_rank(f, fl.weights)]
        out[k * fl.size:(k + 1) * fl.size, :, 3] = 255
    return Image.fromarray(out, "RGBA")


def images() -> dict[str, Image.Image]:
    return {name: strip(fl) for name, fl in FLUIDS.items()}


def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG")
    return buf.getvalue()


def before(name: str) -> Image.Image | None:
    r = subprocess.run(["git", "-C", str(ROOT), "show", f"HEAD:{REL}/{name}.png"], capture_output=True)
    return Image.open(io.BytesIO(r.stdout)).convert("RGBA") if r.returncode == 0 else None


def sheet(imgs: dict[str, Image.Image], path: Path, shown: int = 8, scale: int = 4) -> None:
    """Before and after rows per fluid: `shown` frames spread over the loop, each at `scale`x."""
    rows = [(im, n) for n in imgs for im in (before(n), imgs[n]) if im is not None]
    cell = 32 * scale + 6
    out = Image.new("RGBA", (shown * cell + 6, len(rows) * cell + 6), (46, 40, 34, 255))
    for j, (im, _) in enumerate(rows):
        w = im.width
        k = im.height // w
        for i in range(shown):
            f = im.crop((0, (i * k // shown) * w, w, (i * k // shown + 1) * w))
            out.paste(f.resize((w * scale, w * scale), Image.NEAREST), (6 + i * cell, 6 + j * cell))
    out.save(path)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--sheet", type=Path)
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    imgs, stale = images(), []
    for name, im in imgs.items():
        path = ROOT / REL / f"{name}.png"
        if args.check:
            if not path.exists() or path.read_bytes() != png(im):
                stale.append(name)
            continue
        path.write_bytes(png(im))
    if args.sheet:
        sheet(imgs, args.sheet)
    if stale:
        print(f"{len(stale)} stale, e.g. {stale[0]}")
        sys.exit(1)
    print(f"{len(imgs)} fluids -> {REL}" if not args.check else "fluids up to date")


if __name__ == "__main__":
    main()
