"""Native structure faces. Run directly to regenerate, or use --check.

All placements use existing texture slots. Face stamps run top to bottom,
with hex digits indexing a ramp and dots leaving the substrate exposed.
"""
from collections.abc import Iterator
from pathlib import Path

import numpy as np
from PIL import Image

from depths import ROOT, WILD, OVERRIDES, check_mode, draw, sync
from pixel_style import Canvas, bevel, cells, clumps, courses, grid, streaks

CORE = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/block"
X, Y = np.meshgrid(np.arange(16), np.arange(16))


def mottled(seed: int) -> np.ndarray:
    return clumps(seed, [2, 3, 4], [2, 7, 2])


def surface(layout, seed: int) -> np.ndarray:
    labels, joint = layout
    c = Canvas("stone")
    c.idx = mottled(seed)
    bevel(c, labels, top=1, right=-1, hi=5)
    c.idx[joint] = 0
    return c.idx


def stamp(face: np.ndarray, x: int, y: int, art: str) -> None:
    for j, row in enumerate(art.split(), y):
        if j >= 16 or x + len(row) > 16:
            raise ValueError(row)
        for i, symbol in enumerate(row, x):
            if symbol != ".":
                face[j, i] = int(symbol, 16)


def render(face: np.ndarray, palette: str) -> Image.Image:
    inks = palette.split()
    if face.min() < 0 or face.max() >= len(inks):
        raise ValueError("Missing shade")
    canvas = Canvas("base")
    canvas.idx = face
    return canvas.render({"base": inks})


# Moss creeps over the corners of the dart housing. The carved throat stays
# clear even on the disarmed variant so the shutter reads at walking distance.
LIMESTONE = "353633 484843 5f5e54 777467 908b78 aba58c 434827 606534 838540"
SLATE = "212025 302e36 413d45 524e55 69646a 807a7c"
RIM = """
    ..45555542.. .5400000021. 530322222101 503111111101
    402111111101 402111111101 402111111101 402111111101
    301111111101 301000000101 .2100000010. ..11111110.."""


def traps():
    side = surface(courses([(6, [9, 7], 1), (5, [7, 9], 5), (5, [10, 6], 0)]), 321)
    stamp(side, 0, 0, "8876..67 776..76 6.6 7")
    stamp(side, 10, 11, ".....7 ....86 ..6876 .6776 676..6")
    yield "dart_trap_side", render(side, LIMESTONE)
    top = surface(grid(8), 44)
    stamp(top, 0, 0, "8876..67 776..76 6.6 7")
    stamp(top, 6, 3, "..76 .87 776 66 7 6")
    yield "dart_trap_top", render(top, LIMESTONE)
    plate = side.copy()
    stamp(plate, 2, 2, RIM)
    for closed in [False, True]:
        face = plate.copy()
        if closed:
            stamp(face, 5, 5, "544443 332232 211111 544443 323322 211111")
        else:
            stamp(face, 5, 5, ".0990. 099990 999999 999999 099990 .0550.")
        yield "dart_trap_front" + ("_disarmed" if closed else ""), render(face, LIMESTONE + " 141619")

    casing = surface(courses([(4, [8, 8], 0), (8, [6, 10], 5), (4, [8, 8], 0)]), 202)
    stamp(casing, 5, 4, "455554 431012 310431 304521 303321 310211 211110 100000")
    yield "warding_eye_side", render(casing, SLATE)
    socket = surface(courses([(8, [16], 0), (8, [16], 0)]), 218)
    stamp(socket, 2, 2, RIM)
    back = socket.copy()
    stamp(back, 5, 5, "..54.. .4321. 430021 320021 .2110. ..00..")
    yield "warding_eye_back", render(back, SLATE)
    # Shutter, watchful iris, flared pupil. The state changes shape as well
    # as colour, without introducing a new emissive pass.
    for state, iris in {
        "_shut": "..43333332.. .3322222221. 032211112210 100000000001 .1455555541. ..12222221..",
        "": "...000000... .00aa876990. 0aabb706baa0 09aaa706aa90 .0066876600. ...000000...",
        "_lit": "...078870... .0789aa9870. 089ab00aa980 09aab00ba980 .0789aa9870. ...078870...",
    }.items():
        face = socket.copy()
        stamp(face, 2, 5, iris)
        glow = " a84319 d6641e f99c2e ffd463 fff095 fffedb" if state == "_lit" else " 78482a 9d6731 c28e46 d9bc7a f1d99b fff1cb"
        yield "warding_eye_front" + state, render(face, SLATE + glow)


