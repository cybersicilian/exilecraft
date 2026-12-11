#!/usr/bin/env python3
"""Every crop's climate band (#475, #3006, from #21): one table, written to Exile Core's crop band data.

    python3 tools/progression/generators/nature/crop_bands.py [INDEX_DIR] [--check]

INDEX_DIR is a content index (tools/progression/index_pack.sh; default: the newest ~/.cache/exile-sweep-*/index). The
crops are every block in a jar's #minecraft:crops or #c:crops, in a Serene Seasons season tag (the jars' and this
repository's datapacks), Exile Core's fruit blocks (assets blockstates *_fruit) and EXTRA below. Each one's band comes
from its common name (NAMES; a block id is reduced to it by name()), or from OVERRIDE; a crop that is neither and not in
EXEMPT stops the run, so the table always covers the whole pack. Writes
mods/exile-core/src/main/resources/data/exile_core/exile/crop_bands/crops.json; the bands themselves are hand-written in
bands.json beside it. --check writes nothing and exits 1 when the file would change.

Seasons stay Serene Seasons' (its season tags, which several generators write): this table holds only where a crop
grows, not when. So the two can't disagree, the run checks them against each other: a winter crop's band must
take cold air, a crop that grows only in summer must take warm or hot air, else it stops.
"""
from __future__ import annotations

import glob
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources")
OUT_DIR = os.path.join(CORE, "data/exile_core/exile/crop_bands")
OUT = os.path.join(OUT_DIR, "crops.json")

# Common name -> band. Bands are defined in bands.json (warmth: freezing, cold, cool, warm, hot; wetness: dry,
# normal, damp). Agent defaults from each crop's real growing climate (DESIGN-CALLS.md, #475 crop bands).
NAMES: dict[str, list[str]] = {
    # cool and warm air, wet or dry: the old-world grains and berries
    "temperate": ["wheat", "emmer", "hop", "hops", "strawberry", "blackberry", "elderberry", "mulberry", "candleberry",
                  "hemp", "artichoke", "asparagus", "alfalfa", "nettle", "nettles", "ribwort", "spiceleaf", "sunchoke",
                  "mandrake", "nightshade", "crystal_crabapple", "pawpaw", "hazelnut", "apple",
                  "magebloom"],
    # cold to warm, never parched: brassicas, roots, small grains, alliums
    "cool-season": ["barley", "oat", "oats", "rye", "cabbage", "kale", "lettuce", "spinach", "pea", "peas", "broccoli",
                    "cauliflower", "brusselsprout", "kohlrabi", "turnip", "rutabaga", "radish", "carrot", "beetroot",
                    "potato", "onion", "garlic", "leek", "scallion", "celery", "parsnip", "bok_choy", "bokchoy",
                    "mustardseeds", "canola", "flax", "rabbage", "quinoa", "rhubarb", "raspberry", "sweet_berry",
                    "foul_berry", "lentil", "taiga_grape"],
    # warm or hot, never parched: the summer garden
    "summer": ["tomato", "sunfire_tomato", "corn", "bellpepper", "chilipepper", "chili_pepper", "chili", "eggplant",
               "white_eggplant", "cucumber", "zucchini", "wintersquash", "pumpkin", "melon", "cantaloupe", "okra",
               "soybean", "bean", "beans", "peanut", "sweet_potato", "sweetpotato", "cotton", "kenaf", "sunflower",
               "tomatillo", "amaranth", "calabash", "jicama", "ectoplasmic_melon"],
    # warm or hot and damp: the tropics
    "hot-humid": ["coffee", "coffeebean", "cocoa", "banana", "ginger", "taro", "cassava", "arrowroot", "guarana",
                  "vanilla", "pepper", "passion_fruit", "lemongrass", "lemongrass_leaf", "lemongrass_stalk", "ube",
                  "tea", "tealeaf", "tea_tree", "yerba_mate", "jute", "jungle_grape", "jackfruit", "breadfruit",
                  "durian", "mangosteen", "rambutan", "soursop", "nutmeg", "candlenut", "papaya", "guava", "mango",
                  "lychee", "bayberry", "peach", "cinnamon", "starfruit"],
    # warm or hot and damp, as flooded fields (watering a plains paddy makes it damp)
    "paddy": ["rice", "rice_panicle", "sticky_rice", "lotus", "waterchestnut"],
    # cool to hot and damp: reeds of the marsh edge
    "wetland": ["cattail", "papyrus"],
    # warm or hot and dry: the desert's own (they need no watering in a dry place)
    "desert": ["cactusfruit", "barrelcactus", "agave", "aloe", "nopales", "yucca", "hamimelon", "ephedra",
               "saltsprout", "dragonfruit"],
    # warm or hot, dry or normal: drought-hardy grains and the Mediterranean (no watering in a dry place either)
    "dryland": ["millet", "sorghum", "chickpea", "sesameseeds", "sisal", "chia", "wolfberry", "grape", "greengrape",
                "red_grape", "white_grape", "savanna_grape", "grapevine", "olive", "pomegranate", "rooibos", "tamarind"],
    # cool to hot, any wetness: hardy fruit
    "warm": ["avocado", "lime", "grapefruit", "apricot", "plum", "pear", "orange", "fig", "kiwi", "lemon"],
    # freezing to cool: boreal berries and cold-winter fruit
    "cold": ["blueberry", "cranberry", "huckleberry", "juniperberry", "cloudberry", "hawberry", "persimmon",
             "chillberry", "ice_egg", "gooseberry"],
    # warm or hot, normal or damp: the shore
    "beach": ["pineapple", "coconut"],
}

