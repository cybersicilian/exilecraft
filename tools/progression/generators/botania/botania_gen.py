#!/usr/bin/env python3
"""Generate Botania's data pack files (recipes, apparatus moves, loot, Gaia config) and its pack config.

Run: python3 -I tools/progression/generators/botania/botania_gen.py --index <content-index dir> --jar <botania.jar>
Reads the cut ids from botania_ledger.ROWS, so the ledger and the data pack cannot disagree. Re-runnable: it deletes
and rewrites datapacks/exile-progression/data/botania/ each time.
"""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data/botania is kept by hand now. It expects botania.json in the index (now botania-neoforge-*.json), so it no longer runs as written.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data/botania"), "generators/botania/botania_gen.py")
import copy, fnmatch, json, os, shutil, sys, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import botania_ledger as L  # noqa: E402

REPO = L.REPO
DP = os.path.join(REPO, "datapacks/exile-progression/data/botania")
CFG = os.path.join(REPO, "pack/config/botania-common.toml")
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
BOTH = [{"type": "neoforge:mod_loaded", "modid": "botania"}, {"type": "neoforge:mod_loaded", "modid": "ars_nouveau"}]
RES = {"tag": "c:dusts/resonium"}
written = []


def arg(name):
    return sys.argv[sys.argv.index(name) + 1]


IDX = json.load(open(os.path.join(arg("--index"), "botania.json"), encoding="utf-8"))
JAR = zipfile.ZipFile(arg("--jar"))
RECIPES = IDX["recipes"]
IDS = sorted(set(IDX["items"]) | set(IDX["blocks"]))


