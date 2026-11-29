#!/usr/bin/env python3
"""Writes the crafting stump's per-wood assets and data into mods/exile-core; prints the block names' lang entries.

    python3 mods/exile-core/tools/gen_crafting_stumps.py <repo root>

A new wood: add it here and to CraftingRegistry.WOODS, run this, and add the printed lang lines to en_us.json.
"""
import json, os, sys

ROOT = sys.argv[1]
RES = os.path.join(ROOT, "mods/exile-core/src/main/resources")
A = os.path.join(RES, "assets/exile_core")
D = os.path.join(RES, "data/exile_core")

# wood: (log ingredient tag, side texture, end texture, mod condition, display name)
V = "minecraft:block/"
WOODS = {
    "oak": ("minecraft:oak_logs", V + "oak_log", V + "oak_log_top", None, "Oak"),
    "spruce": ("minecraft:spruce_logs", V + "spruce_log", V + "spruce_log_top", None, "Spruce"),
    "birch": ("minecraft:birch_logs", V + "birch_log", V + "birch_log_top", None, "Birch"),
    "jungle": ("minecraft:jungle_logs", V + "jungle_log", V + "jungle_log_top", None, "Jungle"),
    "acacia": ("minecraft:acacia_logs", V + "acacia_log", V + "acacia_log_top", None, "Acacia"),
    "dark_oak": ("minecraft:dark_oak_logs", V + "dark_oak_log", V + "dark_oak_log_top", None, "Dark oak"),
    "mangrove": ("minecraft:mangrove_logs", V + "mangrove_log", V + "mangrove_log_top", None, "Mangrove"),
    "cherry": ("minecraft:cherry_logs", V + "cherry_log", V + "cherry_log_top", None, "Cherry"),
    "crimson": ("minecraft:crimson_stems", V + "crimson_stem", V + "crimson_stem_top", None, "Crimson"),
    "warped": ("minecraft:warped_stems", V + "warped_stem", V + "warped_stem_top", None, "Warped"),
    "bamboo": ("minecraft:bamboo_blocks", V + "bamboo_block", V + "bamboo_block_top", None, "Bamboo"),
    # Redwood's own blocks use mangrove's log textures until its art lands; the stump follows them.
    "redwood": ("exile_wilderness:redwood_logs", V + "mangrove_log", V + "mangrove_log_top", "exile_wilderness", "Redwood"),
}


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


# The shared model: a 14x12x14 log section; the grid is drawn on top by the block entity renderer.
side = lambda: {"uv": [1, 4, 15, 16], "texture": "#side"}
write(os.path.join(A, "models/block/crafting_stump.json"), {
    "parent": "minecraft:block/block",
    "textures": {"particle": "#side"},
    "elements": [{
        "from": [1, 0, 1], "to": [15, 12, 15],
        "faces": {
            "down": {"uv": [1, 1, 15, 15], "texture": "#end", "cullface": "down"},
            "up": {"uv": [1, 1, 15, 15], "texture": "#end"},
            "north": side(), "south": side(), "west": side(), "east": side(),
        },
    }],
})

lang = {}
for wood, (tag, side_tex, end_tex, mod, name) in WOODS.items():
    block = f"{wood}_crafting_stump"
    bid = f"exile_core:{block}"
    write(os.path.join(A, f"blockstates/{block}.json"), {"variants": {
        f"facing={f}": ({"model": f"exile_core:block/{block}"} | ({"y": y} if y else {}))
        for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))
    }})
    write(os.path.join(A, f"models/block/{block}.json"), {
        "parent": "exile_core:block/crafting_stump", "textures": {"side": side_tex, "end": end_tex}})
    write(os.path.join(A, f"models/item/{block}.json"), {"parent": f"exile_core:block/{block}"})
    write(os.path.join(D, f"loot_table/blocks/{block}.json"), {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1, "bonus_rolls": 0,
            "entries": [{"type": "minecraft:item", "name": bid, "functions": [{
                "function": "minecraft:copy_components", "source": "block_entity",
                "include": ["exile_core:craft_cells"]}]}],
            "conditions": [{"condition": "minecraft:survives_explosion"}],
        }],
        "random_sequence": f"exile_core:blocks/{block}",
    })
    recipe = {}
    if mod:
        recipe["neoforge:conditions"] = [{"type": "neoforge:mod_loaded", "modid": mod}]
    recipe |= {"type": "minecraft:crafting_shapeless", "category": "building", "group": "crafting_stump",
               "ingredients": [{"tag": tag}], "result": {"count": 1, "id": bid}}
    write(os.path.join(D, f"recipe/crafting_stump/{wood}.json"), recipe)
    lang[f"block.exile_core.{block}"] = f"{name} crafting stump"

ids = [f"exile_core:{w}_crafting_stump" for w in WOODS]
write(os.path.join(D, "tags/block/crafting_stumps.json"), {"replace": False, "values": ids})
write(os.path.join(D, "tags/item/crafting_stumps.json"), {"replace": False, "values": ids})
json.dump(lang, sys.stdout, indent=2)
