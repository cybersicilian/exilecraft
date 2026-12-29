"""Cavern and dimension cutouts for the built-in mod_look pack. See depths.py."""
from collections.abc import Iterator
from pathlib import Path

import numpy as np
from PIL import Image

from depths import OVERRIDES, check_mode, draw, sync

# Gem Pocket nests display three copies of the item. Leave air between the
# points and reserve the highest value for the small fracture at the apex.
POINTS = [
    "..5 .564 .4432 .3432 .3432 .3432 .3421 .2321 .2321 .2321 .1221 112210 011100",
    ".5 .64 .554 43432 23332 .2332 .2332 .2232 .1232 .1231 .1221 .11210 001100",
    "...45 ..5642 ..4432 ..3421 ..3421 .23421 .23321 .23321 .22321 12221 111210 011100",
]
CHIPS = [
    "4 53 432 332 232 121 0110",
    ".54 .432 .331 2321 231 121 121 110 0110",
    "..4 .53 432 332 221 121 0110",
    "44 532 332 .221 .221 .111 0010",
    "..5 .544 .432 .332 .331 .221 121 010",
]
# Primary, left and right cleavages, then the facet ramp.
CORUNDUM = {
    "red":    (0, 0, 4, "522134 792338 a82e40 cb4250 e76662 f39379 ffceb0"),
    "orange": (2, 3, 1, "592a27 843a22 af5024 d7732c e99442 f8bc65 ffe4ab"),
    "yellow": (1, 0, 2, "5a3b20 845b1b a77a20 d19e27 eabb3f f3d96b fff4b1"),
    "green":  (0, 1, 2, "153f31 216038 348540 52a83a 8cca4d bbe170 e4f7b3"),
    "blue":   (2, 0, 2, "1a3755 21517b 3174a2 409dc2 55bfd9 8cdfe6 d0faf4"),
    "indigo": (1, 2, 4, "20234d 303572 414998 5065be 778dd9 99b8ec dae9ff"),
    "violet": (0, 3, 1, "48214b 6c2b69 903d87 b254aa d27bc6 eba1d8 ffe0ec"),
    "black":  (2, 1, 3, "14121d 211e2e 322f40 464254 5e5b70 827f95 bab5c3"),
    "white":  (1, 1, 2, "465760 667883 82999e a6bdbc c8dbd6 e4ede3 fffbed"),
}


def cluster(point: int, left: int, right: int) -> str:
    def column(rows: str, width: int) -> list[str]:
        parts = rows.split()
        return [s.ljust(width, ".") for s in [""] * (13 - len(parts)) + parts]

    return " ".join("." + a + b + c for a, b, c in zip(
        column(CHIPS[left], 4), column(POINTS[point], 6), column(CHIPS[right], 4)))


SULFUR = "704420 96621d b38b1f d5b428 e4d342 f6e976 fff7b1"
CAVES = {
    "sulfur_bud_small": (SULFUR, ".......54 ......643.4 .....432132 .....21110"),
    "sulfur_bud_medium": (SULFUR, """
        ........5 .......643 .......432 ...54..432..4 ....431321.53
        ....232321432 .....1211121 .....011010"""),
    "sulfur_bud_large": (SULFUR, """
        ......54 ......643 ......543...4 ......432..53 ..54..432.432
        ..433.332.432 ...432231332.54 ....3212112143 ....221011232 .....110011"""),
    "sulfur_cluster": (SULFUR, """
        ........5 .......564 .......443 .......432 ....54.432..54 ....432432.643
        ....332332.432 .54..22321.332 .433.12321432 ..432.1321321.4
        ...432212121.53 ...221114321432 .....112321221 ......011110"""),
    "ping_pong_sponge": ("637f93 91adbd c8dfe3 e6eeea", """
        .......21 .......21 ......31 ......21 ......21 .......20 .......21 .......21
        ........31 ........21 ........21 ........20 .......21 .......31 .......21 .......21"""),
    "ping_pong_sponge_top": ("456381 638caa 92bacb c9e5e8 f7fff1 59bdcf", """
        .......43 .......35 ..43...2...43 ..35...2...35 ....2..2..2 .....2.3.2
        .43...343...43 .3522344322235 ......232 .....2.2122 ...43..21..43
        ...35..21..35 .......31 .......21 .......21"""),
}
LIANA = "243c20 385626 507331 729134 9cad45 c0c95a"
TRAILS = {
    "archaic_vine_plant": (LIANA, """
        ......12.31 ....4312..2 ...432.2..21 ...32..12.32..4 ...2....232.43
        ....1...22.32 .....11212.2 .......2311 ....54.32.21 ...432221..31
        ...31.321..2 ....1.22..2 ......21.1.43 .....21.12..32 ......1231...2 ......12.31"""),
    "archaic_vine": (LIANA, """
        ......12.31 .....412..2 ....43122..2 ....32..21.1..4 ....2....22143
        .........1232 ....54..221 ....432321 .....2321..4 .......21343
        .......1322 .......21 ......31 .....43"""),
}

