"""Reversible finish groups inherit the exact bill of the original block."""
import json
from pathlib import Path

SOURCE = Path(__file__).with_name("finish_groups.json")
COLORS = ("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
          "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black")


def extend(bills):
    def put(key, row):
        if key in bills and bills[key] != row:
            raise ValueError("conflicting finish " + key)
        bills[key] = row

    def stock(key, base, n=1):
        put("minecraft:" + key, {s: x * n for s, x in bills["minecraft:" + base].items()})

    stock("sandstone", "sand", 4)
    stock("smooth_stone", "stone")
    stock("bricks", "brick", 4)
    # Water content in mB. Include the shell exactly once for filled buckets.
    put("fluid/minecraft:water", {"H": 2, "O": 1})
    put("minecraft:water_bucket", {**bills["minecraft:bucket"], "H": 2000, "O": 1000})
    put("minecraft:ice", {"H": 2000, "O": 1000})
    stock("packed_ice", "ice", 9)
    stock("blue_ice", "packed_ice", 9)
    # Dye is a finishing input. The recovered substrate excludes spent pigment.
    for color in COLORS:
        for form, base in (("stained_glass", "glass"), ("stained_glass_pane", "glass_pane"),
                           ("terracotta", "terracotta"), ("glazed_terracotta", "terracotta")):
            stock(color + "_" + form, base)
    for key in list(bills):
        if key.startswith("minecraft:") and key.endswith("_planks"):
            name = key.split(":")[1].removesuffix("_planks")
            stock(name + "_door", name + "_planks", 2)
            stock(name + "_trapdoor", name + "_planks", 3)
    for base, members in json.loads(SOURCE.read_text())["groups"].items():
        if base in bills:
            for key in members:
                put(key, bills[base])
