"""Style audit: measure textures against the pack's pixel rules and lay them out on contact sheets.

General: give it folders of PNGs; it knows nothing about the pack's mods. The rules it checks are the ones
pixel_style.py draws by (measured from vanilla): few shades per material, no dithering, muted saturation, light
from the top-left, no pure-black outlines, 16x16 for blocks and items.

    python3 tools/textures/style_audit.py mods/exile-core/src/main/resources/assets --out /tmp/audit
    python3 tools/textures/style_audit.py <dir>... --out <dir> [--only block,item] [--scale 4]

Writes `<out>/audit.tsv` (one row per texture: metrics and flags) and one sheet per texture folder,
`<out>/sheet-<folder>.png`, flagged textures framed in red. Exit code is 0; this is a lens, not a gate.
"""
from __future__ import annotations

import argparse
import colorsys
from collections import Counter
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

# Thresholds, from vanilla 1.21.1 blocks and items (stone 5 colours, oak_planks 6, iron_ingot 7, diamond 9,
# the busiest vanilla item sprites about 20; saturation of vanilla's most vivid items about 0.7).
MAX_COLOURS = 24
MAX_SAT = 0.78
DITHER_SHARE = 0.10  # share of a 2-D checker; a 4-row dithered band in a 16x16 scores 0.12
BLACK = 24  # luminance below this is "pure black"


@dataclass
class Report:
    path: Path
    size: tuple[int, int]
    colours: int
    sat: float
    dither: float
    light: float  # top-left minus bottom-right luminance inside the shape, -1..1
    black_edge: float  # share of silhouette edge pixels that are pure black
    flat: float  # share of opaque pixels in the single most common colour
    flags: list[str] = field(default_factory=list)


def _lum(rgb: np.ndarray) -> np.ndarray:
    return rgb[..., 0] * 0.299 + rgb[..., 1] * 0.587 + rgb[..., 2] * 0.114


def first_frame(im: Image.Image) -> Image.Image:
    w, h = im.size
    return im.crop((0, 0, w, w)) if h > w and h % w == 0 else im


def measure(path: Path) -> Report:
    im = first_frame(Image.open(path).convert("RGBA"))
    a = np.asarray(im).astype(float)
    rgb, alpha = a[..., :3], a[..., 3]
    solid = alpha > 127
    px = rgb[solid]
    colours = len({tuple(p) for p in px.astype(int)}) if len(px) else 0
    sat = float(np.mean([colorsys.rgb_to_hsv(*(p / 255))[1] for p in px])) if len(px) else 0.0
    lum = _lum(rgb)
    # dithering: a pixel inside a 2-D checker, unlike its four orthogonal neighbours and like all four diagonal ones.
    # A clean 45-degree edge, line or outlined stroke runs along one diagonal only, so it is not dither (#802).
    q = np.where(solid, np.round(lum / 24), -1)
    up, down = np.roll(q, 1, 0), np.roll(q, -1, 0)
    checker = ((q != up) & (q != down) & (q != np.roll(q, 1, 1)) & (q != np.roll(q, -1, 1))
               & (q == np.roll(up, 1, 1)) & (q == np.roll(up, -1, 1))
               & (q == np.roll(down, 1, 1)) & (q == np.roll(down, -1, 1)))
    dither = float(np.mean(checker[solid])) if solid.any() else 0.0
    h, w = lum.shape
    yy, xx = np.mgrid[0:h, 0:w]
    tl = solid & ((xx + yy) < (w + h) / 2 - 2)
    br = solid & ((xx + yy) > (w + h) / 2 + 2)
    light = float((lum[tl].mean() - lum[br].mean()) / 255) if tl.any() and br.any() else 0.0
    inner = solid & np.roll(solid, 1, 0) & np.roll(solid, -1, 0) & np.roll(solid, 1, 1) & np.roll(solid, -1, 1)
    edge = solid & ~inner
    black_edge = float(np.mean(lum[edge] < BLACK)) if edge.any() and not solid.all() else 0.0
    flat = Counter(map(tuple, px.astype(int))).most_common(1)[0][1] / len(px) if len(px) else 0.0
    return Report(path, im.size, colours, sat, dither, light, black_edge, flat)