FROST = "17383f 265057 3b7274 5c9391 8eb8b0"
STEM = """
    .....21..32 .....21..21 ....32...21 ....21..32.32 ....21.43..21
    .....232....2 .....12....31 ......21...2 .....321..31 ....32.21.2
    ....21..231 ....21..12 ....32..21 .....21.31 .....21..21 .....21..32"""
SEPAL = """
    .....21..32 .....21..21 ....32.4..2..3 ....2..3.321.2 ...32.211..32
    ...21......21 ....2......2 ..3.21....31..3 ..21.2....2..21
    ...32.1..21.32 ....231..232 .....212321 .....31.21 ....32..31 .....2...2 ......1"""
# Identical sepals on the spent and charged buds. The rare bladder forks.
BLADDERS = {
    "oxyhelium_bud_empty": ("", []),
    "oxyhelium_bud": ("499baf 8ed5df ddfbfa", ["..6", ".765", "77665", "76655", ".655"]),
    "oxyhelium_bud_rare": ("1eac94 47edbe b5ffdf", ["6...6", "76.76", "77665", "76655", ".656"]),
}


def stamp(rows: str, patch: list[str], x: int, y: int) -> str:
    base = [list(r.ljust(16, ".")) for r in rows.split()]
    for j, line in enumerate(patch):
        for i, ink in enumerate(line):
            if ink != ".":
                base[y + j][x + i] = ink
    return " ".join("".join(row) for row in base)


GILL = "362537 5c4044 896960 b29071 d8bf97 f1dfb8"
GOLD = "753916 9a4819 bb621a d78720 edab36 f5d569 ffeeb1"
BOG = {
    "blood_mushroom": (GILL + " 8c1831 c33641 e8685d fbe0c9", """
        ......9879 ....99767999 ...9776997889 ..997799976779
        ..355499997743 ...1234544311 ......341 ......431 .....5431 .....43211"""),
    "ink_mushroom": (GILL + " 19172b 302844 4c4260 77658b aba0bd", """
        .......a9 .....a99887 ....98779877 ...8877778776 ..777667766666
        ..66.043326.6 ...6..542.6.6 ......541...6 ......431 ......431 .....5432 .....43211"""),
    "veil_mushroom": ("211826 362033 53303b 804547 935b52 83a3b0 b9cfd2 f5efe2", """
        .......43 ......4332 .....343221 ....32222110 ...2211110000
        ....06765760 ....7.676.7 ....6.675.6 .....76756 ......675
        ......665 .....76655 .....655555"""),
    "indigo_mushroom": ("121932 1e2c53 294184 3855ad 536cca 7d9ee0 9ac9ee", """
        ......5544 ....65444433 ...5433323343 ..443322222333
        ...2321112322 .....123211 .......32 .......31 ......421 ......3211 .....211110"""),
    "miserabell": ("233637 38504a 53725d 789479 256984 3b9bb1 78ccdc b2ecdf", """
        .......32 ......32.21 .....32..1.2 .....2..32.6 ....76..2.765
        ...7654.2.554 ...554..2..4 ....4..32...3 ..33...2..32 ...321.1.32
        .....21121 ......121 .......10"""),
    "amorous_bristle": ("27424b 396363 5c917a 93294e ba4367 df5b87 f48db0 ffc6c5", """
        ........6 ......5.5.6 ......65665 .....7655546 ....55564434 .....443434
        ......3123 .......2...2 .......1.22 ...22..121 ....1211 .......1 .......0"""),
    "glitterkelp_plant": (GOLD, """
        .......21 .......21..54 ...54..2..543 ..433..2.432 ..2.32.212
        .....212 .......21..45 .......21.543 ...65...232.2 ..5422..21
        ..3..1121 ......21...54 .......2.543 ....43.2332 ....33221 .......21"""),
    "glitterkelp": (GOLD, """
        .........65 ........54 .......43 .......32..54 ...54..2..43
        ...432.2.32 ....32121 ......21...43 .......21543 ....54.232
        ....33221 .......21"""),
}
BUSH = "1e2831 334044 4d5d58 72807a 93a098 853721 bf5020 e67e2d ffc057"
SPROUT = "....43.....3 .....32..32 .......212...43 ...32..1..232 ....2111121 ......101"
THICKET = """
    ....43...43 .....32..2..3 ..3..12.2..32 ...22.121.21 ....12.112..43
    ..43.2121.232 ...21121.21 ....1.112..43 ....32.12132 ...321.1.21 .....11111 ......101"""
