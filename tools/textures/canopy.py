"""Native bark, end grain and foliage. Run canopy.py --check for parity.

The orchard scions are the leaves of grafted Dynamic Trees. Fruit hangs
separately. Pattern fragments wrap on both axes so no blade gets clipped
at a block edge. The stamps describe blade size, venation and direction.
"""
from collections.abc import Iterator
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image

from depths import OVERRIDES, WILD, check_mode, sync
from designs_fruitwoods import ridges
from pixel_style import Canvas, clumps, rings, rng, streaks

BLOOM = OVERRIDES / "bloomingnature/textures/block"
MEADOW = OVERRIDES / "meadow/textures/block"
UNDER = OVERRIDES / "undergarden/textures/block"
DEEP = OVERRIDES / "deeperdarker/textures/block"

# Values are relative to the exposure of a whole shoot. A darker blade
# behind its neighbours keeps its lit edge and shaded underside.
BLADES = {
    "heart": (".43. 5432 3421 .21.", "..4 .543 3421 .21"),
    "broad": (".44.. 54332 34321 2321. .21..", "..43 .543 3432 2321 .21."),
    "rib": ("..43 .5432 .3421 3421. 231.. 21...", "..4. .542 3421 231. .1.."),
    "round": (".43. 5432 3321 .21.", ".43 542 321"),
    "spear": ("...5 ..43 .431 321. 21..", "..4 .53 431 32. 1.."),
    "lobed": ("..4.. 4.53. 34324 .4321 3212. 1..1.", ".4.. .534 3421 .21. 21.."),
    "fern": ("4..4 32.3 .331 432. .32. 21..", "4.4 332 .21 43. 21."),
    "needle": ("..4 .43 352 23. .32 .1.", ".4. 432 .31 32. .1."),
    "palm": ("..43 .431 .32. 43.. 32.. 21.. 1...", ".54 .43 32. 32. 21. 1.."),
    "drop": (".43 543 331 .21 .2.", ".4 53 32 21"),
}

# Stable seeds keep each scion independent of additions to the orchard.
ORCHARD = {
    "apricot": (11, "heart", "28371b 394d21 536628 738634 96a447 b7bc5a"),
    "breadfruit": (4046, "lobed", "1e351b 314c22 456b2b 5c8833 7ca647 a8c967"),
    "candlenut": (4560, "heart", "243d2b 365840 4a7150 638963 84a776 b7c993"),
    "gooseberry": (547, "lobed", "203a1d 375322 537528 6c9136 8aab4c accb63"),
    "grapefruit": (4079, "round", "1b361c 285122 3b6e26 50892e 72a83f 9fc45c"),
    "guava": (66, "rib", "253e20 3d5621 526e27 708933 8ca648 b2c364"),
    "jackfruit": (2089, "broad", "19361e 294d24 36632b 4d7c33 679540 90b959"),
    "lime": (1094, "heart", "25391a 344f1c 506d20 6d8b26 8daa34 b1c850"),
    "nutmeg": (4123, "spear", "19301e 25492b 376131 52803e 759d4a 9abe62"),
    "olive": (2625, "spear", "2d392c 404f3a 596948 76835d 96a079 b4bc93"),
    "papaya": (2636, "lobed", "263919 3f5520 5f7428 7f942d 9bb33d c2ce5e"),
    "pawpaw": (2144, "broad", "233b1f 355326 4c722a 689238 85ad4b a9c762"),
    "plum": (4670, "round", "173022 294935 40644a 578055 749c66 9abe83"),
    "rambutan": (3172, "fern", "1e381a 345321 4b6e26 688937 87a947 acc55a"),
    "soursop": (3183, "rib", "1b3317 2b4a1e 406328 577b2e 769636 99b54a"),
    "starfruit": (176, "drop", "293618 41501c 5d6b24 7b892b 96a339 b6c04c"),
    "tamarind": (4211, "fern", "2a3819 42511f 606e23 7e862d 9a9e3d bbbc53"),
}

