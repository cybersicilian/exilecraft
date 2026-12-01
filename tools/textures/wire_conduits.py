#!/usr/bin/env python3
"""Exile Core's energy wires and facades: the strand and socket textures, and the item art (#1230).

    python3 tools/textures/wire_conduits.py [--check]

The wire tile's model (mods/exile-core/.../wiring/client/WireBundleModel) maps each strand face with vanilla's default
UVs, the texture projected onto the block face, so a 3 px strand shows a 3 px window of its 16x16 texture wherever it
runs. The strand textures are therefore all-over patterns: the colour's insulation with a spiral wrap climbing one
column per row. The socket, where an arm meets a block, is riveted metal in 4 px cells, its metal by the side's mode
(#1301): brass both ways, copper giving energy in, steel taking it out. Item art: a coil of each
colour, the binder composite (a clump of gravel, sand and clay) and the fired binder, and the four facades (a binder
panel; glass in the transparent ones; obsidian rims on the hardened ones). Shades follow pixel_style's rules (a handful
per material, light from the top left, no gradients, no dithering). Writes into
mods/exile-core/src/main/resources/assets/exile_core/textures/{block/wire,item}.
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
BINDER = ["4a4038", "6b5e52", "8a7b6c", "a89887", "c4b6a4"]
FIRED = ["5a2e1c", "84452a", "a85f3a", "c77d52", "dea078"]
OBSIDIAN = ["0c0814", "1a1226", "2a1e3c", "3d2c56", "5a4478"]
GLASS = ["9fc3d6", "c8e2ee", "e8f6fb"]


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


def coil(colour: str) -> Image.Image:
    """A coil of wire: three loops seen from the front, the free end trailing to the bottom right."""
    ramp = RAMPS[colour]
    im, px = canvas()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7) ** 2) ** 0.5
            if 3.2 <= d <= 6.6:
                ring = int(d - 3.2)  # 0..3: three turns, one pixel of shadow between
                lit = x + y < 15
                px[x, y] = rgb(ramp[1] if ring == 1 else ramp[4 if lit else 3] if ring == 0 else ramp[3 if lit else 2])
            elif 6.6 < d <= 7.4:
                px[x, y] = rgb(SHEATH[1])
    for i in range(4):  # the free end
        px[11 + i, 12 + i // 2] = rgb(ramp[3])
        px[11 + i, 13 + i // 2] = rgb(SHEATH[1])
    px[15, 13] = rgb(BRASS[4])
    return im


def lump(ramp: list[str], speckle: list[str] | None) -> Image.Image:
    """A rounded lump lit from the top left; specks of other stuff pressed into it."""
    im, px = canvas()
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) / 6.5) ** 2 + ((y - 8.5) / 5.5) ** 2
            if d > 1:
                continue
            edge = d > 0.75
            lit = (x - 7.5) + (y - 8.5) < -2
            px[x, y] = rgb(ramp[0] if edge and not lit else ramp[4] if lit and not edge else ramp[3] if lit else ramp[2])
            if speckle and (x * 7 + y * 11) % 13 == 0 and not edge:
                px[x, y] = rgb(speckle[(x + y) % len(speckle)])
    return im


def facade(transparent: bool, hardened: bool) -> Image.Image:
    rim = OBSIDIAN if hardened else BINDER
    im, px = canvas()
    for y in range(1, 15):
        for x in range(1, 15):
            edge = min(x - 1, y - 1, 14 - x, 14 - y)
            if edge == 0:
                h = rim[0]
            elif edge == 1:
                h = rim[4] if x == 2 or y == 2 else rim[1]
            elif transparent:
                h = GLASS[2] if x - y in (0, 1) and 4 <= x <= 9 else GLASS[1] if (x + y) % 7 else GLASS[0]
            else:
                h = rim[3] if (x + 2 * y) % 9 else rim[2]
            px[x, y] = rgb(h)
    if hardened:
        for cx, cy in ((3, 3), (12, 3), (3, 12), (12, 12)):
            px[cx, cy] = rgb(BRASS[4])
    return im


def textures() -> dict[str, Image.Image]:
    out = {f"block/wire/{c}.png": strand(c) for c in RAMPS}
    out["block/wire/socket.png"] = socket(BRASS)
    out["block/wire/socket_insert.png"] = socket(COPPER)
    out["block/wire/socket_extract.png"] = socket(STEEL)
    out.update({f"item/{c}_wire.png": coil(c) for c in RAMPS})
    out["item/conduit_binder_composite.png"] = lump(BINDER, ["c4b6a4", "3a3632", "b08c5a"])
    out["item/conduit_binder.png"] = lump(FIRED, None)
    out["item/conduit_facade.png"] = facade(False, False)
    out["item/transparent_conduit_facade.png"] = facade(True, False)
    out["item/hardened_conduit_facade.png"] = facade(False, True)
    out["item/transparent_hardened_conduit_facade.png"] = facade(True, True)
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
