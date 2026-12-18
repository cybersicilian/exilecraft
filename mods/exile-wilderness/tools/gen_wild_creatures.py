#!/usr/bin/env python3
"""The wild creatures' data (Exile Wilderness, #1777 birds, #1778 insects, #1779 salamanders and tree frogs): home
biome tags, spawns, loot, bestiary pages, catching tags and names.

    python3 mods/exile-wilderness/tools/gen_wild_creatures.py

A creature's home tag, exile_wilderness:spawns/<id>, is read by its spawns, by the dawn chorus (birds) and the insect
choruses. Its home is its row here plus the single biomes critter_homes.py names for it (the ones the broad tags miss). The good-fishing biome tag (entity/FishingGround) is read off tools/fishing/frontier_waters.json: the regions
with at least four fish of their own.
"""
import json
from collections import Counter
from pathlib import Path

from critter_homes import EXTRA

ROOT = Path(__file__).resolve().parents[3]
RES = ROOT / "mods/exile-wilderness/src/main/resources"
NS = "exile_wilderness"

WOODS = ["#minecraft:is_forest", "#minecraft:is_taiga"]
RIVERS = ["#minecraft:is_river", "#c:is_swamp"]
OPEN = ["#c:is_plains", "#minecraft:is_savanna"]
WARM = ["#minecraft:is_jungle", "#minecraft:is_savanna", "#c:is_plains"]

# id: name, kind, act, level, home biomes, (weight, least, most), drop (True: a feather, or an item), behaviour, catch
CREATURES = {
    "thrush": ("Song Thrush", "critter", 0, 1, WOODS, (4, 1, 2), True, "Sings from a high branch at dawn, saying each phrase two or three times. It flies from anyone who does not creep up on it.", "cage"),
    "wren": ("Wren", "critter", 0, 1, WOODS, (4, 1, 2), True, "Keeps low in the undergrowth with its tail up. Its song at dawn is the loudest for the size of the singer.", "cage"),
    "finch": ("Chaffinch", "critter", 0, 1, WOODS + OPEN[:1], (4, 1, 3), True, "Feeds on seeds on the ground and sings from the trees at dawn. It nests where a nest is set for it.", "cage"),
    "woodpecker": ("Great Spotted Woodpecker", "critter", 0, 2, WOODS, (3, 1, 2), True, "Drums on dead wood at dawn instead of singing. It flies from trunk to trunk.", "cage"),
    "kingfisher": ("Kingfisher", "critter", 0, 2, RIVERS, (3, 1, 1), True, "Perches beside water where the fishing is good, and nowhere else.", "cage"),
    "heron": ("Grey Heron", "creature", 0, 4, RIVERS, (3, 1, 1), True, "Stands at the edge of water where the fishing is good, and nowhere else. It flies from no one, but walks off from most.", None),
    "crane": ("Common Crane", "creature", 1, 5, ["#c:is_swamp", "minecraft:meadow"], (3, 2, 2), True, "Goes about wet ground in pairs and bugles at dawn.", None),
    "quail": ("Common Quail", "critter", 0, 1, OPEN, (4, 2, 4), True, "Runs through long grass in small parties and calls three notes at dawn.", "cage"),
    # The Welkin's two (docs/sky-life.md, 2026-12-17): each lives on one kind of island and nowhere else.
    "driftlark": ("Driftlark", "critter", 4, 8, ["exile_wilderness:sky_isle"], (6, 2, 3), True, "Sings on the wing over the meadows of the high islands, climbing as it goes, and keeps clear of anyone who does not creep up on it.", "cage"),
    "gale_swift": ("Gale Swift", "critter", 4, 9, ["exile_wilderness:gale_isle"], (6, 3, 5), True, "Wheels in screaming parties round the bare high islands by day and keeps clear of anyone who does not creep up on it.", "cage"),
    "cricket": ("Field Cricket", "critter", 0, 1, OPEN + WOODS[:1], (10, 1, 3), None, "Chirps in the grass on warm nights, faster the warmer the air. In a jar or a cage it chirps at any hour, so it reads the weather where it stands.", "jar"),
    "grasshopper": ("Grasshopper", "critter", 0, 1, OPEN, (10, 2, 4), None, "Leaps through open grass and rasps by day. The mantis hunts it.", "jar"),
    "cicada": ("Cicada", "critter", 1, 1, WARM + WOODS[:1], (8, 1, 2), None, "Sings from the leaves in the heat of the day, and at no other time.", "jar"),
    "mantis": ("Praying Mantis", "critter", 1, 2, WARM, (4, 1, 1), None, "Sits still with its forelegs folded and hunts crickets, grasshoppers and cicadas.", "jar"),
    "fire_salamander": ("Fire Salamander", "critter", 0, 2, WOODS, (3, 1, 2), "salamander_milk", "Walks the floor of wet woods and the caves under them. Whatever bites it is poisoned.", "jar"),
    "newt": ("Great Crested Newt", "critter", 0, 1, RIVERS + WOODS[:1] + ["minecraft:lush_caves"], (3, 1, 2), "eye_of_newt", "Swims in ponds and slow rivers and walks between them, above ground and below.", "jar"),
    "tree_frog": ("Tree Frog", "critter", 0, 1, RIVERS[1:] + ["#minecraft:is_jungle", "#minecraft:is_forest"], (4, 1, 3), "tree_frog_slime", "Lives in wet woods, green, grey in the cold and red-eyed in the heat. By water it calls when a storm is on its way.", "jar"),
}
# reagent: its name, how it is come by, and its road on the Alchemy map (each ends where no other reagent's does)
REAGENTS = {
    "salamander_milk": ("Salamander Milk", [[-0.6, -1.4], [-1.1, 0.3]]),
    "eye_of_newt": ("Eye of Newt", [[0.7, 1.1], [0.9, -0.4]]),
    "tree_frog_slime": ("Tree Frog Slime", [[-0.9, 0.8], [0.2, 1.2]]),
}
LORE = "exile_bestiary.account.exile_wilderness.%s"


