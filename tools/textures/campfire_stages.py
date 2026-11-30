#!/usr/bin/env python3
"""Campfire burn-stage textures, derived from vanilla's campfire art (Ian, 2026-11-29: "campfires should have visual
cues of burn state").

The campfire's UV layout is vanilla's (template_campfire), so the pixel structure comes from vanilla's
`campfire_log.png`, `campfire_log_lit.png` and `campfire_fire.png`; every colour comes from palette.json's shared
ramps (wood, ink for char, ash, stone, ember, glass for wet sheen), at most 7 shades per material:

    python3 tools/textures/campfire_stages.py                  # read vanilla from the client jar
    python3 tools/textures/campfire_stages.py <folder>         # or from a folder holding those three pngs

How: each vanilla pixel is classed (bark, cut end, bed stone, the gaps between logs, coal, ember) and, within its
class, ranked by luminance over every frame (one vanilla colour always lands on one shade, so the frames still
interpolate cleanly). Each stage gives a class its list of (ramp, shade) levels, darkest first, and the weight
of each, so the rank picks the level. Frame layouts and .mcmeta match vanilla's (lit log: 4 frames, interpolated,
frametime 20; fire: 8 frames, frametime 2).

Layout of campfire_log(_lit).png, as the template_campfire model reads it: rows 0-3 bark (log sides), rows 4-7 the
cut end (4x4 in the corner), rows 8-15 the bed under the logs (grey stones cold, glowing coals lit).
"""
from __future__ import annotations

import colorsys
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from vanilla_kit import VanillaJar  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/block"
RAMPS: dict[str, list[str]] = json.loads((Path(__file__).parent / "palette.json").read_text())["ramps"]

Level = tuple[str, int]
Spec = dict[str, tuple[list[Level], list[float]]]  # class -> (levels darkest first, weights)
RGBA = np.ndarray


def lv(ramp: str, *shades: int) -> list[Level]:
    return [(ramp, s) for s in shades]


# ---------------------------------------------------------------- stages

LOG_STAGES: dict[str, Spec] = {
    # out: blackened bark whose ridges have gone to ash, a charred core in the cut end, a bed of pale ash
    "campfire_log_charred": {
        "bark": (lv("ink", 0, 1, 2) + [("wood", 1), ("ash", 3)], [2, 3, 3, 2, 1.2]),
        "end": (lv("ink", 0, 1) + lv("wood", 1, 2), [1, 2, 2, 1]),
        "bed": ([("ink", 1)] + lv("ash", 1, 2, 3, 4), [1, 2, 3, 3, 2]),
        "gap": (lv("ink", 0), [1]),
    },
    # doused: soaked dark bark with a cold sheen, the bed stones dark and wet
    "campfire_log_wet": {
        "bark": ([("ink", 1)] + lv("wood", 0, 1, 2) + [("glass", 1)], [2, 3, 3, 2, 0.6]),
        "end": (lv("wood", 0, 1, 2, 3), [1, 2, 2, 1]),
        "bed": (lv("stone", 0, 1, 2), [3, 4, 2]),
        "gap": (lv("ink", 0), [1]),
    },
    # bark that has burned a while (the low and dying fires' outer logs)
    "campfire_log_scorched": {
        "bark": ([("ink", 2)] + lv("wood", 0, 1, 2, 3, 4), [1, 2, 3, 3, 2, 1]),
        "end": (lv("wood", 2, 3, 4, 5), [1, 2, 2, 1]),
        "bed": (lv("stone", 1, 2, 3), [3, 4, 2]),
        "gap": (lv("ink", 0), [1]),
    },
}

LIT_STAGES: dict[str, Spec] = {
    # fresh logs, white-hot embers
    "campfire_log_lit_roaring": {
        "bark": (lv("wood", 1, 2, 3, 4, 5), [1, 2, 3, 3, 1]),
        "end": (lv("wood", 3, 4, 5, 6), [1, 2, 2, 1]),
        "bed": (lv("stone", 0, 1, 2, 3), [1, 3, 3, 1]),
        "gap": (lv("ink", 0, 1, 2), [1, 2, 1]),
        "coal": (lv("ember", 0), [1]),
        "ember": (lv("ember", 2, 3, 4, 5), [3, 3, 3, 1]),
    },
    # charring bark, red embers, ash creeping over the bed stones
    "campfire_log_lit_low": {
        "bark": ([("ink", 2)] + lv("wood", 0, 1, 2, 3), [1, 2, 3, 3, 1]),
        "end": (lv("wood", 1, 2, 3, 4), [1, 2, 2, 1]),
        "bed": ([("ink", 2), ("stone", 0), ("stone", 1), ("ash", 2), ("ash", 3)], [1, 2, 3, 2, 1]),
        "gap": (lv("ink", 0, 1), [1, 1]),
        "coal": (lv("ink", 2), [1]),
        "ember": (lv("ember", 1, 2, 3, 4), [2, 3, 3, 1]),
    },
    # charred logs; only the hottest vanilla embers survive, as dull red in grey ash
    "campfire_log_lit_dying": {
        "bark": (lv("ink", 0, 1, 2) + [("wood", 0), ("ash", 3)], [2, 3, 3, 2, 1]),
        "end": (lv("ink", 0, 1) + lv("wood", 0, 1), [1, 2, 2, 1]),
        "bed": ([("ink", 1)] + lv("ash", 1, 2, 3, 4), [1, 2, 3, 3, 2]),
        "gap": (lv("ink", 0), [1]),
        "coal": (lv("ink", 1), [1]),
        "ember": (lv("ink", 2) + lv("ash", 2) + lv("ember", 0, 1, 2), [3, 2, 2, 2, 1]),
    },
}

