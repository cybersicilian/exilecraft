"""Modifier overlays for Exile Tinkers' own spear and warhammer (#798).

Run from the repo root: python3 tools/textures/tinkers_modifier_overlays.py [--check] [--sheet out.png]

Tinkers draws a modifier on a tool as an overlay sprite in the tool's modifier root
(`<root>/<modifier namespace>_<modifier>.png`). The spear and warhammer used the javelin's and sledge hammer's,
whose pixels sit on another tool's shape. These are drawn on our own parts: the shapes come from
mods/exile-tinkers/tools/part_art.py, in its (a, p) frame (a along the tool toward the tip, p across it, negative
on the lit top-left side), so one design gives the 16 px sprite and the 32 px large one.

Each modifier is one motif in the colours of what it is made from (tools/textures/palette.json ramps), placed where
that thing would sit on a real weapon, drawn by the pack's item rules (lit from the top-left, rimmed in the ramp's
dark end, never black):
- gem: a cut stone set in the socket (diamond, emerald, lapis for luck, soul crystal for soulbound);
- edge: the blade's lit edge worked in a material (quartz hone for sharpness, gold for smite, netherite cladding);
- tip: the point capped or burning (fiery, antiaquatic);
- band: a ring or wrap below the head (reinforced, silky, necrotic, ...);
- speckle: grains set into the blade face (redstone for haste, glowstone for glowing, ...);
- butt: a weight swelling the lower shaft, where the large sprite still shows it (knockback's counterweight, ...);
- vessel: a small flask or bucket slung off the shaft, empty, half or full (tank, bucketing).
"""
from __future__ import annotations

import io
import json
import os
import sys

import numpy as np
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
sys.path.insert(0, os.path.join(ROOT, "mods/exile-tinkers/tools"))
import part_art  # noqa: E402

ITEM = part_art.ITEM
with open(os.path.join(ROOT, "tools/textures/palette.json")) as f:
    RAMPS: dict[str, list[str]] = json.load(f)["ramps"]

# Where each motif goes on each tool, in part_art's (a, p) units.
ANCHORS = {
    "spear": dict(blade=part_art.spear_head, shaft=part_art.spear_handle, socket=(4.3, 0.0), band=(0.6, 1.8),
                  tip=12.0, grains=((7.0, -0.8), (9.5, 0.7), (12.0, -0.5)), butt=-9.5, vessel=(-4.0, 3.4)),
    "warhammer": dict(blade=part_art.hammer_front, shaft=part_art.hammer_handle, socket=(6.5, 0.6),
                      band=(-0.6, 0.8), tip=10.0, spike=part_art.hammer_head, grains=((5.5, -3.0), (7.5, -5.0), (6.5, -2.0)),
                      butt=-9.5, vessel=(-4.0, 3.4)),
}
# modifier -> (motif, ramp, extra): one motif and one material each, so no two read alike.
MODIFIERS: dict[str, tuple[str, str, str | None]] = {
    "diamond": ("gem", "diamond", None), "emerald": ("gem", "beryl", None), "luck": ("gem", "manasteel", None),
    "soulbound": ("gem", "fluxite", None),
    "sharpness": ("edge", "quartz", None), "smite": ("edge", "gold", None), "netherite": ("edge", "blackened_iron", None),
    "cooling": ("edge", "froststeel", None), "severing": ("edge", "utherium", None),
    "fiery": ("tip", "ember", None), "antiaquatic": ("tip", "platinum", None),
    "reinforced": ("band", "iron", None), "silky": ("band", "linen", None), "necrotic": ("band", "strange_matter", None),
    "blasting": ("band", "prometheum", None), "hydraulic": ("band", "manasteel", None), "lightspeed": ("band", "gold", None),
    "unbreakable": ("band", "carbon", None),
    "haste": ("speckle", "prometheum", None), "glowing": ("speckle", "banana", None),
    "experienced": ("speckle", "sulfuric_acid", None), "bane_of_sssss": ("speckle", "utherium", None),
    "knockback": ("butt", "stone", None), "magnetic": ("butt", "prometheum", None), "overforced": ("butt", "sulfuric_acid", None),
    "tank": ("vessel", "glass", None), "tank_partial": ("vessel", "glass", "half"), "tank_full": ("vessel", "glass", "full"),
    "bucketing": ("vessel", "iron", None), "bucketing_full": ("vessel", "iron", "full"),
}
FILL = "resonance"  # what a full flask or bucket shows: water


def rgb(hexcode: str) -> tuple[int, int, int, int]:
    return int(hexcode[0:2], 16), int(hexcode[2:4], 16), int(hexcode[4:6], 16), 255


def frame(size: int, shift: float, scale: float) -> tuple[np.ndarray, np.ndarray]:
    y, x = np.mgrid[0:size, 0:size] + 0.5
    return ((x - y) - shift * scale) / scale, (x + y - size) / scale


def mask(shape, a: np.ndarray, p: np.ndarray) -> np.ndarray:
    return np.vectorize(shape)(a, p)


def rim_of(inside: np.ndarray) -> np.ndarray:
    return inside & ~(np.roll(inside, 1, 0) & np.roll(inside, -1, 0) & np.roll(inside, 1, 1) & np.roll(inside, -1, 1))


def lit(p: np.ndarray, centre: float, n: int) -> np.ndarray:
    """Body shade by side: the lit side one step up, the dark side one down."""
    return np.where(p < centre - 0.3, n - 2, np.where(p > centre + 0.3, n - 4, n - 3))


