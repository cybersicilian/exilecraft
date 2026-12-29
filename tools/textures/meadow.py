"""Seasonal flowers and meadow cutouts. Render with meadow.py, verify with meadow.py --check.

Each line of a drawing is one row, anchored to the ground. A flower's bud and seed
head share its feet so the stalk stays in place as the season turns. Art is sized
against the open flower on the two intersecting planes of the block/cross model.
"""
from __future__ import annotations

import argparse
from collections.abc import Iterator
from pathlib import Path

from PIL import Image

from sprite_kit import ascii_canvas

RESOURCES = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources"
BLOOM = RESOURCES / "assets/exile_core/textures/block/bloom"
MEADOW = RESOURCES / "resourcepacks/mod_look/assets/bloomingnature/textures/block"

# 0..4 foliage, abc dry husk, xyz the species colour (dark to light).
GREEN = "275926 35782a 4a932d 64aa37 8fc44f"
SAGE = "365e36 44793d 568f48 71a952 97bf65"
FADING = "395d2a 527331 738f38 92a845 b6bf60"
HUSK = "855329 b98138 e5b559"
IVORY = "a2b9ab d5e5d8 f9f6e1"
GOLD = "ca701a f1a124 ffdb48"

# Species -> leaf ramp, petals, ripe fruit, bud, seed head, common lower stem.
FLOWERS = {
    "poppy": (
        "205124 2b702a 408d30 5ba43b 87bc4b", "ad2920 dc3931 f75e40", "736038 a49350 ccc175",
        """
        .......332
        ......2..431
        ......2..2zy
        .......2..1x
        """, """
        ......c.b.c
        .......bab
        ......zyyx
        ......2yx1
        .......11
        """, """
        .......2
        .......2..3
        ....32.1.32
        .....21121
        .......01
        """),
    "oxeye_daisy": (
        GREEN, IVORY, "92622f bf8c3f edc670",
        """
        .......zy
        ......4yy2
        .......21
        ........2
        """, """
        .......zz
        ......zyyx
        ......1aa1
        ........2
        """, """
        ........2
        ........2..3
        ......3.1.32
        ......2121
        .......11
        ......21
        .......1
        """),
    "dandelion": (
        GREEN, GOLD, "bca678 e1d3af f8f5de",
        """
        .......zy
        ......3yy2
        .......21
        .......2
        """, """
        .......zz
        ......zyyz
        ......zbxz
        ......yyzy
        .......21
        .......2
        """, """
        ....3..2..43
        ....32.1.32
        .....21221
        .......01
        """),
    "allium": (
        GREEN, "8c51b3 b875df d9a9f4", "906837 c39751 f1d690",
        """
        .......z
        ......zyy
        ......3yx
        .......21
        """, """
        ......z.z
        .....z.y.y
        ......yby
        .....y.axz
        .......1
        """, """
        .......3
        .......2
        .......2
        .......2
        .......2
        .......1
        .......1.3
        ......21.2
        .......01
        """),
    "blue_orchid": (
        SAGE, "1586be 2db9eb 73ddfa", "997039 ba9a4a e1c96d",
        """
        ...........zy
        ......zy..32x
        ......12x3
        ...zy...22
        ...x22..1
        ......22
        """, """
        ..........32
        ......32.2.x
        ......zy.2.y
        ....32.x2
        ....zy..1
        .....x.2
        """, """
        .......2
        .......1..32
        ....3211.21
        ......112
        .......0
        """),
    "azure_bluet": (
        GREEN, IVORY, "96672f b98f49 deb870",
        """
        ......zy
        ......32..z
        ...zy..2.32
        ....2..22
        .....21..zy
        ......2231
        """, """
        ......zc
        ......a..c.y
        ...cy..2..b
        ....a..2.1
        .....11.2.c
        ......221b
        """, """
        .....3.2
        ......212
        .......1
        """),
    "cornflower": (
        SAGE, "3b4ab2 506fe0 849ef7", "976039 c78941 f3c45e",
        """
        ......z.y
        ......zyx
        ......32x
        .......11
        """, """
        .....z.y.z
        ......zyy
        ......byx
        .......a1
        """, """
        .......2
        .......2..3
        ....3..2.2
        .....2.12
        ......11
        .......1
        .......1
        """),
    "lily_of_the_valley": (
        "376923 48862c 5ca535 76b943 9dd565", "a4c878 cfea9e eff6d6", "9b3520 e14d25 f88d32",
        """
        ......332
        .....2.2.2
        .....zyz.2
        .......y.1
        ......zy.1
        ........2
        """, """
        ......332
        .....2.2.2
        ....zy.yx2
        .....x...1
        .......zy1
        .......yx2
        """, """
        ....3...2...3
        ....43..2..32
        ....332.1.321
        .....3211321
        ......21021
        ........0
        """),
}

