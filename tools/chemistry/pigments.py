"""Retained pigment and plant stock, in the same game units as masonry."""
from finishes import COLORS
from timber import batch


def extend(bills):
    def put(name, row):
        key = "minecraft:" + name
        if not row or key in bills and bills[key] != row:
            raise ValueError("missing or conflicting pigment stock " + key)
        bills[key] = row

    def mix(name, count=1, **inputs):
        put(name, batch({"minecraft:" + k: v for k, v in inputs.items()}, count, bills))

    # Model carbon black, calcite, a mineral blue, and organic chromophores.
    # Gray must also be obtainable by milling pure charcoal.
    blue = dict(Na=6, Ca=2, Al=6, Si=6, O=24, S=2)
    put("blue_dye", blue)
    put("white_dye", dict(Ca=4, C=4, O=12))
    put("black_dye", dict(C=16))
    put("gray_dye", dict(C=8))
    put("red_dye", dict(C=15, H=11, O=6))
    put("yellow_dye", dict(C=15, H=10, O=7))
    put("green_dye", dict(C=55, H=72, O=5, N=4, Mg=1))
    put("brown_dye", dict(C=15, H=14, O=6))
    # The three-input light gray recipe supplies less carbon black per
    # portion, while gray plus white supplies less calcite.
    put("light_gray_dye", dict(C=6, Ca=2, O=6))
    for name, left, right in (("cyan", "blue", "green"), ("light_blue", "blue", "white"),
                              ("lime", "green", "white"), ("orange", "red", "yellow"),
                              ("pink", "red", "white"), ("purple", "red", "blue")):
        mix(name + "_dye", 2, **{left + "_dye": 1, right + "_dye": 1})

    # Blue + red + pink pays only 1/6 white per magenta. Purple + pink
    # pays only 1/4 blue. Retain the common portion of each pigment.
    mix("magenta_dye", 12, blue_dye=3, red_dye=6, white_dye=2)

    put("ink_sac", dict(C=160, H=240, O=112, N=16))
    for seed in ("beetroot_seeds", "wheat_seeds"):
        put(seed, dict(C=48, H=80, O=40, N=4, S=1))
    # A plant unit includes organic tissue, magnesium and calcium salts.
    # Blue-bearing flowers also supply the mineral fraction of their dyes.
    mineral = {"cornflower", "blue_orchid", "allium", "lilac", "peony", "pitcher_plant"}
    large = {"large_fern", "peony", "sunflower", "lilac", "pitcher_plant", "rose_bush"}
    plants = """dandelion pink_petals wither_rose beetroot poppy torchflower orange_tulip
        sea_pickle azure_bluet blue_orchid cocoa_beans red_tulip cornflower cactus
        lily_of_the_valley pink_tulip allium oxeye_daisy white_tulip fern"""
    for name in sorted(large | set(plants.split())):
        tissue = dict(C=384, H=640, O=384, N=24, Mg=4, Ca=24)
        if name in mineral:
            for s, n in blue.items():
                tissue[s] = tissue.get(s, 0) + 2 * n
        if name == "wither_rose":
            tissue["Rs"] = 8
        if name in ("sea_pickle", "torchflower"):
            tissue["P"] = 8
        if name in ("torchflower", "fern", "large_fern", "beetroot"):
            tissue["S"] = 4
        put(name, {s: n * (2 if name in large else 1) for s, n in tissue.items()})

    # Recolouring discards spent dye and retains the original article.
    mix("candle", honeycomb=1, string=1)
    for color in COLORS:
        mix(color + "_bed", oak_planks=3, **{color + "_wool": 3})
        mix(color + "_banner", stick=1, **{color + "_wool": 6})
        mix(color + "_candle", candle=1)
