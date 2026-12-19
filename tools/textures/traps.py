#!/usr/bin/env python3
"""The fishing traps' own art: the Fish Pot and the Box Trap (Exile Core, fishing/trap).

    uv run --with pillow --with numpy python tools/textures/traps.py [--check] [--sheet OUT.png]

Both wore stand-ins (the basket's weave with an oak-log cork and red wool; a spruce trapdoor, a stripped log and a
hay bale). Here each has its own textures, drawn by the block rules in README.md (light from the top-left, 1 px
joints in the darkest shades, clumpy three-shade faces, no gradients), and a model that reads as the thing:

- Fish Pot: a pot-bellied wicker pot, withies woven in front of one stake and behind the next, a rope-bound rim
  around a dark funnel mouth. A full pot sends its red-capped cork float up on a taut line.
- Box Trap: a slatted crate with gaps you can see through (cutout), tipped up on a prop stick when set, a heap of
  seed under it when baited, flat on the ground with the stick fallen when sprung.

The states and block shapes are the blocks' own (FishPotBlock: full; BoxTrapBlock: baited, sprung); this writes the
textures, the five block models and the two item models, and leaves the blockstates as they are. `--check` fails on
a stale file; `--sheet` renders every state with block_preview.py.
"""
from __future__ import annotations

import io
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from block_preview import view  # noqa: E402
from pixel_style import Canvas, N, clumps, streaks  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
PALETTE = json.loads((Path(__file__).resolve().parent / "palette.json").read_text())["ramps"]
RAMPS = {
    "withy": ["3a2a18", "553d22", "73552f", "8f6d3c", "aa874e", "c4a264", "dbbd82"],
    "cork": ["5a4630", "7a6040", "98794f", "b49463", "cdb07d", "e0c898"],
    "seed": ["6b5320", "8f7430", "b3963f", "d1b655", "e6d27a"],
    "bark": ["241a12", "36281b", "4a3826", "604a33", "775d42", "8f7354"],
    "wood": PALETTE["wood"], "rope": PALETTE["rope"], "paint": PALETTE["blood"],
}
YS, XS = np.mgrid[0:N, 0:N]


# ---------------------------------------------------------------- fish pot