# Four cup profiles and four leaf poses. A seam of petal remains by the
# ripening capsule to distinguish tulips once the large petals are gone.
TULIPS = {
    "red": ("af2523 e43c34 fa6350", ".......z ......zyx ......3yx .......21",
            "....3..2 ....43.2 ....3212..3 .....211.32 ......1121 ......101 .......0"),
    "orange": ("c6641d ec8c21 ffc041", "........z .......zy ......3yx ......211",
               ".......2..3 .......2.32 ....3..1232 ....32.122 .....2111 ......201 .......0"),
    "white": (IVORY, ".......z .......yz ......3yy .......12",
              "....4..2 ....32.2 .....322...3 .....221..32 ......11.32 ......1021 .......0"),
    "pink": ("c778a6 ec9dcc f6cce6", "......z ......zy ......3yx .......21",
             ".......2...4 ....3..2..32 ....32.2.321 .....322121 .....21121 ......101 .......0"),
}


def cutout(rows: list[str], foliage: str, accent: str = GOLD) -> Image.Image:
    colours = dict(zip("01234abcxyz", (foliage + " " + HUSK + " " + accent).split(), strict=True))
    if len(rows) > 16 or any(len(row) > 16 or set(row) - colours.keys() - {"."} for row in rows):
        raise ValueError(rows)
    art = [row.ljust(16, ".") for row in [""] * (16 - len(rows)) + rows]
    legend = {key: ("plant", i) for i, key in enumerate(colours)}
    return ascii_canvas(art, legend).render({"plant": list(colours.values())})


def flowers() -> Iterator[tuple[str, Image.Image]]:
    for name, (leaf, petal, fruit, bud, seed, stem) in FLOWERS.items():
        yield name + "_bud", cutout(bud.split() + stem.split(), leaf, petal)
        yield name + "_seed", cutout(seed.split() + stem.split(), FADING, fruit)
    for colour, (petal, bud, stem) in TULIPS.items():
        yield colour + "_tulip_bud", cutout(bud.split() + stem.split(), GREEN, petal)
        pod = "......c.b ......cba ......cb1 ......y21 .......2"
        yield colour + "_tulip_seed", cutout(pod.split() + stem.split(), FADING, petal)


# Arching, separate sprays leave sky and grass visible through the cross.
GOLDENROD = """
..........z
........z.zy
.......zyyx
....z...x3
...zy.z.2...z
....xyy32.zyy
.....3x2.zy.x
.......232
....4..2..34
.....321.32
......212
.......1..3
....43.1.32
.....2112
......101
"""

