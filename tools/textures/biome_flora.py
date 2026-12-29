"""Native crossed-plane flora. Regenerate with biome_flora.py, compare with --check.

Each row is a string of texels, read down to the ground. Digits shade foliage,
abc dry stalks or yellow centres, xyz the species' petals, fruit or seed.
Tall plants share an explicit row of stems at the seam, even where the block
chooses each half independently. No new model or runtime layer for overrides.
"""
from __future__ import annotations

import argparse
from collections.abc import Iterator

from PIL import Image

from meadow import FADING, GOLD, GREEN, IVORY, RESOURCES, SAGE, cutout

PACK = RESOURCES / "resourcepacks/mod_look/assets"
FERN = "1b5029 286632 37873c 57a347 81ba56"
MOSS = "374823 4b6426 628334 899947 b0b75b"
DRY = "71502c 8c6532 a98242 c3a054 d5bf74"
STRAW = "c3995d e6c27c f5e0a4"
PINK = "aa4767 dd7092 f7a4bc"
RED = "9f2630 d9332a f76b40"
LILAC = "66428c 955cbb c489de"
INDIGO = "39378c 555acc 8093e8"

# Short plants are complete patterns. Spaces separate rows.
BLOOMS = {
    "forsythia": (GREEN, GOLD, """
        ..........z
        .....z...zyy
        ....zyx...x..z
        ..zy.2..32.zyx
        ...x322.2.32
        .....21.2.yyz
        ...43.122..x
        ....3212121
        ......112..3
        ....3.21232
        .....11021
        .......01"""),
    "genisteae": (MOSS, GOLD, """
        .......z
        ......zyx
        .......x3...z
        ...zy..2..zzy
        ...yx3.2..yx
        .....222.32
        ...4.12132
        ....32112.43
        ......12121
        .......10"""),
    "goatsbeard": (SAGE, "ad9b68 e0d194 fff4d1", """
        ......z
        ......zy
        .....zyx...z
        ......yz..zy
        ...z..x3..yy
        ...zy..2..x
        ....y..2.2
        .....2.12...4
        ...4.211..43
        ...321.1232
        ....21211
        ......101"""),
    "joe_pye": (SAGE, PINK, """
        .......zz
        ......zyyx
        .......xx..zz
        ...z...2..zyy
        ..zyyx.2...x
        ....x2.2.32
        ......212
        ....43.2..34
        .....321.32
        .......12
        ......21
        .......1"""),
    "daphne": (FERN, PINK, """
        .....z
        ....zyy..zz
        .....x..zyx
        ...432...2..3
        ....212.32.32
        ......12.22
        ....321121
        .....2101"""),
    "white_orchid": (FERN, IVORY, """
        ..........zy
        .....zz..ycy
        .....ycy..x
        ......y2.2
        ...zy..22
        ..ycy..2
        ....x22..43
        .......132
        ....33211
        ......101"""),
    "bird_of_paradise": (FERN, "3f4fa7 ea5822 ffb333", """
        ....z..z
        ....yz.y..z
        .....yyz.zy
        ...x..yyxx3
        ....xxx32
        .......2...4
        ...43..2..43
        ...432.1..32
        ....2211.321
        .....11121
        ......101"""),
    "bottlebrushes": (FERN, RED, """
        .........z
        ........zy
        .....3..yyx
        ...z.32.yx
        ..zyx.2.2..43
        ...yx.12..32
        ....2321.21
        ...3.2112
        ....32.11.32
        ......2112
        .......10"""),
    "desert_lily": (MOSS, "ccad6e e9dbad fff6d6", """
        .....z...z
        .....zy.zy
        ....zyycyzz
        ......yxy
        .......3
        .......2..4
        ....3..2.3
        .....2.12.3
        ....321112
        .......10"""),
    "dry_grass": (DRY, STRAW, """
        .....z
        ......y...z
        ......3...y
        ...4..3..3..4
        ....3.2..3.3
        ....3.2..2.3
        ..4.2..2.2.2
        ...322.1.12..3
        ...212.1212.2
        ....11211121
        ....1100101"""),
    "mountain_laurel": (SAGE, IVORY, """
        .....z..zy
        ....zcy.yc
        .....x3.2..zy
        ...43.22..yc
        ....2121.32
        ...3211121
        .....2101"""),
    "mountain_snowbell": (FERN, IVORY, """
        .......32
        ....332..2
        ....2.2.zy
        ...zy.2..y
        ....y.12..3
        ......12.32
        ....32.12
        .....211
        .......0"""),
}