# A single flower map provides both the diffuse texels and their matching
# emissive masks. Shimmerweed and droopvine stems receive a biome tint.
PALE = "42444a 606167 82848a a3a7ab c7cbca 807ca8 a3a7db d0d7f4 f6f8ff"
GLOW = {
    "droopvine_plant": ("droopvine_plant_glowy", True, """
        .......21 ....43221.44 ...432.21332 ..32...12..2 ..76...21..87
        ...5..321...6 .....42.132 ....32.21.32 ......321...76 .....32.1....5
        ....32..21 ....1..321..43 ...87.32.1232 ....6...21..2 .......31 .......21"""),
    "droopvine": ("droopvine_glowy", True, """
        .......21 ....43221.44 ...432.21332 ...2...12..2 ..87...21..76
        ...6..321...5 .....32.132 ....32.21.32 ...87..21..87 ....6..32...6
        .......76 .......87 ........5"""),
    "shimmerweed": ("shimmerweed_bulb", False, """
        .......87 ......8876 .....787776 .....677665 ....3.565..3 .....323132
        .......21 ...43..21..43 ....32121332 ..32..1211 ....2110112"""),
    "tall_shimmerweed_top": ("tall_shimmerweed_bulb", False, """
        .......87 ......8876 .....787776 ....78877665 ....67776655 .....665555
        ...4..232...4 ....32.21.32 .....132131 .......21 .......32...43
        .......21..32 ...43..2122 ....32.21 .....2121 .......21"""),
}
BOG["tall_shimmerweed_bottom"] = (PALE, """
    .......21 .......21 .......21..43 .......21.32 ...43..2121 ....32.21 .....1321
    .......21 .......21..44 .......21.32 ..43...2132 ...32..211..43
    ....32121.332 ...43.12121 ....321112 ....21101121""")

SCULK = "092c3a 0d4854 146875 228e98 40b7b4 7de1d3 befff0 cb6634 f49e36 ffdb66"
OTHERSIDE = {
    "glowing_grass": (SCULK, """
        .......9 .......8...9 ......43..98 ...98.3...4 ....4.3..43
        ....32.3.2..9 ..5..2.322.84 ...321.21.32 .....212122 ......1011"""),
    "gloomy_grass": ("56312e 814025 ac5724 cd7021 eb992a f4b846 ffd978", """
        ........6 .....5..5..5 ..5..4.43..4 ..4..3.3..43 ...32.32..3..5
        ...22.22.32.43 .54.212212.32 ...212121122 ....11010111"""),
    "lily_flower": (SCULK, """
        ....5......5 ....45.9..54 ....45989543 .....354543 ..54..2332..54
        ...32..21..32 ....21.21121 .....11121 ...43..01.34 ....2111121 ......100"""),
}
TENDRIL = """
    ....32....23 ....32....23 ..432..54..32 ..32..43....21 ...212...54.13
    ....32....432 .....21...21..5 ....432..21343 ...32.211.21 ..23...2..32
    ..21..32.54.3 ...21.2..3..2 ...32..11..32 ..43.22...21
    .....3....21 ....32....23"""
BERRIES = [(3, 3), (10, 8), (5, 12)]
TIP = "....32....23 ...432....23 ..53.2...43 ...3.21..32 ....32...2 ....5"


ROOT = "24232b 383433 50493d 76654a 948253"
TROLL = """
    .....21...12 .....21...22 .....12..32 ....321..21 ....21.132
    ...32.21.12 ...21.2...21 ....122...31 .....21..32 .....12..21
    .....22.32 ....321.21 ....21.121 ....21..21 .....21..12 .....21...12"""
BUNCHES = [(3, 2), (9, 5), (2, 9), (8, 12)]
CHORUS = "3d2c42 573954 77506a 996782 ba899e d3adbc c4bd8a ece4b7"
END = {
    "chorus_twist": (CHORUS, """
        ......5443 .....53..32 ....43.43.21 ....32.22.21 .....21...2
        .........32 ........32 .......43 ...43.32.4 ....232.32 .....12121
        ...76211267 ..7666666677"""),
    "chorus_weed0": (CHORUS, """
        .......5 ......44...4 ...4..3....3 ...3..2...32.4 ....32.2..2.32
        ..4.21.2142.2 ...322.212121 .....1121211 ...7611121667 ..76666666667"""),
    "chorus_weed1": (CHORUS, """
        ........4 ....4...3..5 ....3..32..3 ..4.23.2.32 ...321.2.2..43
        ....112121.32 .....1211211 ...766111667 ..76666666677"""),
    "chorus_weed2": (CHORUS, """
        ......4 ......3..4 ...43.2..3..4 ....212.32.3 ...7611121267 ..76666666667"""),
}