def motif(kind: str, extra: str | None, at: dict, a: np.ndarray, p: np.ndarray, n: int) -> tuple[np.ndarray, np.ndarray]:
    """(pixels drawn, shade index 0..n-1) for one motif."""
    shade = lit(p, 0.0, n)
    if kind == "gem":
        a0, p0 = at["socket"]
        d = np.abs(a - a0) + np.abs(p - p0)
        on = d <= 1.6
        shade = np.where(rim_of(on) & (p > p0), 1, lit(p, p0, n))
        top = on & (np.abs(a - (a0 + 0.4)) + np.abs(p - (p0 - 0.6)) <= 0.6)
        return on, np.where(top, n - 1, shade)
    blade = mask(at["blade"], a, p)
    if kind == "edge":
        edge = rim_of(blade) & (p < 0.3) & (a > (5.0 if "spike" not in at else 4.0))
        return edge, np.where(np.floor(a * 1.5) % 2 == 0, n - 1, n - 3)
    if kind == "tip":
        point = mask(at.get("spike", at["blade"]), a, p) & (a >= at["tip"])
        return point, np.where(rim_of(point), 1, np.where(a > at["tip"] + 1.5, n - 1, shade))
    if kind == "speckle":
        grain = np.zeros(a.shape, bool)
        for ai, pi in at["grains"]:
            grain |= (np.abs(a - ai) <= 0.6) & (np.abs(p - pi) <= 0.6)
        return grain, np.where(p < np.round(p), n - 1, n - 2)
    if kind == "band":
        b0, b1 = at["band"]
        ring = (a >= b0) & (a <= b1) & (np.abs(p) <= 1.5)
        return ring, np.where(rim_of(ring) & (p > 0.3), 1, np.where(a > (b0 + b1) / 2, shade + 1, shade))
    if kind == "butt":
        bulb = 1.8 - np.abs(a - at["butt"]) * 0.6
        cap = (np.abs(a - at["butt"]) <= 1.6) & (np.abs(p) <= bulb)
        return cap, np.where(rim_of(cap) & (p > 0), 1, shade + 1)
    if kind == "vessel":
        a0, p0 = at["vessel"]
        body = (np.abs(a - a0) <= 1.6) & (np.abs(p - p0) <= 1.6)
        neck = (np.abs(a - (a0 + 2.0)) <= 0.6) & (np.abs(p - p0) <= 0.7)
        cord = (np.abs(a - (a0 + 2.0)) <= 0.5) & (p <= p0) & (p >= 0.0)
        on = body | neck | cord
        return on, np.where(cord & ~body & ~neck, -1, np.where(rim_of(body | neck), 1, shade))
    raise ValueError(kind)


def overlay(tool: str, name: str, size: int, shift: float, scale: float) -> Image.Image:
    kind, ramp_name, extra = MODIFIERS[name]
    ramp = RAMPS[ramp_name]
    a, p = frame(size, shift, scale)
    on, shade = motif(kind, extra, ANCHORS[tool], a, p, len(ramp))
    out = np.zeros((size, size, 4), np.uint8)
    for (yy, xx) in zip(*np.nonzero(on)):
        s = int(shade[yy, xx])
        out[yy, xx] = rgb(RAMPS["rope"][3]) if s == -1 else rgb(ramp[int(np.clip(s, 1, len(ramp) - 1))])
    if kind == "vessel" and extra:
        a0, p0 = ANCHORS[tool]["vessel"]
        level = a0 + (0.0 if extra == "half" else 1.0)
        fluid = (np.abs(a - a0) <= 1.0) & (np.abs(p - p0) <= 1.0) & (a <= level)
        water = RAMPS[FILL]
        for (yy, xx) in zip(*np.nonzero(fluid)):
            out[yy, xx] = rgb(water[2 if p[yy, xx] > p0 else 3])
    return Image.fromarray(out, "RGBA")


def outputs() -> dict[str, Image.Image]:
    """Path under textures/item (without .png) -> overlay."""
    out = {}
    for tool in ANCHORS:
        for prefix, (size, shift, scale) in part_art.SIZES.items():
            for name in MODIFIERS:
                out[f"tool/{tool}/{prefix}modifiers/tconstruct_{name}"] = overlay(tool, name, size, shift, scale)
    return out


def sheet(images: dict[str, Image.Image]) -> Image.Image:
    """Each tool with each overlay on its iron-grey parts, small at 8x, one row per tool and size."""
    base = part_art.outputs()
    rows = []
    for tool, parts in part_art.PARTS.items():
        for prefix in part_art.SIZES:
            row = []
            for name in MODIFIERS:
                im = Image.new("RGBA", (part_art.SIZES[prefix][0],) * 2)
                for n in sorted((n for n in parts if not n.endswith("_broken")), key=lambda n: n != "handle"):
                    im.alpha_composite(base[f"tool/{tool}/{prefix}{n}"])
                im.alpha_composite(images[f"tool/{tool}/{prefix}modifiers/tconstruct_{name}"])
                row.append(im.resize((128, 128), Image.NEAREST))
            rows.append(row)
    o = Image.new("RGBA", (len(MODIFIERS) * 136, len(rows) * 136), (52, 52, 60, 255))
    for r, row in enumerate(rows):
        for i, t in enumerate(row):
            o.alpha_composite(t, (i * 136, r * 136))
    return o


def main(argv: list[str]) -> int:
    imgs, stale = outputs(), []
    for rel, img in imgs.items():
        path = os.path.join(ITEM, rel + ".png")
        buf = io.BytesIO()
        img.save(buf, "PNG")
        if "--check" in argv:
            if not os.path.exists(path) or open(path, "rb").read() != buf.getvalue():
                stale.append(rel)
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        open(path, "wb").write(buf.getvalue())
    if "--sheet" in argv:
        sheet(imgs).save(argv[argv.index("--sheet") + 1])
    if stale:
        print(f"{len(stale)} stale, e.g. {stale[0]}")
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