# Spikes broaden toward the bottom. Pairs have different profiles as
# well as different petal colours.
SPIKES = {
    "blue": (INDIGO, ".......z ......zy .......yx ......zy .......xy ......yx",
             ".....z .....zy ....yx. .....zy ....zyx .....2"),
    "purple": (LILAC, "........z .......zy .......yx ......zyx .......xy .......2",
               ".....z ....zy .....yx ....zy .....xy ....yx"),
}
LEAVES = ".......2..3 ....3..2.32 .....2212 ....3211.32 ......111 .......0"


def woodland() -> Iterator[tuple[str, Image.Image]]:
    for name, (leaf, colour, rows) in BLOOMS.items():
        yield name, cutout(rows.split(), leaf, colour)
    yield "wild_sunflower_top", cutout("""
        .......zz
        ......zyyz
        .....zybayz
        .....zyabyx
        ......xyyx
        .......32
        .......2...zz
        ...43..2..zyyx
        ....3212..ybay
        ......21..xyx
        .......2.32
        .......22
        .......2""".split(), GREEN, GOLD)
    yield "wild_sunflower_bottom", cutout("""
        .......2
        ...zy..2
        ..zyyz.2...4
        ..ybay.2.4432
        ...yx3.23221
        .....2121
        .......2
        ...432.2
        ..432121..43
        ...21.11.4321
        .......12321
        .......11
        .....321
        ....32.1
        .......1
        .......0""".split(), GREEN, GOLD)
    for colour, (petals, spike, side) in SPIKES.items():
        name = "lupine_" + colour
        yield name, cutout((spike + " " + LEAVES).split(), SAGE, petals)
        top = spike.split() + [".......2", ".......2", ".......2"]
        lower = ".......2 .......2 .......2..z .......2.zy .......2..yx .......2.zy .......22 .......2"
        base = (lower + " ....3..2 .....212 " + LEAVES).split()
        for i, row in enumerate(side.split(), 2):
            base[i] = row.ljust(7, ".") + base[i][7:]
        base[8] = "....32.2"
        yield "tall_" + name + "_top", cutout(top, SAGE, petals)
        yield "tall_" + name + "_bottom", cutout(base, SAGE, petals)
    yield "tall_mountain_laurel_top", cutout("""
        ........zz
        ....z..zcy
        ...zcy..y...z
        ....x3..2..zcy
        .....21.2..x
        ...43.212.32
        ....321212
        ......112..zy
        ....zy.12.ycy
        ....yc.12.32
        ......21121
        .......1
        """.split(), SAGE, IVORY)
    yield "tall_mountain_laurel_bottom", cutout("""
        .......1
        .......1...4
        ....43.1.432
        .....321.32
        ......1121
        ...zz..2
        ..zcy..2..zy
        ...x..32.zyx
        ....2321..2
        .....112.2
        .......12
        .....3.1.32
        .....221.21
        ......112
        .......1
        .......0""".split(), SAGE, IVORY)


# Three stalks at x=4, 8 and 11. The variants differ below the joint.
BASES = [
    """
    ....2...2..2 ....2...2..2 ....2.4.2..2 ....2.3.2.2..4
    ..4..2.32.2.3 ...3.2.22.2.3 ...3.2.21.1.2 .4..22.11.12
    ..3.212.1.12.4 ...2122.121.3 ...11212121.2 ....11212212
    ....12121121 .....111011 .....101011 ......0101""",
    """
    ....2...2..2 ....2...2..2 ...32..2...2 ...32..2.4.2
    ...22..2.3.2 ...2.2.2.32..4 .4.2.2.1.22.3 ..32.2.1.21.3
    ..32.121.112 ...21121.12.3 ...1211221.2 ....1221112
    ....2110121 .....10111 ......1011 ......010""",
]
PLUMES = """
    ........z
    .......zy
    .......zy...z
    ...z...yxy.zy
    ...zy..yx..zy
    ..zyy...x..yx
    ...yx...3.zyx
    ...xy...2..x
    ....3...2..3
    ....2...2..2
    ....2...2..2"""
