"""The Ledger's room art (docs/houses.md): the 16x16 icons for a room's quality, aesthetics, size and walls
(ledger/stat/<id>) and the 8x8 surveyor's symbols its Home page draws furniture with (ledger/plan/<id>).

    python3 tools/textures/room_icons.py                  # write the sprites
    python3 tools/textures/room_icons.py --check          # exit 1 if any is stale
    python3 tools/textures/room_icons.py --sheet out.png  # every sprite at 8x on parchment

The icons follow modifier_icons.py's rules. A symbol is ink on the plan's paper, seen from above, one tint per material.
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from modifier_icons import RAMPS, ROOT, draw, png  # noqa: E402
from modifier_icons_art import LETTERS  # noqa: E402

OUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/sprites/ledger"
INK = (0x3A, 0x2A, 0x1A, 255)

ICONS = {
    # Quality: a chair. Aesthetics: a picture in a gilt frame.
    "stat/quality": """
ww..........
wW..........
wW..........
wW..........
wWxxxxxxx...
wwxXXxxxx...
wwwwwwwwww..
ww......ww..
ww......ww..
ww......ww..
ww......ww..
""",
    "stat/aesthetics": """
gggggggggggg
gGuuuuuuuuGg
guuuuuueeuug
guuuuuueeuug
guuuuuuuuuug
gfuuuuufffug
gfffuuffffFg
gfFffffffffg
gGffffffffGg
gggggggggggg
""",
    # Size: a brass square rule. Walls: laid brick.
    "stat/room_size": """
bbb.........
bB..........
bbb.........
bB..........
bbb.........
bB..........
bbb.........
bB..........
bbbbbbbbbbbb
bbBbBbBbBbBb
""",
    "stat/room_walls": """
zzzzz.zzzzz
zZzzz.zZzzz
...........
zz.zzzzz.zz
zz.zZzzz.zz
...........
zzzzz.zzzzz
zZzzz.zZzzz
""",
}

# '#' is ink; a letter is its ramp's middle shade, a capital its light one.
PLAN = {
    "bed": """
.######.
.#nnnn#.
.#nnnn#.
.######.
.#xxxx#.
.#xxxx#.
.#xxxx#.
.######.
""",
    "seat": """
........
.######.
........
..####..
..#xx#..
..#xx#..
..####..
........
""",
    "table": """
........
.######.
.#wwww#.
.#wWWw#.
.#wWWw#.
.#wwww#.
.######.
........
""",
    "counter": """
........
########
#tttttt#
#tttttt#
#tTTttt#
########
........
........
""",
    "stove": """
.######.
.#tttt#.
.#ettE#.
.#tttt#.
.#Ette#.
.#tttt#.
.######.
........
""",
    "sink": """
.######.
.#tttt#.
.#trrt#.
.#rRRr#.
.#trrt#.
.#tttt#.
.######.
........
""",
    "storage": """
.######.
.##ww##.
.#w##w#.
.#w##w#.
.##ww##.
.######.
........
........
""",
    "shelf": """
........
########
#xuufxg#
#xuufxg#
#xuufxg#
########
........
........
""",
    "desk": """
........
########
#wwnnww#
#wwnnww#
#wwwwww#
########
#.#..#.#
........
""",
    "workbench": """
.######.
.#wwww#.
.#iiii#.
.#wwiw#.
.#wwiw#.
.#wwww#.
.######.
........
""",
    "lamp": """
........
...#....
.#.E.#..
..EeE...
.EeeeE..
..EeE...
.#.E.#..
...#....
""",
    "pot": """
........
..####..
.#kkkk#.
##krrk##
.#krrk#.
.#kkkk#.
..####..
........
""",
    "plant": """
...f.f..
.ffFff..
.fFfffF.
..ffFf..
..####..
..#zz#..
...##...
........
""",
    "picture": """
........
########
#uuuueu#
#uufuuu#
#ffffff#
########
........
........
""",
    "rug": """
x.x.x.x.
xxxxxxx.
xXgXgXx.
xgXgXgx.
xXgXgXx.
xxxxxxx.
x.x.x.x.
........
""",
    "banner": """
########
.xx.uu..
.xx.uu..
.xx.uu..
..x..u..
........
........
........
""",
    "trophy": """
#......#
#.#..#.#
.##..##.
..#nn#..
..#nn#..
...##...
........
........
""",
    "decor": """
..####..
...##...
..#gg#..
.#gGgg#.
.#gggg#.
..#gg#..
..####..
........
""",
    "grave": """
...##...
...##...
.######.
...##...
...##...
...##...
..####..
........
""",
    "toilet": """
.######.
.#nnnn#.
..####..
.#nnnn#.
.#nrrn#.
.#nnnn#.
..####..
........
""",
    "piece": """
........
........
..####..
..#ww#..
..#ww#..
..####..
........
........
""",
}


def symbol(art: str) -> Image.Image:
    im = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    rows = art.strip("\n").split("\n")
    assert len(rows) == 8 and all(len(r) == 8 for r in rows), art
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "#":
                im.putpixel((x, y), INK)
                continue
            ramp = RAMPS[LETTERS[ch.lower()]]
            hexa = ramp[-2] if ch.isupper() else ramp[len(ramp) // 2 + 1]
            im.putpixel((x, y), tuple(int(hexa[i:i + 2], 16) for i in (0, 2, 4)) + (255,))
    return im


def images() -> dict[str, Image.Image]:
    return {k: draw(v) for k, v in ICONS.items()} | {f"plan/{k}": symbol(v) for k, v in PLAN.items()}


def sheet(path: str) -> None:
    ims = list(images().values())
    im = Image.new("RGBA", (12 * 72, (len(ims) + 11) // 12 * 136), (0xEA, 0xDC, 0xB8, 255))
    for i, s in enumerate(ims):
        big = s.resize((s.width * 8 if s.width == 8 else 64, s.height * 8 if s.height == 8 else 64), Image.NEAREST)
        im.alpha_composite(big, (i % 12 * 72 + 4, i // 12 * 136 + 4))
        im.alpha_composite(s, (i % 12 * 72 + 4, i // 12 * 136 + 80))
    im.save(path)


def main(args: list[str]) -> int:
    if args[:1] == ["--sheet"]:
        sheet(args[1])
        return 0
    out = {OUT / f"{k}.png": png(im) for k, im in images().items()}
    if "--check" not in args:
        for p, b in out.items():
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_bytes(b)
    stale = [p for p, b in out.items() if not p.exists() or p.read_bytes() != b]
    print("\n".join(f"{p.relative_to(ROOT)}: stale" for p in stale) or f"{len(out)} room sprites")
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
