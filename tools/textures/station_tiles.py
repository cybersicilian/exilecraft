"""Small, material-specific surfaces for hand stations. Marks are drawn at their final texel size.

Run station_tiles.py, then working_blocks.py and toll_post.py. Use --check on all three for CI.
One blank-line-separated pattern per surface, with base, inlay and highlight ramps, optional
origin in the 16-pixel tile, and optional 'rim'. Dots preserve the grain. No scaling.
"""
from __future__ import annotations

import argparse
from io import BytesIO
import json
from pathlib import Path
from zlib import crc32

import numpy as np

from pixel_style import Canvas, clumps, stamp, streaks

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
RAMP = json.loads((HERE / "palette.json").read_text())["ramps"]
FOLDER = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/block/stations"
PREFIX = "exile_core:block/stations/"


def paint(header: str, rows: list[str]):
    name, body, trim, line, *options = header.split()
    w = max(map(len, rows))
    if len(rows) > 16 or w > 16 or not all(len(s) == w for s in rows):
        raise ValueError((name, [len(s) for s in rows]))
    x, y = (16 - w) // 2, (16 - len(rows)) // 2
    if options and options[0].isdigit():
        x, y = int(options.pop(0)), int(options.pop(0))
    if x < 0 or y < 0 or x + w > 16 or y + len(rows) > 16:
        raise ValueError(f"{name} outside tile")
    c = Canvas(body)
    seed = crc32(name.removesuffix("_on").encode())
    ny, nx = np.mgrid[0:16, 0:16]
    levels, weights = [2, 3, 4], [.22, .56, .22]
    base = (streaks(seed, 1, levels, weights) if body in ("wood", "leather", "rope")
            else clumps(seed, levels, weights))
    c.set(nx >= 0, base)
    if "rim" in options:
        c.set((nx == 0) | (ny == 0), 5)
        c.set((nx == 15) | (ny == 15), 1)
        c.set((nx == 1) | (ny == 1) | (nx == 14) | (ny == 14), 0)
    if "cut" in options:
        for i in (0, 1):
            c.set((nx == i) | (ny == i), 5 - 3*i)
            c.set((nx == 15-i) | (ny == 15-i), 2*i)
    if set(options) - {"rim", "cut"}:
        raise ValueError(header)
    inks = {"#": ("blackened_iron", 0), "+": ("blackened_iron", 3)}
    for mat, keys in ((body, "0123456"), (trim, "abcdefg"), (line, "ABCDEFG")):
        inks.update({ch: (mat, round(j * (len(RAMP[mat])-1) / 6)) for j, ch in enumerate(keys)})
    layout = ["." * 16 for _ in range(16)]
    for n, s in enumerate(rows):
        layout[y+n] = "." * x + s + "." * (16-x-len(s))
    for symbol, mask in stamp(layout).items():
        material, shade = inks[symbol]
        c.set(mask, shade, material)
    return name, c.render(RAMP)


def tiles():
    seen, images = set(), set()
    for definition in (HERE / "station_tiles.txt").read_text().strip().split("\n\n"):
        label, *rows = definition.splitlines()
        name, im = paint(label, rows)
        if name in seen or im.tobytes() in images:
            raise ValueError(f"duplicate station tile {name}")
        seen.add(name)
        images.add(im.tobytes())
        yield name, im


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    count = 0
    for name, im in tiles():
        buf = BytesIO()
        im.save(buf, "PNG")
        path = FOLDER / (name + ".png")
        count += 1
        if path.is_file() and path.read_bytes() == buf.getvalue():
            continue
        if args.check:
            raise SystemExit(f"stale station texture {name}")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(buf.getvalue())
    print(count, "distinct station textures")


if __name__ == "__main__":
    main()