# Warm split wood, dark walnut, iron strap, tied hide. UV limits are
# those of find_crate, find_coffer, hide_sack and crock respectively.
OAK = "412819 593722 765033 966b42 b38552 cda36b e7c38a"
WALNUT = "271b1a 39241d 503326 68432e 82593a a0714a c19566"
IRON = "28242a 3d3940 545158 6c696a 87837d aaa497"
HIDE = "58432b 735738 957344 b48d55 ccab70 e0c790 efd9a3"
CLAY = "552e29 703c2c 904f35 ad6543 ca8054 e19f68 f2c98a 384446 4d6663 77948a"


def boards(axis: int, seed: int) -> np.ndarray:
    face = streaks(seed, axis, [2, 3, 4], [2, 6, 2])
    along = (X if axis == 0 else Y) % 4
    face[along == 0] = 0
    face[along == 1] += 1
    return face


def finds():
    frame = boards(1, 12)
    frame[:, :3] = [5, 3, 1]
    frame[:, -3:] = [4, 3, 1]
    # A diagonally braced crate. Corner posts sample the outer two columns.
    for i in range(3, 13):
        frame[15-i:18-i, i] = [5, 4, 1]
    frame[1:3, 3:13] = [[5]*10, [3]*10]
    frame[14:, 3:13] = [[3]*10, [1]*10]
    yield "find_crate_side", render(frame, OAK)
    lid = boards(0, 13)
    lid[2:5, :] = np.array([[5], [3], [1]])
    lid[11:14, :] = np.array([[4], [3], [1]])
    yield "find_crate_top", render(lid, OAK)

    case = boards(1, 9)
    case[6] = 5
    case[9] = 1
    case[10] = 4
    case[15] = 1
    stamp(case, 6, 7, "4553 3102 2101 .11.")
    yield "find_coffer_side", render(case, WALNUT)
    yield "find_coffer_top", render(boards(0, 7), WALNUT)
    iron = mottled(29)
    iron[:, :2] = [3, 1]
    for y in (1, 8, 12):
        stamp(iron, 0, y, "54 21")
    yield "find_coffer_band", render(iron, IRON)

    sack = streaks(19, 0, [2, 3, 4], [2, 6, 2])
    stamp(sack, 2, 7, """
        555454554554 222121221221 342343234323 233432434332 233422334342
        134323423331 123243333321 122333232221 011221122110""")
    yield "find_sack_side", render(sack, HIDE)
    knot = mottled(39)
    for i in range(2, 14):
        knot[i, i] = knot[i, 15-i] = 1
        knot[i-1, i] = knot[i-1, 15-i] = 5
    stamp(knot, 5, 5, ".5445. 541421 321531 .4521. 321.42 1....1")
    yield "find_sack_inside", render(knot, HIDE)

    clay = mottled(24)
    stamp(clay, 5, 5, "655554 543332 430021 430021 432221 322221")
    yield "find_urn_clay", render(clay, CLAY)
    # The crock parent maps #rim to every side of the pot, rows 6–15.
    jar = mottled(25)
    stamp(jar, 3, 6, """
        5555555444 3222222221 8989898987 6776677667 7667766777
        8888888887 4543333332 3433333322 2322222221 1111111110""")
    yield "find_urn_rim", render(jar, CLAY)


