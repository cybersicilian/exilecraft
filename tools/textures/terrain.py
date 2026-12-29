"""Native host rock, mineral, moss and ground faces. Run with --check.

Each ore is a single opaque atlas sprite on its mod's existing model.
Use the ore_look grains in these slots too, with the actual stone beneath.
"""
from collections.abc import Iterator
from dataclasses import dataclass
import json
from pathlib import Path

import numpy as np
from PIL import Image

from canopy import BLOOM, MEADOW, UNDER, DEEP
from depths import check_mode, draw, sync
from designs_ores import ore_face
from ore_grains import grains, paint
from pixel_style import Canvas, cells, clumps, streaks

RAMPS = json.loads(Path(__file__).with_name("families.json").read_text())["ramps"]


@dataclass(frozen=True)
class Rock:
    folder: Path
    seed: int
    habit: str
    palette: str
    ores: str = ""
    prefix: str = ""


COMMON = "coal copper diamond emerald gold iron lapis redstone"
ROCKS = {
    "cragstone": Rock(BLOOM, 201, "beds", "494541 565351 635f5a 706d66 7c7971 8c887e", "coal copper emerald gold iron"),
    "limestone": Rock(MEADOW, 206, "beds", "595342 67634e 77725b 88836a 999275 a8a184", COMMON + " salt_0 salt_1", "alpine"),
    "depthrock": Rock(UNDER, 211, "plates", "111a14 192419 213021 2a3826 35452e 41543a", "cloggrum coal diamond gold iron regalium utherium"),
    "shiverstone": Rock(UNDER, 216, "vein", "273238 343f45 404e53 4c5c60 596b6d 6c7b7c", "cloggrum coal diamond froststeel iron regalium utherium"),
    "dreadrock": Rock(UNDER, 221, "plates", "080d0b 0f1712 141e17 1c281d 263426 344332", "rogdorium utherium"),
    "tremblecrust": Rock(UNDER, 226, "vein", "453437 554143 664f50 775f5c 866f68 997f73", "utherium"),
    "gloomslate": Rock(DEEP, 231, "beds", "100e12 1c1517 261c1c 322523 40302b 4e403a", COMMON),
    "sculk_stone": Rock(DEEP, 236, "beds", "04141a 071e24 0b2930 10363d 15444b 205157", COMMON),
    "slate": Rock(BLOOM, 241, "beds", "79492f 905937 a26742 b6764b c7895b d59d6c"),
    "laterit": Rock(BLOOM, 246, "plates", "642f25 76392b 854532 98543d aa644a b87858"),
    "marlstone": Rock(BLOOM, 251, "vein", "796652 917e66 a39079 b8a58d cbbba0 ded0b5"),
    "travertin": Rock(BLOOM, 256, "pores", "5b442e 72573a 8a6e4e 9c805e b19671 c9ae86"),
}
WEATHERED = ("slate", "laterit", "marlstone", "travertin")


def stone(rock: Rock) -> Canvas:
    # Use small, broken lenses. Avoid a full-width stripe at the repeat.
    seed = rock.seed
    c = Canvas("host")
    c.idx = clumps(seed, [1, 2, 3, 4], [1, 4, 5, 1], grain=2)
    if rock.habit == "beds":
        bed = streaks(seed + 1, 1, [-1, 0, 1], [1, 5, 1], run=(2, 5))
        c.idx = np.clip(c.idx + bed, 0, 5)
    elif rock.habit == "plates":
        labels, border = cells(seed + 1, 7)
        c.shift(border & (c.idx < 3), -1)
        c.shift((labels % 3 == 1) & (c.idx > 2), 1)
    elif rock.habit == "vein":
        y, x = np.indices((16, 16))
        vein = (y + x + clumps(seed+2, [0, 1], [1, 2], grain=3)) % 8
        c.shift((vein == 0) & (c.idx >= 2), 1)
        c.shift((vein == 1) & (c.idx < 3), -1)
    elif rock.habit == "pores":
        pores = clumps(seed + 1, [0, 1], [15, 1], grain=0).astype(bool)
        c.shift(pores, -2)
        c.shift(np.roll(pores, 1, 0), 1)
    else:
        raise ValueError(rock.habit)
    return c