OATS = [
    "...z...z ...zy..zy ....x...y..z ....2...x..zy ....2...3..yx ....2...2..2",
    "........z ....z...yz ....zy..x...z ....x...3..zy ....2...2..x ....2...2..2",
    "....z ...zy......z ....yx..z.zy ....x..zy.yx ....3...x..3 ....2...2..2",
]
BENT = "....2...2..2 ..4.2...2.2 ...32.4.2.2.3 ...22.321.12 ....21.2112 ....112121 ....12011 .....0101"
SEDGE = "....2...2..2 ....2..2...23 ...42..2..12 ..321.32.21 ....212121.3 ....1112112 .....10101 ......010"
CATTAIL = """
    ........c
    .......cb
    .......ba...c
    ....c..ba..cb
    ...cb..ba..ba
    ...ba..a2..ba
    ...ba...2..ba
    ...a2...2..2
    ....2.4.2..2
    ....2.3.2..2
    ....2..32..2
    ....2...2..2"""
RUSH = """
    .......4
    .......3
    ..4....3...4
    ...3...2..43
    ...3...2..32
    ...2..32..2..4
    ....2.22..2.3
    ....2.12..12
    ....2..2...2
    ....2...2..2"""
COTTON = """
    .......zz
    .......zyy
    ...zz..yyx..z
    ...zyy..x..zyy
    ...yx...3..yyx
    ....3...2..2
    ....2...2..2"""


def grasses() -> Iterator[tuple[str, Image.Image]]:
    water = "1e4c34 33603a 527c37 769840 93ac58"
    for name, top in [("reed", RUSH), ("cattail", CATTAIL)]:
        for suffix, leaf in [("", MOSS), ("_waterlogged", water)]:
            yield name + "_top" + suffix, cutout(top.split(), leaf)
            yield name + "_bottom" + suffix, cutout(BASES[int(name == "reed")].split(), leaf)
    yield "pampas_grass_top", cutout(PLUMES.split(), FADING, "b69e78 d7c4a0 f5e9cc")
    for i, base in enumerate(BASES, 1):
        yield f"pampas_grass_{i}_bottom", cutout(base.split(), FADING)
        yield f"tall_red_oat_grass_{i}_bottom", cutout(base.split(), DRY)
        yield f"tall_red_oat_grass_{i}_top", cutout(OATS[i - 1].split(), DRY, STRAW)
    for i, head in enumerate(OATS, 1):
        yield f"red_oat_grass_{i}", cutout((head + " " + (BENT if i != 2 else SEDGE)).split(), DRY, STRAW)


def alpine() -> Iterator[tuple[str, Image.Image]]:
    for i, tuft in enumerate([
        COTTON,
        ".......zz ......zyyz ......zyyx .......x2 .......2 ...3...2..4 ....2..1.3 .....2112 .....1011",
        "..........zz ....z....zyy ...zyy....yx ...yyx....2 ....2....2..4 ....2..4.2.3 ...321.3122 .....21121 ......101",
    ]):
        rows = tuft.split() + (SEDGE.split() if i == 0 else [])
        yield f"eriophorum_{i}", cutout(rows, SAGE, IVORY)
    yield "tall_eriophorum_bottom", cutout(BASES[1].split(), SAGE)
    yield "tall_eriophorum_top", cutout(COTTON.split(), SAGE, IVORY)
    for i, cluster in enumerate([
        ".......z.z ......zyyy ...zy..yx..zz ...yxy..2.zyy ....x3..2..x .....2.2..2 ......2122",
        "......z.z .....zyyyy ......yxx .......2 .......2",
        ".........zz ........zyyz ....z.y..xx ....zyy..2 .....x2..2 ......212",
    ]):
        yield f"alpine_poppy_{i}", cutout((cluster + " ....43.2..3 .....21132 ......101").split(), GREEN, GOLD)