def judge(r: Report, kind: str) -> Report:
    flow = r.path.stem.endswith("_flow") and r.size[0] == 32  # vanilla's flowing fluids are 32 px (water_flow)
    if kind in ("block", "item") and r.size != (16, 16) and r.size[0] != 16 and not flow:
        r.flags.append(f"size {r.size[0]}x{r.size[1]}")
    if kind in ("block", "item") and r.colours > MAX_COLOURS:
        r.flags.append(f"{r.colours} colours")
    if r.sat > MAX_SAT:
        r.flags.append(f"sat {r.sat:.2f}")
    if kind == "overlay":
        return r
    if r.dither > DITHER_SHARE:
        r.flags.append(f"dither {r.dither:.2f}")
    if kind == "item" and r.light < -0.06:
        r.flags.append("lit from below-right")
    if kind == "block" and r.flat > 0.55:
        r.flags.append("flat fill")
    if r.black_edge > 0.5:
        r.flags.append("black outline")
    return r


OVERLAY_HINTS = ("modifiers", "overlay", "_liquid", "empty_slot_", "empty_armor_slot_")


def kind_of(path: Path) -> str:
    """block, item, gui, entity... or overlay: a partial layer drawn over another sprite (Tinkers modifier marks,
    potion liquids, engraved slot icons), judged only on colour, since its edges are not a silhouette."""
    parts = path.parts
    if any(h in part for part in parts[-3:] for h in OVERLAY_HINTS):
        return "overlay"
    if "textures" in parts:
        sub = parts[parts.index("textures") + 1]
        return {"block": "block", "item": "item"}.get(sub, sub)
    return "other"


def folder_of(path: Path) -> str:
    parts = path.parts
    i = parts.index("textures") if "textures" in parts else len(parts) - 2
    ns = parts[i - 1] if i > 0 else "?"
    return ns + "-" + "-".join(parts[i + 1:-1])


def sheet(reports: list[Report], scale: int, per_row: int = 12) -> Image.Image:
    cell = 16 * scale + 8
    label = 22
    rows = (len(reports) + per_row - 1) // per_row
    out = Image.new("RGBA", (per_row * cell + 8, rows * (cell + label) + 8), (46, 40, 34, 255))
    d = ImageDraw.Draw(out)
    for i, r in enumerate(reports):
        x, y = 8 + (i % per_row) * cell, 8 + (i // per_row) * (cell + label)
        im = first_frame(Image.open(r.path).convert("RGBA"))
        im = im.resize((16 * scale, int(16 * scale * im.size[1] / im.size[0])), Image.NEAREST)
        im = im.crop((0, 0, 16 * scale, 16 * scale))
        bg = Image.new("RGBA", im.size, (139, 139, 139, 255))  # vanilla slot grey
        bg.alpha_composite(im)
        out.paste(bg, (x, y))
        if r.flags:
            d.rectangle((x - 3, y - 3, x + 16 * scale + 2, y + 16 * scale + 2), outline=(220, 60, 50, 255), width=2)
        d.text((x, y + 16 * scale + 2), r.path.stem[:18], fill=(230, 220, 200, 255))
        if r.flags:
            d.text((x, y + 16 * scale + 11), r.flags[0][:18], fill=(255, 120, 100, 255))
    return out


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("roots", nargs="+", type=Path)
    ap.add_argument("--out", type=Path, required=True)
    ap.add_argument("--only", default="", help="comma list of texture kinds (block,item,gui,entity,...)")
    ap.add_argument("--scale", type=int, default=4)
    args = ap.parse_args()
    only = {k for k in args.only.split(",") if k}
    args.out.mkdir(parents=True, exist_ok=True)
    groups: dict[str, list[Report]] = {}
    for root in args.roots:
        for p in sorted(root.rglob("*.png")):
            if p.stem.endswith(("_n", "_s", "_e", "_glow")):
                continue
            k = kind_of(p)
            if only and k not in only:
                continue
            groups.setdefault(folder_of(p), []).append(judge(measure(p), k))
    with (args.out / "audit.tsv").open("w") as f:
        f.write("path\tsize\tcolours\tsat\tdither\tlight\tblack_edge\tflat\tflags\n")
        for reps in groups.values():
            for r in reps:
                f.write(f"{r.path}\t{r.size[0]}x{r.size[1]}\t{r.colours}\t{r.sat:.2f}\t{r.dither:.2f}\t"
                        f"{r.light:.2f}\t{r.black_edge:.2f}\t{r.flat:.2f}\t{'; '.join(r.flags)}\n")
    for name, reps in groups.items():
        sheet(reps, args.scale).save(args.out / f"sheet-{name}.png")
    flagged = sum(bool(r.flags) for reps in groups.values() for r in reps)
    total = sum(len(v) for v in groups.values())
    print(f"{total} textures in {len(groups)} folders, {flagged} flagged -> {args.out}")


if __name__ == "__main__":
    main()