# The dimension ores have their own crystal habits. Salt occurs as two
# alternating textures in the same limestone. Keep its faces chalk white.
MINERALS = {
    "cloggrum": (781, 7, (0.78, 1.42), "47332c 634b3e 816656 9c8167 b8a084 d9c7a9"),
    "froststeel": (783, 7, (1.45, 0.77), "354563 51658b 768ab1 9faed3 c3d9ef ecf9ff"),
    "regalium": (785, 6, (1.15, 1.1), "673318 9a4e1a c7772d e29d44 f2c768 fff1bc"),
    "utherium": (787, 8, (1.55, 0.68), "350b19 600f24 881833 b82c43 ed6160 ffab88"),
    "rogdorium": (789, 6, (0.74, 1.65), "23374e 385678 527fa0 73a5bf a0cbd6 e3eeea"),
    "salt_0": (791, 6, (1.0, 1.0), "867b67 9e967e bcb8a3 d8d7c7 e9ebe1 fffdf3"),
    "salt_1": (793, 6, (1.0, 1.0), "867b67 9e967e bcb8a3 d8d7c7 e9ebe1 fffdf3"),
}


def mineral(name: str) -> Canvas:
    if name not in MINERALS:
        return ore_face(name)
    seed, count, stretch, _ = MINERALS[name]
    c = Canvas(name)
    c.alpha.fill(0)
    paint(c, grains(seed, count=count, stretch=stretch, radius=(1.05, 1.8)), name, seed+1)
    return c


def deposit(rock: Rock, ore: str) -> Image.Image:
    c = stone(rock)
    grains_layer = mineral(ore)
    mask = grains_layer.alpha > 0
    c.idx[mask] = grains_layer.idx[mask]
    c.mat[mask] = grains_layer.mat[mask]
    palette = {**RAMPS, "host": rock.palette.split()}
    if ore in MINERALS:
        palette[ore] = MINERALS[ore][-1].split()
    if ore == "coal" and rock.folder in (UNDER, DEEP):
        # A cool graphite cleavage is visible on both blue and green rocks.
        palette["coal"] = "07080b 101217 1d2027 383944 646579 979aae".split()
    if ore in {"copper", "iron"} and rock.folder in (BLOOM, MEADOW):
        # Split the warm midtones from similarly light limestone.
        c.shift(mask & (grains_layer.idx <= 2), -1)
    return c.render(palette)


def ore_name(host: str, ore: str) -> str:
    if ore.startswith("salt_"):
        return "alpine_salt_ore_" + ore[-1]
    return f"{ROCKS[host].prefix or host}_{ore}_ore"


FOREST = "333b21 444c29 565e30 69723b 808947 9da056"
FEN = "263414 33441a 405522 52672b 687d34 879646"


def moss(seed: int, palette: str, rock: Rock | None = None) -> Image.Image:
    c = stone(rock) if rock else Canvas("moss")
    rise = clumps(seed, [0, 1, 2, 3], [4, 3, 2, 1], grain=3)
    patch = rise > 1 if rock else np.ones((16, 16), bool)
    flecks = clumps(seed+1, [0, 1, 2], [3, 5, 1])
    c.set(patch, rise+flecks, "moss")
    c.shift(patch & (np.roll(rise, 1, 0) < rise), 1, hi=5)
    return c.render({"moss": palette.split(), "host": rock.palette.split() if rock else []})