# Monochrome for tinted_cross. Recombine tufts by their ground anchor.
# Even the darkest blades catch some light at the tip.
GRASS = "505050 686868 808080 999999 b1b1b1"
TUFTS = {
    "fan": """
        ....4
        ...3
        4..3
        .3.2
        .3.2..3
        .2.2.3
        .231.2
        ..22.2
        3.12.1
        .21121
        .1211
        ..1101
        ..0101
    """,
    "curl": """
        .44
        ...3
        ...3
        ...2.4
        3..2.3
        .3.12
        .2.12.3
        .2.21.2
        ..2121
        ..1111
        ..0011
    """,
    "sedge": """
        ..4
        ..3
        ..3
        ..3..4
        ...2.3
        ...2.3
        .4.2.2
        .3.1.2
        ..312
        3.212
        .2121.3
        .21112
        ..1011
        .1010
    """,
    "low": """
        .....4
        .4..3
        .3..3
        ..3.2
        3.2.2.3
        .211.2
        .1121
        ..101
        .10101
    """,
    "bent": """
        .....44
        ....3
        ....3
        ...2
        ...2
        4..2.3
        .3.2.3
        .3.12
        .2.12
        ..211.3
        .3121.2
        ..1112
        ..0101
        ..0001
    """,
}

# Both tops join either lower section. BloomingNature 1.1.13 currently
# selects the first lower model for both of its blockstate variants.
TOPS = [
    """
    .........4
    .........3
    ........3
    ....4...3....4
    .....3..3...3
    .....3..2...3
    ..4..3..2..2
    ...3..2.2..2
    ...3..2.2..2
    ...3..2.1..2.4
    ....2.2.1..23
    ....2.2.1..2
    ....2.1.1..2
    ....2.1.1..2
    """,
    """
    ......4
    ......3...44
    ......3..3
    .4....3..3
    ..3...2.3....4
    ...3..2.3...3
    ...2..2.2...3
    ...2..2.2..2
    ...2..2.2..2
    ....2.1.1..2
    ....2.1.1..2
    """,
]


# The two cutouts carry the same blades across y=16. Bend them
# independently below the join before they disappear among the low leaves.
STALKS = """
....2.1.1..2
....2.1.1..2
....2.1.1.2
.....11..12
.....11..12
.....1.1.11
.....1.1.11
.....1.1.1
......11.1
......11.1
......11.1
......11.1
......11.1
......11.1
......11.1
......11.1
"""


def grass(left: str, right: str, *, tall: bool = False) -> Image.Image:
    rows = [list(row.ljust(16, ".")) for row in (STALKS.split() if tall else [""] * 16)]
    for name, offset, flip in [(left, 0, False), (right, 8, True), ("low", 4, False)]:
        for y, line in enumerate(reversed(TUFTS[name].split())):
            for x, shade in enumerate(line):
                if shade != ".":
                    rows[15 - y][offset + (6 - x if flip else x)] = shade
    return cutout(["".join(row) for row in rows], GRASS)


def meadow() -> Iterator[tuple[str, Image.Image]]:
    yield "golden_rod", cutout(GOLDENROD.split(), GREEN)
    for i, pair in enumerate([("fan", "curl"), ("low", "sedge"), ("sedge", "fan"),
                              ("curl", "bent"), ("bent", "low")], 1):
        yield f"sungrass_{i}", grass(*pair)
    for i, (top, pair) in enumerate(zip(TOPS, [("curl", "fan"), ("sedge", "low")], strict=True), 1):
        yield f"tall_sungrass_{i}_bottom", grass(*pair, tall=True)
        yield f"tall_sungrass_{i}_top", cutout(top.split(), GRASS)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    if args.check:
        models = {p.stem for p in (RESOURCES / "assets/exile_core/models/block/bloom").glob("*.json")}
        missing = models ^ {name for name, _ in flowers()}
        if missing:
            raise SystemExit(f"seasonal model/art mismatch: {sorted(missing)}")
    stale = []
    for folder, sprites in [(BLOOM, flowers()), (MEADOW, meadow())]:
        for name, image in sprites:
            path = folder / f"{name}.png"
            if path.is_file():
                with Image.open(path) as current:
                    if current.size == image.size and current.convert("RGBA").tobytes() == image.tobytes():
                        continue
            if args.check:
                stale.append(name)
            else:
                folder.mkdir(parents=True, exist_ok=True)
                image.save(path)
    if stale:
        raise SystemExit("stale meadow art: " + ", ".join(stale))


if __name__ == "__main__":
    main()