# fire: (rows dropped, column range kept, levels, weights). Low flames keep their pale cores, so the stage reads
# by height and redness while mean saturation stays near vanilla's.
FIRE_STAGES: dict[str, tuple[int, tuple[int, int], list[Level], list[float]]] = {
    "campfire_fire_roaring": (0, (0, 16), lv("ember", 2, 3, 4, 5), [3, 3, 2, 1]),
    "campfire_fire_low": (7, (0, 16), lv("ember", 1, 2, 3, 4), [1, 3, 4, 2]),
    "campfire_fire_dying": (11, (3, 13), lv("ember", 0, 1, 2, 3, 4), [1, 2, 1, 1, 2]),
}


# ---------------------------------------------------------------- mapping

def hex_rgb(h: str) -> tuple[int, int, int]:
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)


def base_class(p: np.ndarray) -> str:
    r, g, b = (int(v) for v in p[:3])
    s = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)[1]
    lum = 0.299 * r + 0.587 * g + 0.114 * b
    if (s >= 0.6 and r > 0x90) or lum > 0xd8:
        return "ember"
    if s >= 0.55 and r < 0x60 and r > b + 0x10:
        return "coal"
    if b >= r:
        return "stone"
    return "wood"


def classify(img: Image.Image) -> np.ndarray:
    """Class per pixel ('' for transparent), by vanilla colour and by row within each 16-row frame."""
    a = np.asarray(img.convert("RGBA"))
    out = np.full(a.shape[:2], "", dtype=object)
    for y in range(a.shape[0]):
        row = y % 16
        for x in range(a.shape[1]):
            if a[y, x, 3] == 0:
                continue
            k = base_class(a[y, x])
            if k == "wood":
                k = "end" if 4 <= row < 8 else "bark"
            elif k == "stone":
                k = "bed" if row >= 8 else "gap"
            out[y, x] = k
    return out


def by_rank(lum: np.ndarray, weights: list[float]) -> np.ndarray:
    """Level index per value: values ranked (ties kept together, one value one level), cut by weight share."""
    vals, inv, counts = np.unique(lum, return_inverse=True, return_counts=True)
    mid = (np.cumsum(counts) - counts / 2) / counts.sum()
    cuts = np.cumsum(weights) / sum(weights)
    lvl = np.minimum(np.searchsorted(cuts, mid, side="right"), len(weights) - 1)
    return lvl[inv]


def apply(img: Image.Image, spec: Spec, mask: np.ndarray | None = None) -> Image.Image:
    a = np.asarray(img.convert("RGBA")).astype(float)
    cls = classify(img)
    lum = a[..., :3] @ np.array([0.299, 0.587, 0.114])
    out = np.zeros(a.shape, np.uint8)
    for k, (levels, weights) in spec.items():
        m = (cls == k) if mask is None else (cls == k) & mask
        if not m.any():
            continue
        idx = by_rank(np.round(lum[m], 3), weights)
        cols = np.array([hex_rgb(RAMPS[r][s]) + (255,) for r, s in levels], np.uint8)
        out[m] = cols[idx]
    return Image.fromarray(out, "RGBA")


def fire(src: Image.Image, drop: int, cols: tuple[int, int], levels: list[Level], weights: list[float]) -> Image.Image:
    a = np.asarray(src.convert("RGBA"))
    h = a.shape[0]
    shifted = np.zeros_like(a)
    for f in range(h // 16):
        fr = a[f * 16:(f + 1) * 16]
        shifted[f * 16 + drop:(f + 1) * 16] = fr[:16 - drop]
    keep = shifted[..., 3] > 0
    keep[:, :cols[0]] = False
    keep[:, cols[1]:] = False
    lum = shifted[..., :3].astype(float) @ np.array([0.299, 0.587, 0.114])
    out = np.zeros_like(a)
    pal = np.array([hex_rgb(RAMPS[r][s]) + (255,) for r, s in levels], np.uint8)
    out[keep] = pal[by_rank(np.round(lum[keep], 3), weights)]
    return Image.fromarray(out, "RGBA")


def mcmeta(path: Path, data: dict) -> None:
    path.with_name(path.name + ".mcmeta").write_text(json.dumps(data, indent=2) + "\n")


def load(src: str | None) -> tuple[Image.Image, Image.Image, Image.Image]:
    names = ("campfire_log", "campfire_log_lit", "campfire_fire")
    if src:
        return tuple(Image.open(Path(src) / f"{n}.png").convert("RGBA") for n in names)  # type: ignore[return-value]
    jar = VanillaJar.find()
    return tuple(jar.texture(f"block/{n}") for n in names)  # type: ignore[return-value]


def main() -> None:
    log, lit, fire_src = load(sys.argv[1] if len(sys.argv) > 1 else None)
    for name, spec in LOG_STAGES.items():
        apply(log, spec).save(OUT / f"{name}.png")
    for name, spec in LIT_STAGES.items():
        p = OUT / f"{name}.png"
        apply(lit, spec).save(p)
        mcmeta(p, {"animation": {"interpolate": True, "frametime": 20}})
    for name, (drop, cols, levels, weights) in FIRE_STAGES.items():
        p = OUT / f"{name}.png"
        fire(fire_src, drop, cols, levels, weights).save(p)
        mcmeta(p, {"animation": {"frametime": 2}})
    print("wrote campfire stage textures to", OUT.relative_to(ROOT))


if __name__ == "__main__":
    main()