WILD_LEAVES = {
    BLOOM: {
        "aspen": (705, "heart", "73431c 985722 b67223 d08e2a e7b436 f7d569"),
        "baobab": (2720, "lobed", "303319 474923 60602a 777937 949546 b5b361"),
        "chestnut": (2723, "rib", "273116 3a471c 525e24 717d34 909944 b1b35e"),
        "cypress": (2726, "needle", "192e18 25431d 365923 4e712c 648539 85a24b"),
        "ebony": (4742, "round", "142819 1d3720 284b28 386132 50763e 6b9251"),
        "fan_palm": (1727, "palm", "283919 40521d 586d22 768b2e 95a93f b7c759"),
        "fir": (4245, "needle", "182b1a 233d23 344e27 475f2c 607842 7c9255"),
        "larch": (2740, "needle", "77391c 954b20 b76324 d2822f e6a440 f4cc63"),
        "orange": (731, "heart", "73291a 97341c b84a21 d26929 e78932 f5b451"),
        "swamp_cypress": (4758, "drop", "202e1e 33452a 495932 627139 79894b 93a65a"),
        "swamp_oak": (1743, "lobed", "28351b 3b4920 505f28 687831 839143 a1ac58"),
    },
    MEADOW: {
        "pine": (1750, "needle", "0e2618 163722 21482b 305d32 44763b 618d4d"),
        "yellow_pine": (4268, "needle", "644322 886025 a68030 c69a3b e1b74f eed77e"),
    },
    UNDER: {
        "grongle": (754, "drop", "0e2b16 16401c 205922 30782a 4a9232 72af45"),
        "smogstem": (3272, "rib", "081723 0d2532 123443 194556 255e68 3c797c"),
        "wigglewood": (2772, "heart", "542532 782c3c a13b4b c44e58 df6c6e f59685"),
    },
}


def leaves(seed: int, form: str, palette: str, *, snowy=False) -> Image.Image:
    c = Canvas("leaf")
    c.clear(np.ones((16, 16), bool))
    random = rng(seed)
    target = {"needle": 153, "palm": 187, "broad": 183, "spear": 155}.get(form, 168)
    anchors = []
    for _ in range(48):
        # Among a few candidates choose the farthest from previous shoots,
        # measuring across the seam too. Avoid window-sized repeating gaps.
        candidates = random.integers(0, 16, (6, 2))
        point = candidates[0]
        if anchors:
            delta = np.abs(candidates[:, None] - anchors)
            distance = np.minimum(delta, 16-delta)
            point = candidates[np.argmax((distance ** 2).sum(axis=2).min(axis=1))]
        anchors.append(point)
        x, y = point
        for side in (-1, 1):
            offset = random.integers(-1, 2)
            blade = random.choice(BLADES[form]).split()
            lift = random.choice([-1, -1, 0, 0, 1])
            for j, line in enumerate(blade):
                for i, ink in enumerate(line):
                    if ink != ".":
                        point = (y+j+offset) % 16, (x+side*i) % 16
                        c.idx[point] = np.clip(int(ink)+lift, 0, 5)
                        c.alpha[point] = 255
        if np.count_nonzero(c.alpha) >= target:
            break
    if snowy:
        # Snow sits on exactly the same sprays, where their upper edge is exposed.
        cap = (c.alpha != 0) & (np.roll(c.alpha, 1, 0) == 0)
        c.set(cap, 0, "snow")
        c.set(cap & (np.roll(cap, 1, 1) | np.roll(cap, -1, 1)), 1, "snow")
    return c.render({"leaf": palette.split(), "snow": ["adbfba", "e4eeee"]})


@dataclass(frozen=True)
class Timber:
    seed: int
    bark: str
    wood: str
    widths: tuple[int, ...]
    breaks: tuple[int, int] | None = None
    fissure: int = 1