# Ids whose band their name doesn't give.
OVERRIDE: dict[str, str] = {
    "rusticdelight:bell_peppers": "hot-humid",       # 'hot and wet, wild only in jungles' (its food.csv notes)
    "rusticdelight:dark_bell_peppers": "hot-humid",
    "rusticdelight:pale_bell_peppers": "hot-humid",
    "createmadlab:ergot_infested_wheat": "temperate",
    "fishofthieves:banana_cluster_growable_stem": "hot-humid",
    "fishofthieves:banana_stem": "hot-humid",
    "fishofthieves:banana_blossom_plant": "hot-humid",
    "fishofthieves:barely_ripe_banana_cluster_plant": "hot-humid",
    "fishofthieves:underripe_banana_cluster_plant": "hot-humid",
    "fishofthieves:ripe_banana_cluster_plant": "hot-humid",
    "fishofthieves:banana_shoots": "hot-humid",
    "fishofthieves:banana_shoots_plant": "hot-humid",
    "fishofthieves:mango_pit": "hot-humid",
    "fishofthieves:pomegranate_plant": "dryland",
    "fishofthieves:tall_pomegranate_plant": "dryland",
    "fishofthieves:coconut_fruit": "beach",
    "trailandtales_delight:budding_lantern_fruit": "temperate",
    "trailandtales_delight:lantern_fruits": "temperate",
    "vinery:empty_red_vine": "dryland",
    "vinery:red_vine": "dryland",
    "vinery:white_vine": "dryland",
}

# Crops with no band: they grow the same in any open-air climate, by their own rules (#exile_core:crops/sky,
# crops/sunless, a dimension's own), or are not field crops (cane, cactus, bamboo, mushrooms, magic and resource crops).
EXEMPT_NS = {"mysticalagriculture", "mysticalagradditions", "undergarden", "twilightforest", "the_sift", "ars_nouveau",
             "goety", "deeperdarker", "oritech", "aether", "alexscaves", "burnt", "minersdelight"}
EXEMPT = {
    "minecraft:nether_wart", "minecraft:brown_mushroom", "minecraft:red_mushroom", "minecraft:crimson_fungus",
    "minecraft:warped_fungus", "minecraft:sugar_cane", "minecraft:cactus", "minecraft:bamboo", "minecraft:bamboo_sapling",
    "minecraft:torchflower_crop", "minecraft:pitcher_crop", "minecraft:chorus_plant", "minecraft:kelp",
    "minecraft:kelp_plant", "minecraft:cave_vines", "minecraft:cave_vines_plant", "minecraft:weeping_vines",
    "minecraft:weeping_vines_plant", "minecraft:twisting_vines", "minecraft:twisting_vines_plant",
    "farmersdelight:brown_mushroom_colony", "farmersdelight:red_mushroom_colony", "farmersdelight:sandy_shrub",
    "pamhc2crops:pamwhitemushroomcrop", "pamhc2crops:pamtrufflecrop", "hexalia:galeberries_vine",
    "hexalia:galeberries_vine_plant", "exile_wilderness:cloudcotton", "exile_wilderness:sunmelon",
    "fishofthieves:guardian_fruit", "werewolves:wolf_berry_bush", "monsterexpansion:catalytic_ignition_crop",
    "farm_and_charm:tomato_crop_body", "brewery:hops_crop_body",
}

