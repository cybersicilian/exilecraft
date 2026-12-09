"""The empty-slot pictures of the vanity places beside the armour (face, neck, waist, hands): outlines in the ink of the
cape's (exile_core:item/empty_slot_cape), as vanilla draws its empty armour slots.

    python3 tools/gui/vanity_slot_icons.py          # write them
    python3 tools/gui/vanity_slot_icons.py --check  # exit 1 if any differs
"""
from __future__ import annotations

import io
import sys
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core/textures/item"
INK = (84, 69, 47, 255)

ICONS = {
    "face": [  # a mask with two eyes
        "................",
        "................",
        "................",
        "................",
        "..############..",
        ".#............#.",
        "#..####..####..#",
        "#.#....##....#.#",
        "#..####..####..#",
        "#..............#",
        ".#.....##.....#.",
        "..#####..#####..",
        "................",
        "................",
        "................",
        "................",
    ],
    "neck": [  # a pendant on a cord
        "................",
        ".#............#.",
        ".#............#.",
        "..#..........#..",
        "..#..........#..",
        "...#........#...",
        "....#......#....",
        ".....##..##.....",
        ".......##.......",
        "......####......",
        ".....#....#.....",
        ".....#....#.....",
        "......####......",
        "................",
        "................",
        "................",
    ],
    "waist": [  # a belt and its buckle
        "................",
        "................",
        "................",
        "................",
        "................",
        ".....######.....",
        "######....######",
        "#....#.##.#....#",
        "#....#.##.#....#",
        "######....######",
        ".....######.....",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "hands": [  # a glove
        "................",
        "......#.#.#.....",
        ".....#.#.#.#....",
        ".....#.#.#.#....",
        ".##..#.#.#.#....",
        "#..#.#.#.#.#....",
        "#...##.....#....",
        ".#.........#....",
        "..#........#....",
        "...#.......#....",
        "....#......#....",
        "....########....",
        "....#......#....",
        "....########....",
        "................",
        "................",
    ],
}


def icon(rows: list[str]) -> bytes:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == 16, row
        for x, c in enumerate(row):
            if c == "#":
                img.putpixel((x, y), INK)
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def main() -> int:
    stale = []
    for name, rows in ICONS.items():
        path, data = OUT / f"empty_slot_{name}.png", icon(rows)
        if not path.exists() or path.read_bytes() != data:
            stale.append(path)
            if "--check" not in sys.argv:
                path.write_bytes(data)
    if "--check" in sys.argv:
        for p in stale:
            print(f"stale: {p}")
        return 1 if stale else 0
    print(f"{len(ICONS)} icons, {len(stale)} written")
    return 0


if __name__ == "__main__":
    sys.exit(main())