# Surface pebbles use one horizontal quad. Each rock gets one clear lit
# edge, a broad midtone, then a narrow contact shadow along its foot.
PEBBLES = [
    """................ .........54 ........5432 ........3210 .........00
       ...443 ...532..54 ...210.4321 ........10
       ................ ............43 ...........521 ............10""",
    """................ ................ ....54 ....421 ....10.......4 ............31
       .........5..0 ........432 ........210 ...43
       ..5321......54 ...110.....432 ...........110""",
    """................ ...........54 ..........5432 ..........3210 ..54.......00
       .4321......4 ..110.....31 ..........0 .....54
       ....4321.....43 .....110.....10""",
]


EARTH = "16170e 262419 36321f 443f2b 554c35 70634a"
ECHO = "10112e 171a3d 23294f 2f345e 3d4672 4f5c84"
SCULK = "064452 086072 0a8390 18a6a7 42c6bc 81dfce"


def ground():
    # Coarse soil shares the full bed of the plain variant. Inclusions
    # change, so the transition doesn't redraw the underlying earth.
    dirt = Canvas("soil")
    dirt.idx = clumps(408, [1, 2, 3, 4], [2, 6, 4, 1])
    yield UNDER / "deepsoil.png", dirt.render({"soil": EARTH.split()})
    stones = grains(712, count=9, radius=(0.9, 1.5))
    paint(dirt, stones, "grit", 713, rim=0)
    yield UNDER / "coarse_deepsoil.png", dirt.render({
        "soil": EARTH.split(), "grit": "21221d 31312a 464436 565341 64634e 828166".split()})
    soil = Canvas("soil")
    soil.idx = clumps(507, [1, 2, 3, 4], [2, 6, 4, 1])
    soil.shift(clumps(508, [0, 1], [7, 1], grain=0) == 1, 1)
    yield DEEP / "echo_soil.png", soil.render({"soil": ECHO.split()})

    yield DEEP / "blooming_moss_block.png", moss(512, SCULK)
    yield DEEP / "blooming_sculk_stone_top.png", moss(518, SCULK)
    rock = ROCKS["sculk_stone"]
    bank = stone(rock)
    fringe = np.array([5, 4, 6, 8, 6, 5, 4, 4, 5, 6, 5, 7, 8, 5, 4, 5])
    depth = fringe - np.arange(16)[:, None]
    bank.set(depth > 0, clumps(518, [2, 3, 4], [2, 5, 2]), "moss")
    bank.shift(depth == 1, -2)
    bank.shift(depth == 0, -1)
    yield DEEP / "blooming_sculk_stone.png", bank.render({
        "host": rock.palette.split(), "moss": SCULK.split()})

    # Soft depressions in pale sand. Keep their lips broken so that
    # quicksand doesn't form a repeating bullseye at biome scale.
    sand = Canvas("sand")
    sand.idx = clumps(569, [2, 3, 4], [2, 6, 2])
    hollows = clumps(570, [0, 1], [3, 1], grain=4).astype(bool)
    sand.shift(hollows & ~np.roll(hollows, 1, 0), -2)
    sand.shift(hollows & ~np.roll(hollows, -1, 0), 1)
    yield BLOOM / "quicksand.png", sand.render({
        "sand": "af955c c5af73 d7c38c e1d19e eddfaf f6edc6".split()})


def sprites() -> Iterator[tuple[Path, Image.Image]]:
    yield from ground()
    for name, rock in ROCKS.items():
        yield rock.folder / f"{name}.png", stone(rock).render({"host": rock.palette.split()})
        for ore in rock.ores.split():
            yield rock.folder / (ore_name(name, ore) + ".png"), deposit(rock, ore)
        if name in WEATHERED:
            yield BLOOM / f"mossy_{name}.png", moss(rock.seed+7, FOREST, rock)
    yield BLOOM / "forest_moss.png", moss(337, FOREST)
    yield BLOOM / "fen_moss.png", moss(349, FEN)
    for i, art in enumerate(PEBBLES):
        yield BLOOM / f"pebbles_{i}.png", draw(art, "343232 4b4946 666361 817d76 9c9489 bbb2a3", hanging=True)


if __name__ == "__main__":
    sync(sprites(), check=check_mode(__doc__))