# Crops the index can't name: the pack's own, and Fruits Delight's whose band sits on Exile Core's fruit block.
EXTRA = ["exile_wilderness:passion_fruit_vine", "exile_wilderness:pepper_vine", "exile_wilderness:vanilla_vine",
         "fruitsdelight:blueberry_bush", "fruitsdelight:cranberry_bush", "fruitsdelight:hamimelon_stem",
         "fruitsdelight:pineapple", "culturaldelights:corn", "culturaldelights:beans",
         "vinery:red_grape_bush", "vinery:white_grape_bush", "vinery:jungle_grape_bush_red",
         "vinery:jungle_grape_bush_white", "vinery:savanna_grape_bush_red", "vinery:savanna_grape_bush_white",
         "vinery:taiga_grape_bush_red", "vinery:taiga_grape_bush_white", "vinery:grapevine_stem",
         "autumnity:foul_berry_bush", "autumnity:tall_foul_berry_bush", "wildernature:hazelnut_bush",
         "createcafe:cassava_crop", "createcafe:coffee_crop", "garnished:bok_choy_plant", "ubesdelight:lemongrass_crop",
         "hexalia:chillberry_bush", "hexalia:mandrake_crop", "hexalia:rabbage_crop", "hexalia:sunfire_tomato_crop",
         "hexalia:nightshade_bush", "hexalia:saltsprout", "farmers_spell:ice_egg_bush", "minecraft:cocoa",
         "minecraft:sweet_berry_bush", "goetydelight:ectoplasmic_melon_stem"]

# Not crops: saplings, leaves, trellises, wild forage and the like reach the season tags too.
SKIP = re.compile(r"(sapling|_leaves$|_lattice$|^wild_|^attached_|potted_|_seeds?$|propagule|azalea|_tree$)")
KEEP = {"kaleidoscope_cookery:tea_tree"}  # a crop that grows a tea bush, not a tree

STRIP_SUFFIX = ("_crop_block", "_crop_body", "_crop", "_crops", "_bush", "_plant", "_stem", "_vine", "_fruit",
                "_colony", "_panicles", "_on_rope")
STRIP_PREFIX = ("budding_", "rope_", "stick_", "tall_")
PLURAL = {"tomatoes": "tomato", "potatoes": "potato", "onions": "onion", "cabbages": "cabbage", "carrots": "carrot",
          "beetroots": "beetroot", "eggplants": "eggplant", "white_eggplants": "white_eggplant",
          "cucumbers": "cucumber", "bell_peppers": "bellpepper", "cave_carrots": "carrot", "rice_panicles": "rice"}
FD_FRUIT = re.compile(r"^exile_core:(\w+)_fruit$")


SEASONS = ("spring", "summer", "autumn", "winter", "year_round")


def name(block: str) -> str:
    """A block id reduced to its crop's common name: pamhc2crops:pamtomatocrop and farmersdelight:tomatoes -> tomato."""
    ns, path = block.split(":", 1)
    if ns == "pamhc2crops":
        return path.removeprefix("pam").removesuffix("crop")
    if path in PLURAL:
        return PLURAL[path]
    for p in STRIP_PREFIX:
        path = path.removeprefix(p)
    if path in PLURAL:
        return PLURAL[path]
    for s in ("_red", "_white"):   # Vinery's grape bushes: jungle_grape_bush_red
        if path.endswith("grape_bush" + s):
            path = path.removesuffix(s)
    for s in STRIP_SUFFIX:
        if path.endswith(s):
            path = path[: -len(s)]
            break
    return PLURAL.get(path, path)


def newest_index() -> str | None:
    found = sorted(glob.glob(os.path.expanduser("~/.cache/exile-sweep-*/index")))
    return found[-1] if found else None


def tag_ids(values) -> list[str]:
    return [v["id"] if isinstance(v, dict) else v for v in values]