def field_crops() -> Iterator[tuple[str, Image.Image]]:
    berry = "a42a27 e34730 ff8c51"
    for i, plant in enumerate([
        "......43..34 ..43..321432 ..321..121..4 ...zy.32.1.32 ...yx.2121zy .....321.2yx ...32110121 ......101",
        "........43 ...34..432..4 ...321.12..32 .43..121.321 ..21.2.1.zy .....1zy.yx ...321yx21 .....101",
        ".....34 ....432..43 ..4...21321 .432.322.1 ..21.112.zy ..zy.21.2yx ..yx21121 .....010",
    ], 1):
        yield f"wild_strawberries{i}", cutout(plant.split(), FERN, berry)
    for i, vine in enumerate([
        "......43.4 .....43232 ...43.211.43 ...321.11221 ....2.32.1 ...zy.21.zy ..3yx..1.yyx ...321212.x ....1121.32 ......101",
        "........43 ....43.32 .....211.43 ...432.12321 ...21.121 ....zy.2..34 ...yyx.12121 ....x.112.zy ...4321.2.yx .....1011",
    ], 1):
        yield f"wild_tomatoes_{i}", cutout(vine.split(), GREEN, RED)
    blades = {
        "barley": "....2...2..2 ..4.2..32..2 ...32..21..2 ....21..12.1 ....112.121..3 .....111.2122 ......12111 ......0110",
        "emmer": "....2...2..2 ....2.3.2..2.3 ....212.2.2.2 ..3.121.1.22 ...211121.12 ....2112111 .....101101 ......0101",
        "oat": SEDGE,
    }
    for name, foliage, kernels, ears in [
        ("barley", FADING, "b59832 e2be47 f6db72",
         ["...z...z.z..z ...zy..zy..zy ....yx.yx..yx ....xy..xy.x ....3...x..2 ....2...2..2",
          "....z.z..z .....zy.zy..z ....zy..yx.zy ....yx..xy.yx ....3...x..x ....2...2..2"]),
        ("emmer", DRY, STRAW,
         [".......z.z ...z...zyy ...zy..yx..zz ...yx...x.zy ....x...2..x ....2...2..2",
          "....z.....z ....yz..z.zy ....xy.zy.yx ....x..yx..x ....3...x..2 ....2...2..2"]),
        ("oat", MOSS, "af9145 d9bf6d f2e3a1",
         ["...32...3 ..zy2..2.3..3 ...x2..y2..2.z ....2..x2..2.y ....2...2..2",
          ".......33 ...33.2..y.32 ..z.2.z..x.2.z ..y.2.x.2..2.y ....2...2..2"]),
    ]:
        for i, ear in enumerate(ears, 1):
            yield f"wild_{name}_{i}", cutout((ear + " " + blades[name]).split(), foliage, kernels)
    yield "wild_corn_top", cutout("""
        .......c
        .....c.b.c
        ......b2b
        .......2
        .......2..44
        ...43..2.32.3
        .....32132
        ......121
        .......2..z
        .......2.zy
        .......23yx
        .......232
        .......2""".split(), GREEN, GOLD)
    yield "wild_corn_bottom", cutout("""
        .......2
        ...z...2...4
        ...yy..2..43
        ...3yx.2.32
        ....321232
        .....2112
        .......2
        ..443..2..3
        .3..3212.32
        ......1121
        .......1
        .....4.1.43
        ....321123.2
        ...2..211
        .......1
        .......0""".split(), GREEN, GOLD)


def shrubs() -> Iterator[tuple[str, Image.Image]]:
    yield "wild_coffee_plant", cutout("""
        .......43
        .....4321.43
        ....43212321
        ....1.2.21
        .....zy1.432
        ...43yx.2321
        ..43211.1.zy
        ..1.zy.21.yx
        ....yx.1.432
        ...43211.321
        ..321..11..1
        .......0
        .......0""".split(), FERN, "7e2032 b83132 e65b41")
    yield "wild_rooibos_plant", cutout("""
        ..........4
        .....4..4.3
        .....3..3.2.4
        ...4..3.23.3
        ....3.2.21.2
        ..4.2.12.12.3
        ...212.1.112
        ....1121121
        ...32121121
        .....11011
        ......010""".split(), DRY)


def sprites() -> Iterator[tuple[str, str, Image.Image]]:
    for namespace, sprites in [("bloomingnature", woodland()), ("bloomingnature", grasses()),
                               ("meadow", alpine()), ("farm_and_charm", field_crops()),
                               ("herbalbrews", shrubs())]:
        for name, image in sprites:
            yield namespace, name, image


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    stale = []
    for namespace, name, image in sprites():
        path = PACK / namespace / "textures/block" / (name + ".png")
        if args.check:
            if not path.exists() or image != Image.open(path).convert("RGBA"):
                stale.append(name)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            image.save(path)
    if stale:
        raise SystemExit(f"Stale biome cutouts: {stale}")


if __name__ == "__main__":
    main()