def pot_side() -> Canvas:
    """Withies two pixels tall woven across stakes four pixels apart: a withy bulges toward the light where it
    passes in front of a stake and darkens where it bends behind one. A rope binding runs under the shoulder
    (row 9, the top of the body in the model) and the foot sits in shadow."""
    c = Canvas("withy", 3)
    band, stake = YS // 2, XS % 4 == 1
    front = (band + XS // 4) % 2 == 0
    c.set(YS % 2 == 0, 4)
    c.set(YS % 2 == 1, 3)
    c.shift(clumps(31, [0, 1], [5, 1]) == 1, -1, 2, 5)
    c.shift(stake & front, +1, 2, 6)
    c.shift((XS % 4 == 0) & ~front, -1, 1, 6)
    c.shift((XS % 4 == 2) & ~front, -1, 1, 6)
    c.set(stake & ~front, np.where(YS % 2 == 0, 2, 1))
    rope = YS == 9
    c.set(rope, np.where((XS % 3) == 0, 2, np.where((XS % 3) == 1, 5, 4)), "rope")
    c.shift(YS == 10, -1, 1, 6)
    c.shift(YS == 15, -1, 1, 6)
    return c


def pot_top() -> Canvas:
    """From above: square rings of withy around the mouth, stakes on the diagonals and the axes, a rope rim, and
    the funnel falling away into the dark."""
    c = Canvas("withy", 3)
    dx, dy = np.abs(XS - 7.5), np.abs(YS - 7.5)
    ring = np.maximum(dx, dy).astype(int)  # 0 at the centre four pixels, 7 at the edge
    lit = (YS < 8) & (dy >= dx) | (XS < 8) & (dx > dy)
    c.set(ring % 2 == 0, 4)
    c.shift(~lit, -1, 2, 6)
    c.shift(clumps(32, [0, 1], [4, 1]) == 1, -1, 2, 6)
    spoke = (dx == dy) | (dx == 0.5) & (ring > 2) & (ring % 2 == 1) | (dy == 0.5) & (ring > 2) & (ring % 2 == 1)
    c.set(spoke & (ring > 2), 1)
    c.set(ring == 2, np.where((XS + YS) % 3 == 0, 2, np.where(lit, 5, 4)), "rope")
    c.set(ring == 1, np.where(lit, 1, 2))
    c.set(ring == 0, 0)
    return c


def rope() -> Canvas:
    c = Canvas("rope", 3)
    c.set(np.ones((N, N), bool), np.array([2, 4, 5, 3])[(XS + YS) % 4])
    return c


def pot_float() -> Canvas:
    """A cork float: pitted cork with a painted red cap (the top two rows, and the top face in the model)."""
    c = Canvas("cork", 3)
    c.set(np.ones((N, N), bool), clumps(33, [2, 3, 4], [2, 5, 2]))
    c.shift(XS % 2 == 0, +1, 2, 5)
    c.set(YS < 2, np.where(XS % 2 == 0, 5, 4), "paint")
    return c


# ---------------------------------------------------------------- box trap

def trap_side() -> Canvas:
    """Three-pixel slats with a one-pixel gap you can see through, a rail above them (rows 7 and 8, the lid's
    edge in the model) and corner battens nailed over the slats."""
    c = Canvas("wood", 3)
    c.set(np.ones((N, N), bool), streaks(41, 1, [3, 4, 5], [3, 5, 2], run=(3, 7)))
    row = (YS - 9) % 4  # slats start under the rail
    c.shift((row == 0) & (YS >= 9), +1, 2, 6)
    c.shift((row == 2) & (YS >= 9), -1, 2, 6)
    c.clear((row == 3) & (YS >= 9))
    c.shift(YS == 7, +1, 2, 6)
    c.shift(YS == 8, -2, 1, 6)
    batten = (XS == 2) | (XS == 3) | (XS == 12) | (XS == 13)
    c.set(batten & (YS >= 9), np.where((XS == 2) | (XS == 12), 5, 3))
    c.alpha[batten] = 255
    nail = batten & ((XS == 3) | (XS == 12)) & ((YS == 10) | (YS == 14))
    c.set(nail, 0)
    return c


def trap_top() -> Canvas:
    """The lid from above: three slats running front to back with gaps between, two cross battens nailed over."""
    c = Canvas("wood", 3)
    c.set(np.ones((N, N), bool), streaks(42, 0, [3, 4, 5], [3, 5, 2], run=(3, 7)))
    left, right = np.isin(XS, [2, 6, 11]), np.isin(XS, [4, 9, 13])
    c.shift(left, +1, 2, 6)
    c.shift(right, -1, 2, 6)
    c.clear(np.isin(XS, [5, 10]))
    batten = np.isin(YS, [3, 4, 11, 12])
    c.set(batten, np.where(np.isin(YS, [3, 11]), 5, 3))
    c.alpha[batten] = 255
    c.set(batten & np.isin(XS, [3, 7, 8, 12]) & np.isin(YS, [4, 11]), 0)
    return c


def trap_stick() -> Canvas:
    c = Canvas("bark", 3)
    c.set(np.ones((N, N), bool), streaks(43, 0, [2, 3, 4], [2, 5, 2], run=(2, 5)))
    c.shift(XS % 2 == 0, +1, 2, 5)
    c.set(YS % 6 == 2, 1)  # nodes
    return c


def trap_bait() -> Canvas:
    c = Canvas("seed", 2)
    c.set(np.ones((N, N), bool), clumps(44, [1, 2, 3, 4], [2, 4, 3, 1], grain=0))
    return c


TEXTURES = {
    "fish_pot_side": pot_side, "fish_pot_top": pot_top, "fish_pot_rope": rope, "fish_pot_float": pot_float,
    "box_trap_side": trap_side, "box_trap_top": trap_top, "box_trap_stick": trap_stick, "box_trap_bait": trap_bait,
}


# ---------------------------------------------------------------- models

def box(frm, to, faces: dict[str, str | tuple[str, list[float]]], rotation: dict | None = None) -> dict:
    """An element. A face is a texture key, or (key, uv); without a uv the game maps it by position."""
    out = {"from": list(frm), "to": list(to), "faces": {}}
    for side, face in faces.items():
        key, uv = face if isinstance(face, tuple) else (face, None)
        out["faces"][side] = {"texture": "#" + key} | ({"uv": uv} if uv else {})
    if rotation:
        out["rotation"] = rotation
    return out


def around(key: str, top: str | None = None, bottom: str | None = None) -> dict[str, str]:
    faces = {side: key for side in ("north", "south", "west", "east")}
    return faces | ({"up": top} if top else {}) | ({"down": bottom} if bottom else {})


def model(textures: dict[str, str], elements: list[dict], cutout: bool = False) -> dict:
    out: dict = {"parent": "minecraft:block/block"}
    if cutout:
        out["render_type"] = "minecraft:cutout"
    out["textures"] = {k: f"exile_core:block/{v}" for k, v in textures.items()}
    out["elements"] = elements
    return out


def fish_pot(full: bool) -> dict:
    parts = [
        box((3, 0, 3), (13, 7, 13), around("side", "top", "top")),
        box((2, 2, 2), (14, 5, 14), around("side", "top", "top")),  # the belly
        box((4, 7, 4), (12, 9, 12), around("side", "top")),
        box((5, 9, 5), (11, 10, 11), around("rope", "top")),
    ]
    if full:
        line = ("rope", [0, 0, 1, 2])
        parts += [
            box((7.5, 10, 7.5), (8.5, 12, 8.5), {side: line for side in ("north", "south", "west", "east")}),
            box((7, 12, 7), (9, 16, 9), {**{side: ("float", [0, 0, 2, 4]) for side in ("north", "south", "west", "east")},
                                         "up": ("float", [0, 0, 2, 2]), "down": ("float", [4, 4, 6, 6])}),
        ]
    textures = {"particle": "fish_pot_side", "side": "fish_pot_side", "top": "fish_pot_top", "rope": "fish_pot_rope"}
    return model(textures | ({"float": "fish_pot_float"} if full else {}), parts)


def box_trap(baited: bool, sprung: bool) -> dict:
    """One crate (four slatted walls under a lid). Set, it is tipped up 22.5 degrees on its back edge and a prop
    stick holds the front; sprung, it sits flat and the stick lies in front of it."""
    tip = None if sprung else {"angle": 22.5, "axis": "x", "origin": [8, 0, 14]}
    wall = around("side", bottom="side")
    parts = [
        box((2, 7, 2), (14, 9, 14), around("side", "top", "top"), tip),
        box((2, 0, 2), (3, 7, 14), wall, tip),
        box((13, 0, 2), (14, 7, 14), wall, tip),
        box((3, 0, 13), (13, 7, 14), wall, tip),
        box((3, 0, 2), (13, 7, 3), wall, tip),
    ]
    if sprung:
        lying = {"north": ("stick", [0, 0, 6, 1]), "south": ("stick", [0, 1, 6, 2]), "up": ("stick", [0, 2, 6, 3]),
                 "west": ("stick", [0, 0, 1, 1]), "east": ("stick", [1, 0, 2, 1])}
        parts.append(box((4, 0, 0.5), (10, 1, 1.5), lying, {"angle": 22.5, "axis": "y", "origin": [7, 0, 1]}))
    else:
        up = {side: ("stick", [i, 0, i + 1, 5]) for i, side in enumerate(("north", "south", "west", "east"))}
        parts.append(box((7.5, 0, 3.5), (8.5, 5, 4.5), up | {"up": ("stick", [0, 0, 1, 1])}))
    if baited and not sprung:
        heap = lambda u: {**{side: ("bait", [u, 0, u + 3, 1]) for side in ("north", "south", "west", "east")},  # noqa: E731
                          "up": ("bait", [u, 4, u + 3, 7])}
        parts += [box((6.5, 0, 8), (9.5, 1, 11), heap(0)), box((7, 1, 8.5), (9, 2, 10.5), heap(5))]
    textures = {"particle": "box_trap_side", "side": "box_trap_side", "top": "box_trap_top", "stick": "box_trap_stick"}
    return model(textures | ({"bait": "box_trap_bait"} if baited and not sprung else {}), parts, cutout=True)


MODELS = {
    "fish_pot": fish_pot(False), "fish_pot_full": fish_pot(True),
    "box_trap": box_trap(False, False), "box_trap_baited": box_trap(True, False), "box_trap_sprung": box_trap(False, True),
}


# ---------------------------------------------------------------- output

def images() -> dict[str, Image.Image]:
    return {name: draw().render(RAMPS) for name, draw in TEXTURES.items()}


def outputs() -> dict[Path, bytes]:
    out: dict[Path, bytes] = {}
    for name, im in images().items():
        buf = io.BytesIO()
        im.save(buf, "PNG")
        out[ASSETS / f"textures/block/{name}.png"] = buf.getvalue()
    for name, data in MODELS.items():
        out[ASSETS / f"models/block/{name}.json"] = (json.dumps(data, indent=2) + "\n").encode()
    for name in ("fish_pot", "box_trap"):
        out[ASSETS / f"models/item/{name}.json"] = (json.dumps({"parent": f"exile_core:block/{name}"}, indent=2) + "\n").encode()
    return out


def sheet(path: str, cell: int = 300) -> None:
    faces = images()
    im = Image.new("RGBA", (cell * len(MODELS), cell * 2 + 16 * 8 + 24), (58, 62, 70, 255))
    for i, data in enumerate(MODELS.values()):
        tex = {"#" + k: faces[v.split("/")[-1]] for k, v in data["textures"].items()}
        for j, (yaw, pitch) in enumerate(((-135, 30), (30, 18))):
            im.alpha_composite(view(data, tex, yaw, pitch, px=13, size=cell), (i * cell, j * cell))
    for i, face in enumerate(faces.values()):
        im.alpha_composite(face.resize((N * 8, N * 8), Image.NEAREST), (12 + i * (N * 8 + 12), cell * 2 + 12))
    im.save(path)


def main() -> int:
    args = sys.argv[1:]
    if "--sheet" in args:
        sheet(args[args.index("--sheet") + 1])
        return 0
    stale = [p for p, data in outputs().items() if not p.exists() or p.read_bytes() != data]
    if "--check" in args:
        for p in stale:
            print(f"stale: {p.relative_to(ROOT)}")
        print("OK: traps up to date." if not stale else f"{len(stale)} stale trap files.")
        return 1 if stale else 0
    for p in stale:
        p.write_bytes(outputs()[p])
    print(f"Wrote {len(stale)} of {len(outputs())} trap files.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
