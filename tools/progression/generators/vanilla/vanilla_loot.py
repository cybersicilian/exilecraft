#!/usr/bin/env python3
"""Vanilla family: rewrite every non-block vanilla loot table so it is act-correct, has no vanilla gear, no emeralds,
no XP bottles, no vanilla enchanted books or brewed potions, and (structure chests) gives coins. Writes only tables
that change, into datapacks/exile-progression/data/minecraft/loot_table/. Run from the repo root."""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov changed 17 files (753+/17029- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/vanilla/vanilla_loot.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import copy, json, os, re, sys

ROOT = sys.argv[1] if len(sys.argv) > 1 else "."
IDX = _IDX + "/"


def _index(name):
    """A content-index table set; empty when the index is absent, so the rules below import anywhere (tide_loot.py)."""
    path = IDX + name
    return json.load(open(path))["loot_tables"] if os.path.exists(path) else {}


V = _index("server-1.21.1-20240808.144430-extra.json")
LTAB = _index("create_ltab-4.1.1.json")
OUT = os.path.join(ROOT, "datapacks/exile-progression/data/minecraft/loot_table")

ACT = {
    "archaeology/desert_pyramid": 3, "archaeology/desert_well": 3, "archaeology/ocean_ruin_cold": 1,
    "archaeology/ocean_ruin_warm": 1, "archaeology/trail_ruins_common": 3, "archaeology/trail_ruins_rare": 3,
    "chests/abandoned_mineshaft": 1, "chests/ancient_city": 6, "chests/ancient_city_ice_box": 6,
    "chests/bastion_bridge": 5, "chests/bastion_hoglin_stable": 5, "chests/bastion_other": 5,
    "chests/bastion_treasure": 5, "chests/buried_treasure": 2, "chests/desert_pyramid": 3,
    "chests/end_city_treasure": 8, "chests/igloo_chest": 5, "chests/jungle_temple": 3,
    "chests/jungle_temple_dispenser": 3, "chests/nether_bridge": 4, "chests/pillager_outpost": 1,
    "chests/ruined_portal": 1, "chests/shipwreck_map": 1, "chests/shipwreck_supply": 1,
    "chests/shipwreck_treasure": 1, "chests/simple_dungeon": 1, "chests/spawn_bonus_chest": 0,
    "chests/stronghold_corridor": 4, "chests/stronghold_crossing": 4, "chests/stronghold_library": 4,
    "chests/underwater_ruin_big": 1, "chests/underwater_ruin_small": 1, "chests/woodland_mansion": 2,
    "gameplay/cat_morning_gift": 0, "gameplay/fishing": 1, "gameplay/fishing/fish": 0,
    "gameplay/fishing/junk": 0, "gameplay/fishing/treasure": 1, "gameplay/panda_sneeze": 5,
    "gameplay/piglin_bartering": 5, "gameplay/sniffer_digging": 1, "pots/trial_chambers/corridor": 3,
    "shearing/bogged": 3,
}
for k in V:
    p = k.split(":", 1)[1]
    if p.startswith(("chests/village/", "gameplay/hero_of_the_village/")):
        ACT[p] = 1
    elif p.startswith(("chests/trial_chambers/", "dispensers/trial_chambers/", "spawners/trial_chamber/")):
        ACT[p] = 5 if "ominous" in p else 3
    elif p.startswith("spawners/ominous/"):
        ACT[p] = 5
    elif p.startswith("equipment/"):
        ACT[p] = 3
MOB_ACT = {
    "allay": 1, "armadillo": 1, "armor_stand": 0, "axolotl": 1, "bat": 0, "bee": 0, "blaze": 4, "bogged": 3,
    "breeze": 3, "camel": 3, "cat": 0, "cave_spider": 1, "chicken": 0, "cod": 0, "cow": 0, "creeper": 0, "dolphin": 1,
    "donkey": 0, "drowned": 0, "elder_guardian": 3, "ender_dragon": 8, "enderman": 1, "endermite": 1, "evoker": 2,
    "fox": 1, "frog": 1, "ghast": 4, "giant": 0, "glow_squid": 1, "goat": 3, "guardian": 3, "hoglin": 4, "horse": 0,
    "husk": 3, "illusioner": 2, "iron_golem": 1, "llama": 1, "magma_cube": 4, "mooshroom": 7, "mule": 0, "ocelot": 3,
    "panda": 5, "parrot": 3, "phantom": 0, "pig": 0, "piglin": 4, "piglin_brute": 5, "pillager": 1, "player": 0,
    "polar_bear": 5, "pufferfish": 1, "rabbit": 0, "ravager": 2, "salmon": 0, "sheep": 0, "shulker": 8,
    "silverfish": 1, "skeleton": 0, "skeleton_horse": 1, "slime": 1, "sniffer": 1, "snow_golem": 0, "spider": 0,
    "squid": 0, "stray": 5, "strider": 4, "tadpole": 1, "trader_llama": 1, "tropical_fish": 1, "turtle": 1, "vex": 2,
    "villager": 0, "vindicator": 2, "wandering_trader": 1, "warden": 6, "witch": 1, "wither": 7, "wither_skeleton": 4,
    "wolf": 0, "zoglin": 4, "zombie": 0, "zombie_horse": 1, "zombie_villager": 0, "zombified_piglin": 4,
}
for k in V:
    p = k.split(":", 1)[1]
    if p.startswith("entities/"):
        ACT[p] = MOB_ACT[p.split("/")[1]]
# A husk is a desert zombie: its rare drops follow the zombie's (copper, not iron), though it spawns in Act 3 (#438).
ACT["entities/husk"] = MOB_ACT["zombie"]


def _drop(item, lo, hi):
    """One pool: lo-hi of item, one more per Looting level (vanilla's leather and pork shape)."""
    return {"bonus_rolls": 0.0, "rolls": 1.0, "entries": [{"type": "minecraft:item", "name": item, "functions": [
        {"function": "minecraft:set_count", "add": False,
         "count": {"type": "minecraft:uniform", "min": float(lo), "max": float(hi)}},
        {"function": "minecraft:enchanted_count_increase", "enchantment": "minecraft:looting",
         "count": {"type": "minecraft:uniform", "min": 0.0, "max": 1.0}}]}]}


def _stock(item, lo, hi):
    """One pool: lo-hi of item, no Looting (chest stock)."""
    return {"bonus_rolls": 0.0, "rolls": 1.0, "entries": [{"type": "minecraft:item", "name": item, "functions": [
        {"function": "minecraft:set_count", "add": False,
         "count": {"type": "minecraft:uniform", "min": float(lo), "max": float(hi)}}]}]}


# Pack jobs the bestiary pages promise (#439): Naturalist's fat is the one lard and blubber, its fur the one fur
# lining. Manure is not a drop: fed livestock leave night soil (Exile Core body/continence/LivestockNightSoil).
# The bonus chest's axe and pickaxe have no cast at Act 0 (cast_for), so it gives flint to knap the first heads (#764).
JOBS = {
    "entities/pig": [_drop("naturalist:fat", 0, 1)],
    "entities/polar_bear": [_drop("naturalist:fat", 1, 2), _drop("naturalist:fur", 0, 2)],
    "entities/wolf": [_drop("naturalist:fur", 0, 1)],
    "chests/spawn_bonus_chest": [_stock("minecraft:flint", 2, 4)],
}

GEAR_RE = re.compile(r"minecraft:(.*_(sword|pickaxe|axe|shovel|hoe|helmet|chestplate|leggings|boots)|bow|crossbow|"
                     r"shield|trident|mace|elytra|fishing_rod|shears|flint_and_steel)$")
CAST = [("_sword", "small_blade"), ("_pickaxe", "pick_head"), ("_axe", "small_axe_head"), ("_shovel", "adze_head"),
        ("_hoe", "tool_binding"), ("_helmet", "helmet_plating"), ("_chestplate", "chestplate_plating"),
        ("_leggings", "leggings_plating"), ("_boots", "boots_plating"), ("shears", "small_blade"),
        ("crossbow", "bow_limb"), ("bow", "bow_limb"), ("shield", "large_plate"), ("trident", "tool_handle"),
        ("mace", "hammer_head"), ("fishing_rod", "tool_handle"), ("elytra", "large_plate")]
MAT_ACT = {
    "minecraft:iron_ingot": 1, "minecraft:iron_nugget": 1, "minecraft:raw_iron": 1, "minecraft:iron_block": 1,
    "minecraft:redstone": 1, "minecraft:bucket": 1, "minecraft:compass": 1, "minecraft:chain": 1, "minecraft:lantern": 1,
    "minecraft:gold_ingot": 2, "minecraft:gold_nugget": 2, "minecraft:raw_gold": 2, "minecraft:gold_block": 2,
    "minecraft:golden_apple": 2, "minecraft:golden_carrot": 2, "minecraft:glistering_melon_slice": 2,
    "minecraft:clock": 2, "minecraft:amethyst_shard": 1, "minecraft:ender_pearl": 1, "minecraft:heart_of_the_sea": 2,
    "minecraft:light_weighted_pressure_plate": 2, "minecraft:bell": 2, "minecraft:spyglass": 2, "minecraft:totem_of_undying": 2,
    "minecraft:lapis_lazuli": 3, "minecraft:prismarine_crystals": 3, "minecraft:prismarine_shard": 3,
    "minecraft:obsidian": 4, "minecraft:crying_obsidian": 4, "minecraft:quartz": 4, "minecraft:glowstone_dust": 4,
    "minecraft:blaze_powder": 4, "minecraft:blaze_rod": 4, "minecraft:magma_cream": 4, "minecraft:ghast_tear": 4,
    "minecraft:fire_charge": 3, "minecraft:ender_eye": 4, "minecraft:nether_wart": 4,
    "minecraft:netherite_scrap": 5, "minecraft:netherite_ingot": 5, "minecraft:ancient_debris": 5,
    "minecraft:enchanted_golden_apple": 5, "minecraft:diamond": 6, "minecraft:diamond_block": 6,
    "minecraft:echo_shard": 6, "minecraft:nether_star": 7, "minecraft:shulker_shell": 8,
    "create:brass_ingot": 1, "minecraft:heavy_core": 5,
    "minecraft:iron_horse_armor": 1, "minecraft:golden_horse_armor": 2, "minecraft:diamond_horse_armor": 6,
}
SUB = {
    "minecraft:iron_ingot": [(0, "minecraft:copper_ingot")], "minecraft:iron_nugget": [(0, "#c:nuggets/copper")],
    "minecraft:raw_iron": [(0, "minecraft:raw_copper")], "minecraft:iron_block": [(0, "minecraft:copper_block")],
    "minecraft:redstone": [(0, "minecraft:coal")], "minecraft:bucket": [(0, "minecraft:bowl")],
    "minecraft:compass": [(0, "minecraft:paper")], "minecraft:chain": [(0, "minecraft:string")],
    "minecraft:lantern": [(0, "minecraft:torch")],
    "minecraft:gold_ingot": [(1, "minecraft:iron_ingot"), (0, "minecraft:copper_ingot")],
    "minecraft:gold_nugget": [(1, "minecraft:iron_nugget"), (0, "#c:nuggets/copper")],
    "minecraft:raw_gold": [(1, "minecraft:raw_iron"), (0, "minecraft:raw_copper")],
    "minecraft:gold_block": [(1, "minecraft:iron_block"), (0, "minecraft:copper_block")],
    "minecraft:golden_apple": [(0, "minecraft:apple")], "minecraft:golden_carrot": [(0, "minecraft:carrot")],
    "minecraft:glistering_melon_slice": [(0, "minecraft:melon_slice")], "minecraft:clock": [(0, "minecraft:paper")],
    "minecraft:amethyst_shard": [(0, "minecraft:flint")], "minecraft:ender_pearl": [(0, "minecraft:slime_ball")],
    "minecraft:heart_of_the_sea": [(0, "minecraft:nautilus_shell")],
    "minecraft:light_weighted_pressure_plate": [(0, "minecraft:stone_pressure_plate")],
    "minecraft:bell": [(0, "minecraft:copper_block")], "minecraft:spyglass": [(0, "minecraft:copper_ingot")],
    "minecraft:totem_of_undying": [(0, "minecraft:rabbit_foot")],
    "minecraft:lapis_lazuli": [(1, "minecraft:redstone"), (0, "minecraft:coal")],
    "minecraft:prismarine_crystals": [(1, "minecraft:glow_ink_sac"), (0, "minecraft:ink_sac")],
    "minecraft:prismarine_shard": [(0, "minecraft:flint")], "minecraft:obsidian": [(0, "minecraft:flint")],
    "minecraft:crying_obsidian": [(0, "minecraft:flint")],
    "minecraft:quartz": [(2, "minecraft:amethyst_shard"), (0, "minecraft:flint")],
    "minecraft:glowstone_dust": [(1, "minecraft:redstone"), (0, "minecraft:coal")],
    "minecraft:blaze_powder": [(0, "minecraft:coal")], "minecraft:blaze_rod": [(0, "minecraft:coal")],
    "minecraft:magma_cream": [(0, "minecraft:slime_ball")], "minecraft:ghast_tear": [(0, "minecraft:slime_ball")],
    "minecraft:fire_charge": [(0, "minecraft:coal")],
    "minecraft:ender_eye": [(2, "minecraft:ender_pearl"), (0, "minecraft:slime_ball")],
    "minecraft:nether_wart": [(0, "minecraft:red_mushroom")],
    "minecraft:netherite_scrap": [(4, "minecraft:quartz"), (3, "minecraft:lapis_lazuli"), (2, "minecraft:gold_ingot"), (1, "minecraft:iron_ingot"), (0, "minecraft:copper_ingot")],
    "minecraft:netherite_ingot": [(4, "minecraft:quartz"), (2, "minecraft:gold_ingot"), (1, "minecraft:iron_ingot"), (0, "minecraft:copper_ingot")],
    "minecraft:ancient_debris": [(4, "minecraft:quartz"), (0, "minecraft:copper_ingot")],
    "minecraft:enchanted_golden_apple": [(2, "minecraft:golden_apple"), (0, "minecraft:apple")],
    "minecraft:diamond": [(5, "minecraft:netherite_scrap"), (4, "minecraft:quartz"), (3, "minecraft:lapis_lazuli"), (2, "minecraft:gold_ingot"), (1, "minecraft:iron_ingot"), (0, "minecraft:copper_ingot")],
    "minecraft:diamond_block": [(2, "minecraft:gold_block"), (1, "minecraft:iron_block"), (0, "minecraft:copper_block")],
    "minecraft:echo_shard": [(0, "minecraft:amethyst_shard")], "minecraft:nether_star": [(0, "minecraft:diamond")],
    "minecraft:shulker_shell": [(0, "minecraft:chorus_fruit")], "create:brass_ingot": [(0, "minecraft:copper_ingot")],
    "minecraft:heavy_core": [(0, "minecraft:breeze_rod")],
    "minecraft:iron_horse_armor": [(0, "minecraft:leather_horse_armor")],
    "minecraft:golden_horse_armor": [(1, "minecraft:iron_horse_armor"), (0, "minecraft:leather_horse_armor")],
    "minecraft:diamond_horse_armor": [(2, "minecraft:golden_horse_armor"), (1, "minecraft:iron_horse_armor"), (0, "minecraft:leather_horse_armor")],
}
def coin_item(coin):
    """The item for a coin kind: the top coin is the diamond chip (Ian, 2026-11-29), the rest are coins."""
    return "exile_commons:diamond_chip" if coin == "diamond" else f"exile_commons:{coin}_coin"


COIN = {0: "copper", 1: "copper", 2: "silver", 3: "silver", 4: "silver", 5: "gold", 6: "gold", 7: "gold", 8: "diamond"}
STATS = {"removed_gear": 0, "emerald": 0, "xp": 0, "book": 0, "potion": 0, "downgraded": 0}
ENCHANT_FUNCS = {"minecraft:enchant_randomly", "minecraft:enchant_with_levels", "minecraft:set_enchantments"}


def sub_for(item, act):
    a = MAT_ACT.get(item)
    if a is None or a <= act:
        return None
    for lvl, rep in SUB.get(item, []):
        if lvl <= act:
            if not rep.startswith("#"):
                again = sub_for(rep, act)
                if again:
                    return again
            return rep
    return "DROP"


PARTS = {part for _, part in CAST}
CAST_RE = re.compile(r"tconstruct:(\w+?)(_sand|_red_sand)?_cast$")


def cast_for(item, act):
    """The gear piece's Tinkers cast at the ledger's acts (gear.csv): sand casts Act 1, gold casts Act 2. Act 0 has no
    smeltery, so its chests get none."""
    if act < 1:
        return None
    name = item.split(":")[1]
    for suf, part in CAST:
        if name.endswith(suf) or name == suf:
            return f"tconstruct:{part}{'_cast' if act >= 2 else '_sand_cast'}"
    return None


def recast(name, act):
    """A cast already in a table, held to the same acts: a gold cast below Act 2 becomes sand, none at Act 0."""
    m = CAST_RE.match(name)
    if not m or m.group(1) not in PARTS:
        return name
    if act < 1:
        return None
    return f"tconstruct:{m.group(1)}_sand_cast" if act < 2 and not m.group(2) else name


def clean_funcs(fs):
    return [f for f in fs or [] if f.get("function") not in ENCHANT_FUNCS | {"minecraft:set_damage", "minecraft:set_potion"}]


def scale_count(fs, factor):
    out, found = [], False
    for f in fs:
        if f.get("function") == "minecraft:set_count":
            f = copy.deepcopy(f)
            c = f["count"]
            if isinstance(c, (int, float)):
                f["count"] = max(1, int(round(c * factor)))
            elif c.get("type") == "minecraft:uniform":
                c["min"] = max(1.0, float(c["min"]) * factor)
                c["max"] = max(1.0, float(c["max"]) * factor)
            found = True
        out.append(f)
    if not found:
        out.insert(0, {"function": "minecraft:set_count", "count": factor})
    return out


def fix_entry(e, act):
    t = e.get("type")
    if t in ("minecraft:alternatives", "minecraft:group", "minecraft:sequence"):
        kids = [x for x in (fix_entry(c, act) for c in e.get("children", [])) if x]
        return dict(e, children=kids) if kids else None
    if t == "minecraft:loot_table" and isinstance(e.get("value"), dict):
        return dict(e, value=fix_table(e["value"], act))
    if t != "minecraft:item":
        return e
    name, fs = e["name"], e.get("functions", [])
    if recast(name, act) != name:
        return dict(e, name=recast(name, act)) if recast(name, act) else None
    if name == "minecraft:flint_and_steel":
        STATS["removed_gear"] += 1
        e = {k: v for k, v in e.items() if k != "functions"}
        e["name"] = "minecraft:flint"
        return e
    if GEAR_RE.match(name):
        STATS["removed_gear"] += 1
        c = cast_for(name, act)
        if c is None:
            return None
        e = {k: v for k, v in e.items() if k != "functions"}
        e["name"] = c
        return e
    if name in ("minecraft:emerald", "minecraft:emerald_block"):
        STATS["emerald"] += 1
        coin = COIN[min(act, 8)]
        factor = 10 if coin == "copper" else 1
        if name.endswith("block"):
            factor = 90 if coin == "copper" else 3
        return dict(e, name=coin_item(coin), functions=scale_count(clean_funcs(fs), factor))
    if name == "minecraft:experience_bottle":
        STATS["xp"] += 1
        return dict(e, name="exile_commons:copper_coin", functions=scale_count(clean_funcs(fs), 3))
    if name == "minecraft:enchanted_book" or (name == "minecraft:book" and any(f.get("function") in ENCHANT_FUNCS for f in fs)):
        STATS["book"] += 1
        e = dict(e, name="minecraft:book", functions=clean_funcs(fs))
        if not e["functions"]:
            del e["functions"]
        return e
    if name in ("minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion"):
        pot = [f for f in fs if f.get("function") == "minecraft:set_potion"]
        if name == "minecraft:potion" and pot and pot[0].get("id") == "minecraft:water":
            return e
        STATS["potion"] += 1
        return None
    s = sub_for(name, act)
    if s == "DROP":
        STATS["downgraded"] += 1
        return None
    if s:
        STATS["downgraded"] += 1
        if s.startswith("#"):
            e = {k: v for k, v in e.items() if k != "name"}
            e.update(type="minecraft:tag", name=s[1:], expand=True)
            return e
        e = dict(e, name=s)
    if any(f.get("function") in ENCHANT_FUNCS for f in fs):
        e = dict(e, functions=clean_funcs(fs))
        if not e["functions"]:
            del e["functions"]
    return e


def strip_enchants(o):
    """Pool- and table-level enchant functions (Tide's crates enchant a whole pool) would enchant the plain books."""
    fs = [f for f in o.get("functions", []) if f.get("function") not in ENCHANT_FUNCS]
    if fs:
        o["functions"] = fs
    else:
        o.pop("functions", None)


def fix_table(t, act):
    t = copy.deepcopy(t)
    strip_enchants(t)
    pools = []
    for p in t.get("pools", []):
        ents = [x for x in (fix_entry(e, act) for e in p.get("entries", [])) if x]
        if ents:
            p["entries"] = ents
            strip_enchants(p)
            pools.append(p)
    if "pools" in t:
        t["pools"] = pools
    return t


def coin_pools(act):
    lo, hi = {0: (2, 6), 1: (4, 12), 2: (6, 20), 3: (10, 30), 4: (15, 40), 5: (20, 60), 6: (25, 70), 7: (30, 80), 8: (40, 90)}[min(act, 8)]

    def pool(coin, a, b, chance=None):
        p = {"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": coin_item(coin),
             "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": float(a), "max": float(b)}}]}]}
        if chance:
            p["conditions"] = [{"condition": "minecraft:random_chance", "chance": chance}]
        return p
    ps = [pool("copper", lo, hi)]
    if act >= 2:
        ps.append(pool("silver", 1, 1 + act // 2, chance=min(0.2 + 0.1 * act, 0.8)))
    if act >= 5:
        ps.append(pool("gold", 1, 1 + (act - 5) // 2, chance=0.1 + 0.05 * (act - 5)))
    if act >= 8:
        ps.append(pool("diamond", 1, 1, chance=0.1))
    return ps


def write(path, obj):
    dest = os.path.join(OUT, path + ".json")
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    with open(dest, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def mod_overrides():
    """Other jars' minecraft: tables (Wave 2). Incendium's wither drops a netherite artifact sword: emptied (the nether
    star is dropped by the Wither's code, not its table). Oritech's jungle_leaves adds bananas but tests for
    minecraft:shears, which gear cuts: rebuilt from NeoForge's table (the shears_dig ability, so Tinkers shears work)
    plus Oritech's banana pool. Incendium's ghast, silverfish and *_log tables and Nullscape's amethyst_block are
    act-correct and stay as they are."""
    write("entities/wither", {"_comment": "Vanilla family (docs/progression/families/vanilla.md): act 6. Overrides Incendium's table, which dropped a named netherite sword (no vanilla gear). The nether star comes from the Wither's code.", "type": "minecraft:entity", "pools": [], "random_sequence": "minecraft:entities/wither"})
    nf = json.load(open(IDX + "neoforge-21.1.267-universal.json"))["loot_tables"]["minecraft:blocks/jungle_leaves"]
    ori = json.load(open(IDX + "oritech-neoforge-1.21.1-1.2.14.json"))["loot_tables"]["minecraft:blocks/jungle_leaves"]
    shear = nf["pools"][0]["entries"][0]["children"][0]["conditions"][0]
    banana = copy.deepcopy([pl for pl in ori["pools"] if "oritech:banana" in json.dumps(pl)][0])
    banana["conditions"] = [{"condition": "minecraft:inverted", "term": copy.deepcopy(shear)}]
    t = copy.deepcopy(nf)
    t["pools"].append(banana)
    write("blocks/jungle_leaves", {"_comment": "Vanilla family (docs/progression/families/vanilla.md): NeoForge's jungle leaves (shears_dig ability, so Tinkers shears work) plus Oritech's banana pool. Oritech's own override tested for minecraft:shears, which gear cuts.", **t})


REQUESTED = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../bosses/structures/request_minecraft_loot")


def requested():
    """Dungeons and Taverns' own minecraft: tables (mansion rooms, fortress, jungle and swamp houses, archaeology), which
    the bosses family rewrote at each structure's act (#618): held to the same rules again and written with ours."""
    n = 0
    for dirpath, _, files in os.walk(REQUESTED):
        for f in sorted(files):
            src = os.path.join(dirpath, f)
            t = json.load(open(src))
            act = int(re.search(r"Act (\d+)", t["_comment"]).group(1))
            write(os.path.relpath(src, REQUESTED)[:-5], fix_table(t, act))
            n += 1
    return n


def main():
    n = 0
    for key, table in V.items():
        path = key.split(":", 1)[1]
        if path.startswith("blocks/"):
            continue
        act = ACT[path]
        base = LTAB.get(key, table)  # keep Create: Let The Adventure Begin's additions
        new = fix_table(base, act)
        if path in JOBS:
            new["pools"] = new.get("pools", []) + copy.deepcopy(JOBS[path])
        if path.startswith("equipment/"):
            new = {"type": "minecraft:equipment", "pools": []}
        if path.startswith("chests/") and "dispenser" not in path and "intersection_barrel" not in path and "supply" not in path:
            new["pools"] = new.get("pools", []) + coin_pools(act)
        if new == base:
            continue
        new.setdefault("random_sequence", key)
        out = {"_comment": f"Vanilla family (docs/progression/families/vanilla.md): act {act}. No vanilla gear (Tinkers casts instead), no emeralds (coins), no XP bottles, no vanilla enchanted books or brewed potions; out-of-act materials swapped for this act's.", **new}
        dest = os.path.join(OUT, path + ".json")
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        with open(dest, "w") as f:
            json.dump(out, f, indent=2)
            f.write("\n")
        n += 1
    mod_overrides()
    print(n, "tables,", requested(), "requested", STATS)


if __name__ == "__main__":
    main()