TREES = {
    BLOOM: {
        "aspen": Timber(5, "655748 91816b b6a88e cec5aa e0d9bf f3edd5 fff9de", "91784c ab905d bfa772 d6c08d e7d5a5 f8e9bc fff6d3", (6, 5, 5)),
        "baobab": Timber(12, "413529 514337 655340 796550 8a775f 9b896d b29b7d", "522e18 693e1c 804e28 965f33 ac743f bf8b51 d4a16a", (6, 4, 6), (3, 6), 3),
        "chestnut": Timber(15, "241710 352218 432d1e 553824 66462d 785537 906942", "583620 74482b 905c38 ab7248 c38b5d d5a373 e7c091", (4, 3, 5, 4), (6, 10)),
        "cypress": Timber(18, "2e211a 412b23 53382f 67463a 785343 8f6552 a97c65", "825330 966439 ae7947 c99059 dfa770 ebbe8e f3cfa6", (5, 5, 3, 3), None, 2),
        "ebony": Timber(21, "100e0c 1c1613 251e19 30261f 392e27 493a2c 574636", "170f0e 231917 31221d 3b2c23 4a382f 5c4939 745c43", (4, 4, 5, 3), (3, 6)),
        "fir": Timber(24, "241915 31231c 413024 503c2b 614932 715739 896e4c", "47251e 593126 6a3d2d 824f38 975f45 ad7551 ca9168", (3, 5, 3, 5), (7, 11)),
        "larch": Timber(27, "2c1a15 3f2319 552d1c 673b23 7c4b2b 8c5a34 a16b41", "5f4426 755633 896839 9c7942 b39052 c7a766 dcc282", (5, 4, 4, 3), (3, 7)),
        "swamp_cypress": Timber(30, "2d1e16 422a20 553526 654431 76533b 896448 977354", "463921 594828 706032 87763e 9f8e50 b29f60 c9b778", (6, 4, 3, 3), (7, 12), 2),
        "swamp_oak": Timber(33, "241a14 32231b 442f24 553b2c 644634 77543c 88684c", "563321 714429 875333 996340 af7a53 c99566 d9af80", (4, 5, 3, 4), (4, 9)),
    },
    MEADOW: {
        "pine": Timber(39, "291614 3c201b 512d23 62392c 744838 895949 a36d56", "4d2d1b 653d23 7d4e2c 926238 ab7845 c38d56 d1a572", (5, 3, 5, 3), (4, 8)),
    },
    UNDER: {
        "grongle": Timber(42, "201d10 302d1b 3e3d24 535131 69643e 807d4d 989556", "393621 504b2e 645f39 7b7748 918e56 a9a570 bfbd87", (4, 3, 4, 5), (6, 11)),
        "smogstem": Timber(45, "151b1e 20272c 293439 353f46 444e54 566068 67737a", "1d2c2f 2c3e3f 3d4f4f 4e6160 607471 738581 899e92", (5, 6, 5), (5, 7), 2),
        "wigglewood": Timber(48, "201510 302018 402b1d 4d3526 60432e 724f36 895f44", "4c2d1c 603b25 714b2d 895d38 9f734b b59062 ccaa7e", (3, 5, 4, 4), (4, 9)),
    },
    DEEP: {
        "echo": Timber(51, "222331 313140 404052 504e62 605d72 716d85 85809b", "4e654f 698164 859c78 9fb68f bbcdab d2e1bb e8f4d3", (6, 4, 6), (6, 10), 2),
    },
}



def timber(spec: Timber, paper: bool) -> tuple[Image.Image, Image.Image]:
    ramps = {"bark": spec.bark.split(), "wood": spec.wood.split()}
    if paper:
        side = Canvas("bark")
        side.idx = streaks(spec.seed, 1, [3, 4, 5], [2, 5, 2])
        for x, y, length in [(2, 2, 4), (10, 4, 3), (5, 7, 3), (14, 10, 4), (4, 13, 5), (12, 15, 2)]:
            cols = np.arange(x, x+length) % 16
            side.idx[y, cols] = 2
            side.idx[y, cols[1:]] = 0
            side.idx[(y+1) % 16, cols] = 5
    else:
        side = ridges("bark", spec.seed, list(spec.widths), spec.breaks, spec.fissure)
    # A thumbnail of the trunk's bark stays around the cut face. Offset
    # the pith, varying the radius and spacing independently of the bark.
    grain = Canvas("wood")
    seed = spec.seed
    distance = rings(7 + (seed % 5) / 4, 7 + (seed % 7) / 6, 3 + seed % 4)
    grain.idx = np.take([2, 4, 3, 2, 4, 4, 2, 5], np.minimum(distance.astype(int), 7))
    grain.shift(clumps(seed, [0, 1], [5, 1]) == 1, -1)
    rim = rings(7.5, 7.5, 6)
    grain.set(rim > 6.5, side.idx, "bark")
    grain.set(rim > 7.8, 1, "bark")
    return side.render(ramps), grain.render(ramps)


def sprites() -> Iterator[tuple[Path, Image.Image]]:
    for root, group in [(WILD, ORCHARD), *WILD_LEAVES.items()]:
        for species, rule in group.items():
            yield root / f"{species}_leaves.png", leaves(*rule)
    yield BLOOM / "snowy_fir_leaves.png", leaves(*WILD_LEAVES[BLOOM]["fir"], snowy=True)
    for root, group in TREES.items():
        for species, spec in group.items():
            side, end = timber(spec, species == "aspen")
            yield root / (species + ("_log.png" if root == DEEP else "_log_side.png")), side
            yield root / (species + ("_log_end.png" if root == UNDER else "_log_top.png")), end


if __name__ == "__main__":
    sync(sprites(), check=check_mode(__doc__))