def write(rel, obj):
    p = RES / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n")


def optional(ids):
    return [{"id": i, "required": False} for i in ids]


def good_fishing():
    waters = json.loads((ROOT / "tools/fishing/frontier_waters.json").read_text())
    n = Counter(region for regions in waters["fish"].values() for region in regions)
    rich = sorted(r for r in waters["regions"] if n[r] >= 4)
    write(f"data/{NS}/tags/worldgen/biome/good_fishing.json", {"replace": False, "values": optional(f"#exile_frontier:fishing/{r}" for r in rich)})
    write(f"data/{NS}/tags/block/fishing/local_waters.json", {"replace": False, "values": optional(
        f"#{NS}:fishing/{w}" for w in ("crater_lake", "karst_sinkhole"))})


def catch_tag(kind):
    ids = [f"{NS}:{c}" for c, row in CREATURES.items() if row[8] == kind]
    path = f"data/supplementaries/tags/entity_type/{kind}_catchable.json"
    old = json.loads((RES / path).read_text())["values"] if (RES / path).exists() else []
    write(path, {"replace": False, "values": old + [i for i in ids if i not in old]})


def main():
    lang = {}
    for c, (name, kind, act, level, home, (weight, least, most), feathers, behaviour, catch) in CREATURES.items():
        write(f"data/{NS}/tags/worldgen/biome/spawns/{c}.json", {"replace": False, "values": optional(home + EXTRA.get(c, []))})
        write(f"data/{NS}/neoforge/biome_modifier/spawn_{c}.json", {
            "type": "neoforge:add_spawns", "biomes": f"#{NS}:spawns/{c}",
            "spawners": [{"type": f"{NS}:{c}", "weight": weight, "minCount": least, "maxCount": most}]})
        page = {"entity": f"{NS}:{c}", "kind": kind, "act": act, "level": level, "habitat": home}
        if isinstance(feathers, str):
            page["drops"] = f"{NS}:entities/{c}"
            write(f"data/{NS}/loot_table/entities/{c}.json", {
                "type": "minecraft:entity", "random_sequence": f"{NS}:entities/{c}",
                "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{NS}:{feathers}"}]}]})
        elif feathers:
            page["drops"] = f"{NS}:entities/{c}"
            write(f"data/{NS}/loot_table/entities/{c}.json", {
                "type": "minecraft:entity", "random_sequence": f"{NS}:entities/{c}",
                "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": "minecraft:feather",
                           "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}]}]}]})
        page |= {"lore": LORE % c, "behaviour": f"exile_core.bestiary.{NS}.{c}.behaviour"}
        write(f"data/{NS}/exile/bestiary/{c}.json", page)
        lang |= {f"entity.{NS}.{c}": name, f"exile_core.bestiary.{NS}.{c}.behaviour": behaviour}
        if c not in ("mantis", "fire_salamander", "newt"):
            lang[f"subtitles.{NS}.entity.{c}.call"] = f"{name} calls"
    for item, (name, _) in REAGENTS.items():
        lang |= {f"item.{NS}.{item}": name, f"exile_core.alchemy.ingredient.{item}": name}
        write(f"assets/{NS}/models/item/{item}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{item}"}})
    write(f"data/{NS}/exile/alchemy_ingredients/amphibians.json", {
        "_comment": "The amphibians' reagents (#1779), by mods/exile-wilderness/tools/gen_wild_creatures.py. Defaults, open to tuning.",
        "ingredients": {i: {"items": [f"{NS}:{i}"], "path": path} for i, (_, path) in REAGENTS.items()}})
    write(f"data/{NS}/tags/entity_type/frogs.json", {"replace": False, "values": ["minecraft:frog", f"{NS}:tree_frog"]})
    good_fishing()
    for kind in ("jar", "cage"):
        catch_tag(kind)
    path = RES / f"assets/{NS}/lang/en_us.json"
    old = json.loads(path.read_text())
    path.write_text(json.dumps(old | lang, indent=2, ensure_ascii=False) + "\n")


if __name__ == "__main__":
    main()