# Same count and tick spacing as the five animated source slots. The atlas
# advances in row order, without interpolation. Keep the joins stationary.
TIMING = {"glitterkelp": 5, "glitterkelp_plant": 5, "oxyhelium_bud": 2,
          "oxyhelium_bud_rare": 2, "oxyhelium_bud_empty": 3}


def strip(frames: list[Image.Image]) -> Image.Image:
    return Image.fromarray(np.concatenate([np.asarray(frame) for frame in frames]))


def glitter(rows: str) -> Image.Image:
    # A glint runs from base to tip, moving along one blade at a time.
    frames = []
    for step in range(7):
        lines = []
        for y, line in enumerate(reversed(rows.split())):
            if y // 2 == step:
                line = line.translate(str.maketrans("345", "456"))
            lines.append(line)
        frames.append(draw(" ".join(reversed(lines)), GOLD))
    return strip(frames)


def bud(colors: str, bladder: list[str]) -> Image.Image:
    # A pulse follows the cupped outer leaves even after the fruit is taken.
    frames = []
    for x, y in [(4, 5), (4, 6), (5, 8), (6, 10), (9, 9), (10, 7)]:
        frame = stamp(SEPAL, bladder, 6, 4)
        frame = stamp(frame, ["4"], x, y)
        frames.append(draw(frame, FROST + " " + colors, hanging=True))
    return strip(frames)


def sprites() -> Iterator[tuple[Path, Image.Image]]:
    def path(namespace: str, name: str) -> Path:
        return OVERRIDES / namespace / "textures/block" / f"{name}.png"

    for mod, stamps in [("alexscaves", CAVES), ("quark", END),
                        ("undergarden", BOG), ("deeperdarker", OTHERSIDE)]:
        for name, (palette, rows) in stamps.items():
            yield path(mod, name), glitter(rows) if name.startswith("glitterkelp") else draw(rows, palette)
    for color, (point, left, right, palette) in CORUNDUM.items():
        yield path("quark", f"{color}_corundum_cluster"), draw(cluster(point, left, right), palette)
    for name, (palette, rows) in TRAILS.items():
        yield path("alexscaves", name), draw(rows, palette, hanging=True)
    yield path("aquamirae", "oxyhelium_stem"), draw(STEM, FROST)
    for name, (colors, bladder) in BLADDERS.items():
        yield path("aquamirae", name), bud(colors, bladder)

    for stage in range(4):
        rows = SPROUT if stage == 0 else THICKET
        if stage >= 2:
            berry = ["6"] if stage == 2 else ["87", "65"]
            for x, y in [(3, 3), (10, 2), (7, 6), (4, 8), (11, 8)]:
                rows = stamp(rows, berry, x, y)
        yield path("undergarden", f"blisterberry_bush_{stage}"), draw(rows, BUSH)
    for name, (glow, hanging, rows) in GLOW.items():
        yield path("undergarden", name), draw(rows, PALE, hanging=hanging)
        mask = rows.translate(str.maketrans("01234", "....."))
        yield path("undergarden", glow), draw(mask, PALE, hanging=hanging)

    yield path("deeperdarker", "glowing_vines"), draw(TIP, SCULK, hanging=True)
    yield path("deeperdarker", "glowing_vines_plant"), draw(TENDRIL, SCULK)
    rows = TENDRIL
    for x, y in BERRIES:
        rows = stamp(rows, ["98", "87", ".7"], x, y)
    yield path("deeperdarker", "glowing_vines_plant_berries"), draw(rows, SCULK)

    yield path("twilightforest", "trollvidr"), draw(TROLL, ROOT)
    for ripe in [False, True]:
        rows = TROLL
        for x, y in BUNCHES:
            rows = stamp(rows, [".8", "876", "765", ".5"] if ripe else ["76", "65"], x, y)
        palette = ROOT + (" b37b35 dea542 f2cf6c fff3b9" if ripe else " 242141 393560 5b5685")
        name = "trollber" if ripe else "unripe_trollber"
        yield path("twilightforest", name), draw(rows, palette)
        if ripe:
            mask = rows.translate(str.maketrans("012345", "......"))
            yield path("twilightforest", "trollber_glow"), draw(mask, palette)


if __name__ == "__main__":
    sync(sprites(), check=check_mode(__doc__), timing=TIMING)
