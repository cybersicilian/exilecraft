"""The Slag Regent's slag (#2086): the thin layer its globs and organ jets leave on the floor, in four looks as it cools.

    python3 tools/textures/regent_slag.py            # write the textures, models and blockstate
    python3 tools/textures/regent_slag.py --check    # exit 1 if any output is stale

One crust of wrapping Voronoi plates (pixel_style.cells) cools over all four, so the looks read as one patch setting:
- regent_slag_molten: a white-hot to orange flow with a few dark flakes riding on it;
- regent_slag_cooling: the plates grown out of the flow, molten channels between them;
- regent_slag_setting: whole plates, molten only in their 1 px seams;
- regent_slag_crust: black slag crust, its seams gone dark (it glows no more and harms nobody).
The three hot looks have a glow overlay (only the molten texels, two frames that shimmer) drawn full bright by a second
model element with neoforge_data light 15, as the forge stones' glow is (build_families.py). Ramps: palette.json's
slag and ember. Java: exile_frontier boss/RegentSlagBlock (the block, its age 0-3) and boss/RegentSlag (laying it).
"""
from __future__ import annotations

import io
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
from pixel_style import N, Canvas, bevel, cells, clumps  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
ASSETS = os.path.join(ROOT, "mods/exile-frontier/src/main/resources/assets/exile_frontier")
RAMPS = json.load(open(os.path.join(os.path.dirname(__file__), "palette.json")))["ramps"]
SEED = 2086
LOOKS = ["regent_slag_molten", "regent_slag_cooling", "regent_slag_setting", "regent_slag_crust"]
# How far in from a plate's seam the crust has grown over the flow, per look (99: the plate is whole).
GROWN = [3, 2, 1, 0]


def seam_distance(border: np.ndarray) -> np.ndarray:
    """Each texel's steps (4-way, wrapping) to the nearest plate seam."""
    d = np.where(border, 0, 99)
    for _ in range(N):
        near = np.minimum.reduce([np.roll(d, s, a) for s in (1, -1) for a in (0, 1)]) + 1
        nd = np.minimum(d, near)
        if (nd == d).all():
            break
        d = nd
    return d


def look(stage: int, frame: int = 0) -> tuple[Canvas, np.ndarray]:
    """One look's canvas and its molten mask."""
    label, border = cells(SEED, 5)
    dist = seam_distance(border)
    crust = (dist >= GROWN[stage]) & ~border if stage < 3 else np.ones((N, N), bool)
    molten = ~crust
    c = Canvas("slag", 3)
    # The crust: clumpy slag, each plate lit from the top-left; the seams a dark joint once it has all set.
    c.set(crust, clumps(SEED + 1, [2, 3, 4], [3, 5, 2], grain=1.0), "slag")
    if stage == 3:
        c.set(border, 0, "slag")
        bevel(c, np.where(border, 0, label), top=+1, left=+1, bottom=-1, right=0, lo=1, hi=5)
    elif stage >= 1:
        plates = np.where(molten, 0, label)
        bevel(c, plates, top=+1, left=+1, bottom=-1, right=0, lo=1, hi=5)
    # The flow: clumpy ember, hottest where it runs widest; a frame's shimmer moves the clumps.
    hot = {0: [2, 3, 4, 5], 1: [1, 2, 3, 4], 2: [1, 2, 3]}.get(stage)
    if hot:
        weights = {0: [3, 4, 3, 1], 1: [2, 4, 3, 1], 2: [3, 4, 2]}[stage]
        flow = clumps(SEED + 10 + frame, hot, weights, grain=2.0)
        c.set(molten, flow, "ember")
        if stage == 2:
            c.set(molten & (dist > 0), 1, "ember")  # what is left of a channel is already dulling
    return c, molten


def png(img) -> bytes:
    buf = io.BytesIO()
    img.save(buf, "PNG")
    return buf.getvalue()


def outputs() -> dict[str, bytes]:
    from PIL import Image

    out: dict[str, bytes] = {}
    tex = os.path.join(ASSETS, "textures/block")
    models = os.path.join(ASSETS, "models/block")
    variants = {}
    for stage, name in enumerate(LOOKS):
        c, molten = look(stage)
        out[os.path.join(tex, name + ".png")] = png(c.render(RAMPS))
        elements = [element("#all", glow=False)]
        textures = {"particle": f"exile_frontier:block/{name}", "all": f"exile_frontier:block/{name}"}
        if stage < 3:
            strip = Image.new("RGBA", (N, N * 2))
            for frame in range(2):
                g, m = look(stage, frame)
                g.clear(~m)
                strip.paste(g.render(RAMPS), (0, N * frame))
            out[os.path.join(tex, name + "_glow.png")] = png(strip)
            out[os.path.join(tex, name + "_glow.png.mcmeta")] = (json.dumps(
                {"animation": {"frametime": 10, "interpolate": True}}, indent=2) + "\n").encode()
            textures["glow"] = f"exile_frontier:block/{name}_glow"
            elements.append(element("#glow", glow=True))
        model = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "textures": textures,
                 "elements": elements}
        out[os.path.join(models, name + ".json")] = (json.dumps(model, indent=2) + "\n").encode()
        variants[f"age={stage}"] = [{"model": f"exile_frontier:block/{name}", "y": y} for y in (0, 90, 180, 270)]
    out[os.path.join(ASSETS, "blockstates/regent_slag.json")] = (json.dumps({"variants": variants}, indent=2) + "\n").encode()
    return out


def element(texture: str, glow: bool) -> dict:
    """The layer, a pixel thick on the floor (a carpet's box); the glow's copy lit full bright."""
    side = {"uv": [0, 15, 16, 16], "texture": texture}
    faces = {"up": {"uv": [0, 0, 16, 16], "texture": texture},
             "down": {"uv": [0, 0, 16, 16], "texture": texture, "cullface": "down"},
             "north": side, "south": side, "east": side, "west": side}
    el = {"from": [0, 0, 0], "to": [16, 1, 16], "faces": faces}
    if glow:
        el["shade"] = False
        el["neoforge_data"] = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}
    return el


def main() -> int:
    check = "--check" in sys.argv
    stale = []
    for path, data in outputs().items():
        old = open(path, "rb").read() if os.path.exists(path) else None
        if old == data:
            continue
        stale.append(path)
        if not check:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            open(path, "wb").write(data)
    for p in stale:
        print(("stale: " if check else "wrote: ") + os.path.relpath(p, ROOT))
    return 1 if check and stale else 0


if __name__ == "__main__":
    sys.exit(main())