def gather(index: str | None):
    """(crop ids, season -> ids): every crop the index, the repository's season tags and EXTRA know of."""
    crops: set[str] = set(EXTRA)
    seasons: dict[str, set[str]] = {}
    removed: dict[str, set[str]] = {}
    if index:
        for f in glob.glob(os.path.join(index, "*.json")):
            try:
                tags = json.load(open(f)).get("tags", {})
            except (OSError, ValueError):
                continue
            for k, v in tags.items():
                vals = tag_ids(v if isinstance(v, list) else v.get("values", []))
                if k in ("minecraft:block/crops", "c:block/crops"):
                    crops.update(i for i in vals if not i.startswith("#"))
                elif k.startswith("sereneseasons:block/") and k.endswith("_crops"):
                    s = k.split("/")[1].removesuffix("_crops")
                    seasons.setdefault(s, set()).update(vals)
    for f in glob.glob(os.path.join(ROOT, "datapacks/*/data/sereneseasons/tags/block/*_crops.json")):
        s = os.path.basename(f).removesuffix("_crops.json")
        d = json.load(open(f))
        seasons.setdefault(s, set()).update(tag_ids(d.get("values", [])))
        removed.setdefault(s, set()).update(tag_ids(d.get("remove", [])))
    for s, ids in removed.items():
        seasons[s] -= ids
    for s in SEASONS:
        crops.update(i for i in seasons.get(s, set()) if not i.startswith("#"))
    for f in glob.glob(os.path.join(CORE, "assets/exile_core/blockstates/*_fruit.json")):
        crops.add("exile_core:" + os.path.basename(f).removesuffix(".json"))
    return crops, seasons


def band_of(block: str, by_name: dict[str, str]) -> str | None:
    if block in OVERRIDE:
        return OVERRIDE[block]
    m = FD_FRUIT.match(block)
    return by_name.get(m.group(1) if m else name(block))


def build(index: str | None) -> dict:
    bands = json.load(open(os.path.join(OUT_DIR, "bands.json")))["bands"]
    by_name: dict[str, str] = {}
    for band, names in NAMES.items():
        if band not in bands:
            sys.exit(f"band {band} is not in bands.json")
        for n in names:
            if n in by_name:
                sys.exit(f"{n} is in two bands: {by_name[n]} and {band}")
            by_name[n] = band
    crops, seasons = gather(index)
    table: dict[str, str] = {}
    unplaced = []
    for c in sorted(crops):
        ns, path = c.split(":", 1)
        if c in EXEMPT or ns in EXEMPT_NS or (SKIP.search(path) and c not in KEEP):
            continue
        b = band_of(c, by_name)
        if b is None:
            unplaced.append(f"{c} (name {name(c)})")
        else:
            table[c] = b
    if unplaced:
        sys.exit("crops with no band (add the name to NAMES, the id to OVERRIDE or EXEMPT):\n  " + "\n  ".join(unplaced))
    clash = []
    for c, b in table.items():
        warmth = set(bands[b].get("warmth") or ["freezing", "cold", "cool", "warm", "hot"])
        if c in seasons.get("winter", set()) and "cold" not in warmth:
            clash.append(f"{c}: a Serene Seasons winter crop, but band {b} takes no cold air")
        only_summer = c in seasons.get("summer", set()) and not any(
            c in seasons.get(s, set()) for s in ("spring", "autumn", "winter", "year_round"))
        if only_summer and not warmth & {"warm", "hot"}:
            clash.append(f"{c}: grows only in summer, but band {b} takes no warm air")
    if clash:
        sys.exit("crop bands disagree with Serene Seasons' season tags:\n  " + "\n  ".join(clash))
    return {
        "_comment": "Every crop's climate band (#475, #3006, from #21). Generated by "
                    "tools/progression/generators/nature/crop_bands.py from the pack's crops; edit its NAMES, OVERRIDE "
                    "and EXEMPT, not this file. Bands are in bands.json; read by exile_core.world.CropBands. Seasons stay "
                    "Serene Seasons' season tags (checked against these bands when this is generated).",
        "crops": table,
    }


def main(argv: list[str]) -> int:
    check = "--check" in argv
    args = [a for a in argv if not a.startswith("--")]
    index = args[0] if args else newest_index()
    if not index:
        print("no content index found: only the repository's season tags and EXTRA are read", file=sys.stderr)
    data = build(index)
    text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
    old = open(OUT).read() if os.path.exists(OUT) else ""
    if check:
        print("crops.json is current" if old == text else "crops.json is stale")
        return 0 if old == text else 1
    with open(OUT, "w") as f:
        f.write(text)
    counts: dict[str, int] = {}
    for b in data["crops"].values():
        counts[b] = counts.get(b, 0) + 1
    print(f"{len(data['crops'])} crops -> {os.path.relpath(OUT, ROOT)}: " +
          ", ".join(f"{b} {n}" for b, n in sorted(counts.items())))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
