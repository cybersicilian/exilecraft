#!/usr/bin/env python3
"""Exile Core's energy wires: the strand and socket textures (#1230).

    python3 tools/textures/wire_conduits.py [--check]

The wire tile's model (mods/exile-core/.../wiring/client/WireBundleModel) maps each strand face with vanilla's default
UVs, the texture projected onto the block face, so a 3 px strand shows a 3 px window of its 16x16 texture wherever it
runs. The strand textures are therefore all-over patterns: the colour's insulation with a spiral wrap climbing one
column per row. The socket, where an arm meets a block, is riveted metal in 4 px cells, its metal by the side's mode
(#1301): brass both ways, copper giving energy in, steel taking it out. The items (coils, binders,
facades) are drawn by item_drafts.py and layered_drafts.py. Shades follow pixel_style's rules (a handful
per material, light from the top left, no gradients, no dithering). Writes into
mods/exile-core/src/main/resources/assets/exile_core/textures/block/wire.
"""
import io
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TEX = os.path.join(ROOT, "mods/exile-core/src/main/resources/assets/exile_core/textures")

# Five shades per material, darkest first.
RAMPS = {
    "red": ["4a0f0f", "7a1a17", "a8281f", "cf3f2c", "e86a4f"],
    "blue": ["0f1f4a", "1a3378", "244ca8", "3a6fd0", "6a9ae8"],
    "green": ["10380f", "1d5e1a", "2c8424", "45a83a", "76cc62"],
    "yellow": ["4a3a08", "7d620f", "b08c16", "d9b32a", "f0d65c"],
}
SHEATH = ["141416", "232326", "323236", "45454a", "5a5a60"]
BRASS = ["3e2b10", "6e5020", "9c742c", "c39a46", "e0c072"]
COPPER = ["3d1d0e", "6b3418", "8e4a22", "c87538", "e39a5a"]   # palette.json copper
STEEL = ["1f2228", "30343c", "454b55", "7d8592", "a3abb6"]    # palette.json steel


def rgb(h: str) -> tuple[int, int, int, int]:
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255


def canvas() -> tuple[Image.Image, object]:
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    return im, im.load()


def strand(colour: str) -> Image.Image:
    ramp = RAMPS[colour]
    im, px = canvas()
    for y in range(16):
        for x in range(16):
            band = (x + y) % 5
            px[x, y] = rgb(ramp[3] if band == 0 else ramp[1] if band == 1 else ramp[2])
    return im


def socket(ramp: list[str]) -> Image.Image:
    im, px = canvas()
    for y in range(16):
        for x in range(16):
            cx, cy = x % 4, y % 4
            shade = 0 if cx == 3 or cy == 3 else 4 if cx == 0 or cy == 0 else 3
            px[x, y] = rgb(ramp[shade])
            if cx == 1 and cy == 1:
                px[x, y] = rgb(ramp[1])
    return im


def textures() -> dict[str, Image.Image]:
    out = {f"block/wire/{c}.png": strand(c) for c in RAMPS}
    out["block/wire/socket.png"] = socket(BRASS)
    out["block/wire/socket_insert.png"] = socket(COPPER)
    out["block/wire/socket_extract.png"] = socket(STEEL)
    return out


def png(im: Image.Image) -> bytes:
    buf = io.BytesIO()
    im.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def main(argv: list[str]) -> int:
    stale = []
    for rel, im in textures().items():
        path = os.path.join(TEX, rel)
        data = png(im)
        old = open(path, "rb").read() if os.path.exists(path) else None
        if old == data:
            continue
        if "--check" in argv:
            stale.append(path)
        else:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            open(path, "wb").write(data)
    for path in stale:
        print("stale:", os.path.relpath(path, ROOT))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