def w(rel, obj):
    p = os.path.join(DP, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    written.append(rel)


if os.path.isdir(DP):
    shutil.rmtree(DP)


def jar_json(path):
    return json.loads(JAR.read(path))


def cut_ids():
    last = {}
    for r in L.ROWS:
        if r["item"].startswith(("mob:", "loot:", "recipe:", "mechanic:", "config:", "biome:", "structure:")):
            continue
        for i in IDS:
            if fnmatch.fnmatchcase(i, r["item"]):
                last[i] = r["change"]
    return {i for i, c in last.items() if c == "cut"}


CUT = cut_ids()


def refs(o, key=None, out=None, ins=None):
    """Collect (outputs, inputs) item ids named anywhere in a recipe."""
    if isinstance(o, dict):
        for k in ("item", "id", "block"):
            v = o.get(k)
            if isinstance(v, str) and ":" in v:
                (out if key in ("result", "output") else ins).add(v)
        for k, v in o.items():
            if k in ("neoforge:conditions", "type"):
                continue
            refs(v, k if k in ("result", "output") else key, out, ins)
    elif isinstance(o, list):
        for v in o:
            refs(v, key, out, ins)
    elif isinstance(o, str) and key in ("result", "output") and ":" in o:
        out.add(o)
    return out, ins


def path(rid):
    return rid.split(":", 1)[1]


# ---------------------------------------------------------------- rewrites (same path, same type)
REW = {}


def rew(rid, fn):
    j = copy.deepcopy(RECIPES[rid])
    fn(j)
    REW[rid] = j


def key_set(k, v):
    def f(j):
        j["key"][k] = v
    return f


def spreader(j):
    j["pattern"] = ["WWW", "CPR", "WWW"]
    j["key"]["R"] = RES
rew("botania:mana_spreader", spreader)


def pool(j):
    j["pattern"] = ["RDR", "RRR"]
    j["key"]["D"] = RES
rew("botania:mana_pool", pool)
rew("botania:diluted_mana_pool", pool)

for rid, j in RECIPES.items():
    if rid.endswith("petal_apothecary") and j.get("type") == "minecraft:crafting_shaped" and j["pattern"][1] == " C ":
        def apo(j):
            j["pattern"][1] = " R "
            j["key"]["R"] = RES
        rew(rid, apo)


def swap_ing(old, new):
    """Replace apothecary ingredients naming any id in old with new (once)."""
    def f(j):
        ings = [x for x in j["ingredients"] if x.get("item") not in old]
        j["ingredients"] = ings + ([new] if new else [])
    return f


rew("botania:petal_apothecary/munchdew", swap_ing({"botania:rune_of_gluttony"}, RES))
rew("botania:petal_apothecary/gourmaryllis", swap_ing({"botania:rune_of_fire", "botania:rune_of_summer"}, RES))
rew("botania:petal_apothecary/hopperhock", swap_ing({"botania:rune_of_air"}, RES))
rew("botania:petal_apothecary/rannuncarpus", swap_ing({"botania:rune_of_earth"}, RES))
for f in ("orechid", "orechid_ignem", "loonium"):
    rew(f"botania:petal_apothecary/{f}", swap_ing(set(), {"tag": "c:ingots/platinum"}))


def gaia_pylon(j):
    j["pattern"] = [" D ", "EPE", " L "]
    j["key"]["L"] = {"tag": "c:ingots/platinum"}
rew("botania:gaia_pylon", gaia_pylon)
rew("botania:flugel_tiara", key_set("I", {"tag": "c:ingots/aluminum"}))  # aluminium is what flies (C17, #1386)


def conj(j):
    j["pattern"] = ["SBS", "GPG", "SNS"]
    j["key"]["N"] = {"item": "minecraft:nether_star"}
rew("botania:conjuration_catalyst", conj)
rew("botania:alchemy_catalyst", key_set("B", {"item": "minecraft:cauldron"}))
rew("botania:the_spectator", key_set("E", {"item": "minecraft:amethyst_shard"}))
rew("botania:mana_infusion/manasteel_ingot", lambda j: j.__setitem__("input", {"tag": "c:ingots/steel"}))
rew("botania:mana_infusion/manasteel_block", lambda j: j.__setitem__("input", {"tag": "c:storage_blocks/steel"}))
rew("botania:tools_banner_pattern", lambda j: j.__setitem__("ingredients", [{"item": "minecraft:paper"}, {"tag": "c:ingots/manasteel"}]))
rew("botania:bifrost", lambda j: j.__setitem__("ingredients", [{"item": "botania:alfglass"}, {"tag": "c:dusts/pixie"}]))

# ---------------------------------------------------------------- recipes switched off
EXPLICIT_OFF = [
    # transmutations that make a rationed resource or bypass another family's system
    *[f"mana_infusion/alchemy/{p}" for p in [
        "ender_pearl", "gunpowder_and_flint/flint_from_gunpowder", "gunpowder_and_flint/gunpowder_from_flint",
        "glowstone_and_redstone/glowstone_dust_from_redstone", "glowstone_and_redstone/redstone_from_glowstone_dust",
        "nether_wart", "chorus_flower", "name_tag", "leather", "sand", "red_sand", "andesite", "coarse_dirt", "ice", "soul_soil",
        "potato", "cactus_and_slime/cactus_from_slime_ball", "cactus_and_slime/slime_ball_from_cactus"]],
    # endless ore before Act 8 (rule 7); emeralds are not in the pack
    "mana_infusion/conjuration/coal", "mana_infusion/conjuration/redstone", "mana_infusion/conjuration/quartz",
    "mana_infusion/conjuration/glowstone_dust", 
    "runic_altar/player_head",
]
OFF_PREFIX = ["runic_altar/", "elven_trade/", "terrestrial_agglomeration_plate/", "brew/",
              "mana_infusion/alchemy/crop/", "mana_infusion/alchemy/sapling/", "mana_infusion/alchemy/log/",
              "mana_infusion/alchemy/fish/", "mana_infusion/alchemy/berry/", "mana_infusion/alchemy/stone/",
              "mana_infusion/alchemy/nether_stone/", "mana_infusion/alchemy/fungus/", "mana_infusion/alchemy/stem/"]
OFF_DYNAMIC = ["ancient_will_attach", "black_hole_talisman_extract", "mana_blaster_add_clip", "mana_blaster_add_lens",
               "mana_blaster_remove_lens", "merge_vial", "spell_cloth_apply", "terra_shatterer_tipping",
               "shard_of_laputa_upgrade", "resolute_ivy"]
off = set(f"botania:{p}" for p in EXPLICIT_OFF) | set(f"botania:dynamic/{p}" for p in OFF_DYNAMIC)
for rid, j in RECIPES.items():
    if any(path(rid).startswith(p) for p in OFF_PREFIX):
        off.add(rid)
        continue
    if rid in REW:
        continue
    outs, ins = refs(j, None, set(), set())
    if outs & CUT or ins & CUT:
        off.add(rid)
for rid in sorted(off - set(REW)):
    assert rid in RECIPES, rid
    w(f"recipe/{path(rid)}.json", OFF)
for rid, j in sorted(REW.items()):
    w(f"recipe/{path(rid)}.json", j)

# ---------------------------------------------------------------- moved onto Ars' enchanting apparatus (Act 4 station)


def apparatus(name, reagent, pedestals, result, count, source):
    assert len(pedestals) <= 8, name
    w(f"recipe/apparatus/{name}.json", {
        "neoforge:conditions": BOTH, "type": "ars_nouveau:enchanting_apparatus", "keepNbtOfReagent": False,
        "pedestalItems": pedestals, "reagent": reagent, "result": {"count": count, "id": result}, "sourceCost": source})


for rid, j in RECIPES.items():  # runes: the altar's reagent (livingrock) in the centre, its ingredients on pedestals
    if j.get("type") == "botania:runic_altar":
        out = j["output"]
        apparatus(path(rid).split("/")[-1], j["reagent"], j["ingredients"], out["id"], out.get("count", 1), j["mana"] // 100)
NUG = {"tag": "c:nuggets/terrasteel"}
apparatus("terrasteel_ingot", {"tag": "c:ingots/manasteel"}, [{"tag": "c:gems/mana_pearl"}, {"tag": "c:gems/mana_diamond"}],
          "botania:terrasteel_ingot", 1, 5000)
apparatus("elementium_ingot", {"tag": "c:ingots/manasteel"}, [{"tag": "c:ingots/manasteel"}, NUG], "botania:elementium_ingot", 1, 50)
apparatus("pixie_dust", {"tag": "c:gems/mana_pearl"}, [NUG], "botania:pixie_dust", 1, 50)
apparatus("dragonstone", {"tag": "c:gems/mana_diamond"}, [NUG], "botania:dragonstone", 1, 50)
for name, src, out in [("alfglass", "botania:managlass", "botania:alfglass"),
                       ("dreamwood_log", "botania:livingwood_log", "botania:dreamwood_log"),
                       ("elven_quartz", "minecraft:quartz", "botania:elven_quartz")]:
    apparatus(name, {"item": src}, [{"item": src}] * 7 + [NUG], out, 8, 100)

# ---------------------------------------------------------------- loot
t = jar_json("data/botania/loot_table/injected/minecraft/chests/simple_dungeon.json")
for p in t["pools"]:
    for e in p["entries"]:
        if e.get("name") == "botania:manasteel_ingot":  # Act 4 metal out of Act 0 loot; same weight goes empty
            e.clear()
            e.update({"type": "minecraft:empty", "weight": 25})
w("loot_table/injected/minecraft/chests/simple_dungeon.json", t)
t = jar_json("data/botania/loot_table/gaia_guardian/reward_hard.json")
t["pools"] = [p for p in t["pools"] if not any(e.get("name") in ("botania:ancient_wills", "botania:dice_of_fate")
                                                  for e in p["entries"])]
w("loot_table/gaia_guardian/reward_hard.json", t)
t = jar_json("data/botania/loot_table/equipment/gaia/hard/wither_skeleton.json")
t["pools"][0]["entries"][0]["name"] = "minecraft:stone_sword"  # the elementium sword is cut; the mob drops nothing (below)
w("loot_table/equipment/gaia/hard/wither_skeleton.json", t)
for mode in ("normal", "hard"):
    c = jar_json(f"data/botania/config/gaia/{mode}.json")
    for m in c.get("spawnedMobs", []):
        if "allowEquipmentDrops" in m:
            m["allowEquipmentDrops"] = False  # no vanilla gear from the fight (gear is Tinkers)
    w(f"config/gaia/{mode}.json", c)

# ---------------------------------------------------------------- pack config
CONFIG = """# Botania common config: only the keys the pack changes (NeoForge fills in the rest). Generated by
# tools/progression/generators/botania/botania_gen.py; see docs/progression/families/botania.md.

# Enchanting is Apothic Enchanting's job (docs/progression/magic-roots.md); one enchanting system.
manaEnchanter = false
# Relics (Odin, Thor, Loki, King's Law, Flugel eye, Grisaia, Dice of Fate) are cut: numbers, weapons or other mods' verbs.
relics = false
# Multiplayer pack: the Hand of Ender opens only your own ender chest.
enderPickpocket = false
"""
with open(CFG, "w", encoding="utf-8") as f:
    f.write(CONFIG)
print(f"{len(written)} data files under {DP} ({len(off - set(REW))} off, {len(REW)} rewritten); config {CFG}")