def wattle(upper: bool):
    # Stagger the weaving around three willow uprights. Continuous jambs.
    panel = streaks(5 if upper else 6, 1, [2, 3, 4], [2, 6, 1])
    panel[1::2] -= 1
    panel[::2, 3:13] += 1
    for i, x in enumerate((4, 8, 11)):
        for y in range(i % 2 * 2, 16, 4):
            panel[y:y+2, x:x+2] = [5, 2]
    panel[:, :3] = [4, 3, 1]
    panel[:, -3:] = [4, 2, 1]
    for y in ([0, 12] if upper else [1, 13]):
        panel[y:y+3, 2:14] = np.array([[4], [3], [1]])
        stamp(panel, 0, y, "665 233 554")
    if not upper:
        stamp(panel, 11, 3, ".01. 0561 0412 .11.")
    return render(panel, OAK)


LEGENDS = ROOT / "mods/exile-legends/src/main/resources/assets/exile_legends/textures/block"
ASH = "363638 48494a 60615f 787971 919288 aaa99c 515832 75793e 949547"


def graves():
    coffin = boards(1, 23)
    for x in (3, 11):
        stamp(coffin, x, 8, "51 31 21 31 31 21 21 11")
    yield "coffin_wood", render(coffin, WALNUT)
    lid = boards(0, 31)
    lid[:, 2:4] = [5, 2]
    lid[:, 12:14] = [4, 1]
    lid[1:3, 3:13] = np.array([[5], [1]])
    lid[13:15, 3:13] = np.array([[4], [1]])
    stamp(lid, 5, 4, "..54.. ..41.. .5413. 541421 134310 .1210. ..31.. ..10..")
    yield "coffin_lid", render(lid, WALNUT)

    # Leave the name field quiet. Implicit UVs put the crown at row 2
    # and the entire front of the two-pixel plinth at rows 14 and 15.
    head = mottled(48)
    head[5:12, 4:12] = 3
    stamp(head, 4, 4, "45555554 2......2")
    head[2, 4:12] = 5
    head[3, 2:14] = 4
    head[4:14, 2:4] = [5, 2]
    head[4:14, 12:14] = [2, 1]
    stamp(head, 2, 10, "7 86 767.6 67777")
    stamp(head, 10, 12, ".87 7676")
    yield "headstone_stone", render(head, ASH)
    foot = mottled(71)
    foot[14] = 4
    foot[15] = 1
    stamp(foot, 1, 13, "667..7 87676 .667")
    stamp(foot, 10, 14, "..787 .6766")
    yield "headstone_base", render(foot, ASH)


# Chipped kiln colours used in the Wayworks inn plans. Keep the fired body
# close to adjoining plain terracotta. Raised faces catch a pale slip.
CLAYS = {
    "orange": "74391f 884524 974e27 a95c2f b76a37 c78149 d49659",
    "yellow": "855021 996420 ab7324 bc862c cc9739 dcac50 ecbe69",
    "white": "99776b ac8a7e bc9c8e ccae9d dabdab e7d1bc f6e0ca",
    "brown": "38251e 4a3024 573927 65452e 785238 8b6345 a27a54",
    "red": "632c27 75342b 873a31 974537 a95242 bc6951 d28162",
    "blue": "31253e 3c304c 493a59 554465 655176 77648b 897ba2",
    "light_blue": "484362 545073 625f82 706d92 807da0 9492b1 abaac3",
}

# Relief punches. A score has a shadow and a catching edge inside the cut.
PUNCHES = {
    "chiseled": """
        .4555555554. 421111111124 12.455554.21 .1444444441. .5111441115. .5145145145.
        .5145145145. .1551441551. ..14411441.. ..15111151.. ...155551... ....1111....""",
    "circular": """
        ....1111.... ..11444411.. .14......51. .14..11..51. 14..1441..51 14.14..51.51
        14.15..51.51 14..1551..51 .15..55..51. .15......51. ..11555511.. ....5555....""",
    "curled": """
        .1111. .14441 145.41 14.151 15..51 .1555.""",
    "crossed": """
        14........51 .14......51. ..14....51.. ...14..51... ....1551.... ....5..4....
        ....4..5.... ....1551.... ...15..41... ..15....41.. .15......41. 15........41""",
}


