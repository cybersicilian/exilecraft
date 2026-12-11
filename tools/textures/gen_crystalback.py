#!/usr/bin/env python3
"""Draw the crystalback's PLACEHOLDER skins (#1514), 32 x 32, on CrystalbackRenderer's box layout:

  textures/entity/crystalback.png          the pale shrew: fur, a pinker snout, legs and tail
  textures/entity/crystalback_crystal.png  the crystal spikes in greys, tinted the gem's colour by the renderer

Pure Python (no Pillow). Usage: python3 tools/textures/gen_crystalback.py. The real skin comes with the remodel draft
(tools/textures/creature_drafts/briefs.py, "crystalback").
"""
import struct
import zlib
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "mods/exile-wilderness/src/main/resources/assets/exile_wilderness/textures/entity"
W = H = 32


def png(path, px):
    raw = b"".join(b"\0" + bytes(c for p in px[y * W:(y + 1) * W] for c in p) for y in range(H))
    chunk = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", W, H, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def fill(px, x0, y0, w, h, colour):
    """Paints a box's UV rectangle; a dither of one shade darker every other pixel keeps it from looking flat."""
    r, g, b = colour
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            d = 12 if (x * 7 + y * 3) % 5 == 0 else 0
            px[y * W + x] = (max(r - d, 0), max(g - d, 0), max(b - d, 0), 255)


def box(px, u, v, w, h, d, colour):
    """A ModelPart box's whole UV net: (d + w + d + w) wide, (d + h) tall, at (u, v)."""
    fill(px, u, v, 2 * (w + d), d + h, colour)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    fur, belly, pink = (205, 198, 188), (230, 224, 214), (214, 150, 150)
    body = [(0, 0, 0, 0)] * (W * H)
    box(body, 0, 0, 4, 3, 6, fur)
    fill(body, 6, 0, 4, 6, belly)          # the underside face
    box(body, 20, 0, 1, 2, 1, pink)        # legs
    box(body, 0, 9, 3, 3, 3, fur)          # head
    fill(body, 3, 13, 1, 1, (30, 25, 30))  # eyes, one on each side
    fill(body, 7, 13, 1, 1, (30, 25, 30))
    box(body, 12, 9, 1, 1, 2, pink)        # snout
    box(body, 0, 15, 1, 1, 4, pink)        # tail
    png(OUT / "crystalback.png", body)

    crystal = [(0, 0, 0, 0)] * (W * H)
    for u, v, w, h, d in ((0, 20, 2, 5, 2), (8, 20, 2, 3, 2), (14, 20, 2, 4, 2)):
        for y in range(v, v + d + h):
            for x in range(u, u + 2 * (w + d)):
                shade = 255 if (x + y) % 4 == 0 else 200 if (x - u) % 2 == 0 else 165   # facets catch light
                crystal[y * W + x] = (shade, shade, shade, 220)
    png(OUT / "crystalback_crystal.png", crystal)


if __name__ == "__main__":
    main()