def kiln(pattern: str, seed: int):
    if pattern == "cut":
        return surface(courses([(5, [10, 6], 0), (6, [8, 8], 5), (5, [7, 9], 1)]), seed)
    face = surface(grid(16), seed)
    if pattern == "curled":
        for y in (1, 8):
            for x in (1, 8):
                stamp(face, x, y, PUNCHES[pattern])
    else:
        stamp(face, 2, 2, PUNCHES[pattern])
    return face


WOODS = {
    "oak": "74512e 855f35 956e3f a7804d b58f59 c29e65 d6b67c",
    "birch": "977945 ab8e54 bea568 cdb477 d9c588 e5d398 f0dfab",
    "spruce": "46311f 563c25 66492d 765535 87633e 987549 ae8a5a",
    "mangrove": "482525 572c2b 67312e 763932 85443a 985344 ae654e",
    "dark_oak": "261a13 312114 3c2817 492f1c 573922 684729 7b5836",
}


def parquet(pattern: str, seed: int):
    if pattern == "vertical":
        panel = boards(0, seed)
        panel[panel == 0] = 1
        return panel
    # A 2:1 herringbone in diagonal coordinates. Each group of four
    # diagonals carries one pair of perpendicular planks. The two short
    # ends meet the next plank halfway along its length.
    pitch = 4 if pattern == "double_herringbone" else 8
    u, v = X + Y, X - Y
    lane = (u // pitch + v // pitch) % 4
    across = np.where(lane < 2, v, u) % pitch
    along = np.where(lane < 2, u, v) % pitch + (lane % 2) * pitch
    grain = streaks(seed, 1, [2, 3, 4], [2, 7, 1])
    panel = grain[across + (lane // 2) * pitch, along]
    panel[across == 1] = 4
    panel[(across == 0) | (along == 0)] = 1
    return panel


DUSK = "1b1822 27232d 332e38 3e3842 48424d 564f5b 674043 773236 8f3833"
PLUM = "342238 462d49 543657 634267 744e75 865d81"


def fortress():
    # Broken ashlar and tile derivatives retain the same joints as intact
    # neighbours. Stains wick down those joints instead of tinting the wall.
    ashlar = surface(courses([(5, [10, 6], 0), (6, [7, 9], 4), (5, [8, 8], 1)]), 64)
    tile = surface(grid(8), 17)
    yield "dark_stone", render(mottled(85), DUSK)
    yield "polished_dark_stone", render(surface(grid(16), 83), DUSK)
    yield "cobbled_dark_stone", render(surface(cells(32, 10), 47), DUSK)
    yield "dark_stone_bricks", render(ashlar, DUSK)
    yield "dark_stone_tiles", render(tile, DUSK)
    fractured = ashlar.copy()
    stamp(fractured, 4, 0, "....0 ...04 ..04 .04 .0 ..04 ..04 .04 04 0")
    stamp(fractured, 10, 11, "0 04 .04 ..04 ..04")
    yield "cracked_dark_stone_bricks", render(fractured, DUSK)
    cracked = tile.copy()
    stamp(cracked, 2, 4, "....0 ...04 ..04 ..0 .04 .0 04 0")
    stamp(cracked, 8, 2, "...0 ..04 .04 04 0")
    yield "cracked_dark_stone_tiles", render(cracked, DUSK)
    stained = ashlar.copy()
    stamp(stained, 3, 2, "6...6 .676676..6 67788777666 .67..77.6 ..7..76 ...6.7 .....6 .....6")
    stamp(stained, 0, 10, "77666 76 6")
    yield "bloody_dark_stone_bricks", render(stained, DUSK)
    crest = surface(grid(16), 52)
    stamp(crest, 2, 2, """
        54........54 451..54..451 245145514542 .1452112541. .1245005421. ..12500521..
        ...125521... ....2552.... ...452254... ..421..124.. .11......11. ............""")
    yield "chiseled_dark_stone_bricks", render(crest, DUSK)
    yield "purple_stone_bricks", render(surface(courses([(8, [9, 7], 5), (8, [8, 8], 1)]), 30), PLUM)
    yield "purple_stone_tiles", render(surface(grid(8), 37), PLUM)


WEB = "798087 979d9b b9bcb3 d7d6c8"
WEBS = {
    "hanging_cobweb": """
        2....3...1....23 .13..2...1..12.2 .1.222..1.12..2. .1...11222...2..
        ..1..2..1.112... ..1.1..2...1.... ...12..2..1..... ...1.112.1......
        ....1.21.1...... ....1.1.1....... ....11..1....... .....1..........
        .....1.......... .....0..........""",
    "dense_cobweb": """
        3....2........23 .2...2......13.. ..212.1...22..2. ..1.222..2.1.1..
        ..1..1212..11... 2.1..2.2222...12 .23222121.1222.. ..1..122221.1...
        ..1.12.2.1..1... ..121..2.1..1... .21.211..1.12... 2...1..1221..2..
        ...1..1..1.12.2. ..2...1...1..12. .2...1....1...12 3...1......2...2""",
}
BOOKS = OAK + " 372322 642f28 9b4a36 425553 687664 b38c4e d2b779 a2a49b d9dacd"


def shelves():
    # Slightly uneven leather spines, folded page edges and empty bays.
    for name, rows in {
        "ancient_oak_bookshelf": """
            777777777777 7b77c77777a7 7a87d79a97b7 7ad7978c87a7 7ac7978987a7
            777777777777 77d77778a777 7ab7a779b7c7 7987b7adb7d7 7987a78a87c7""",
        "dusty_bookshelf": """
            777777777777 77777bd77b77 7ac778b7ad77 78d998a7bd77 78c888a7ab77
            777777777777 77bb87777777 77ad979a8c77 7a8b87b8ad77 78ab87898c77""",
        "cubed_oak_webbed_bookshelf": """
            fee77a1777ef eef77a177fe7 7e7e7a17fe7e 7e77ea1e77e7 e7777a177e77
            77777a17777e 7d777a1777ee 7b977a177e7e 7a877a17e7fe 7a877a1e7e77""",
    }.items():
        case = boards(1, 27)
        case[:, 0:2] = [4, 2]
        case[:, -2:] = [3, 1]
        lines = rows.split()
        for start, run in [(2, lines[:5]), (9, lines[5:])]:
            stamp(case, 2, start, " ".join(run))
            case[start-1, 2:14] = 2
            case[start+5, 2:14] = 4
        if name == "dusty_bookshelf":
            stamp(case, 2, 7, "ee..e....eee")
            stamp(case, 2, 14, ".ee.ee..eee")
        yield name, render(case, BOOKS)


def sprites() -> Iterator[tuple[Path, Image.Image]]:
    for folder, family in [(WILD / "trap", traps), (CORE, finds), (LEGENDS, graves)]:
        for name, image in family():
            yield folder / f"{name}.png", image
    for half in ("top", "bottom"):
        yield CORE / f"wattle_door_{half}.png", wattle(half == "top")
    chipped = OVERRIDES / "chipped/textures/block"
    for i, (color, ramp) in enumerate(CLAYS.items()):
        tile = color + "_terracotta"
        for j, pattern in enumerate([*PUNCHES, "cut"]):
            yield chipped / tile / f"{pattern}_{tile}.png", render(kiln(pattern, 80 + i*5 + j), ramp)
    for i, (species, ramp) in enumerate(WOODS.items()):
        planks = species + "_planks"
        patterns = ["double_herringbone" if species == "dark_oak" else "herringbone"]
        if species in {"oak", "birch", "spruce"}:
            patterns.append("vertical")
        for pattern in patterns:
            yield chipped / planks / f"{pattern}_{planks}.png", render(parquet(pattern, 42+i), ramp)
    for name, image in fortress():
        yield OVERRIDES / "vampirism/textures/block" / f"{name}.png", image
    for name, pattern in WEBS.items():
        yield chipped / "cobweb" / f"{name}.png", draw(pattern, WEB, hanging=True)
    for name, image in shelves():
        yield chipped / "bookshelf" / f"{name}.png", image


if __name__ == "__main__":
    sync(sprites(), check=check_mode(__doc__))
