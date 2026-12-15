#!/usr/bin/env python3
"""The Undergarden (#331): the deep layer below the deep mine, Act 4, with its catacombs at Act 5.

    python3 tools/progression/generators/undergarden/gen_undergarden.py --index DIR

DIR holds index_jars.py output for The Undergarden's jar (The_Undergarden*.json). Writes, re-runnably:
  - docs/progression/ledger/undergarden.csv                every id of the mod: act, gate, change
  - datapacks/exile-progression/data/undergarden/...       recipes off or rewritten, loot overrides, the portal frame
                                                           tag, the diamond ore feature off
  - mods/exile-core/.../exile_core/exile/foods/undergarden.json   the food rows
Loot rewriting reuses the bosses family's rules (bosses/gen_loot.py): cut gear and out-of-act materials become the
table's act materials, emeralds become coins, enchantments are stripped. Bestiary pages: bestiary.py next to this file.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/undergarden.csv is kept by hand now. A run on 30 Nov changed 49 files (192+/3898- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/undergarden.csv"), "generators/undergarden/gen_undergarden.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import csv, fnmatch, importlib.util, json, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
DP = os.path.join(REPO, "datapacks/exile-progression/data")
LEDGER = os.path.join(REPO, "docs/progression/ledger/undergarden.csv")
FOODS = os.path.join(REPO, "mods/exile-core/src/main/resources/data/exile_core/exile/foods/undergarden.json")
_spec = importlib.util.spec_from_file_location("gen_loot", os.path.join(HERE, "..", "bosses", "gen_loot.py"))
gl = importlib.util.module_from_spec(_spec); _spec.loader.exec_module(gl)

NS = "undergarden"
ACT, DEEP = 4, 5                       # the dimension; its catacombs and the Forgotten
BAND, DEEP_BAND = "28-36", "36-45"
GEAR = "Tinkers + Apotheosis (gear family)"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
UG = "the Undergarden: a deepslate-brick portal lit with the Catalyst (steel, Act 4)"
CATACOMBS = "the Undergarden's catacombs (Act 5)"

# ---------------------------------------------------------------- what is cut
GEAR_RE = re.compile(r"^(cloggrum|froststeel|utherium|forgotten|ancient)_(axe|battleaxe|hoe|pickaxe|shovel|sword|helmet|"
                     r"chestplate|leggings|boots|shield)(_.*)?$|^slingshot(_.*)?$|^spear(3d)?(_.*)?$|"
                     r"^forgotten_upgrade_smithing_template$")
GEAR_NOTES = {  # the verbs the cut gear had, for Exile Tinkers (#616)
    "froststeel": "Exile Tinkers material exile_tinkers:froststeel, trait Shatter (half again the damage on a frozen target; Chill was Tinkers' Freezing)",
    "utherium": "Exile Tinkers material exile_tinkers:utherium, trait Rotbane (extra damage to #undergarden:rotspawn)",
    "forgotten": "Exile Tinkers material exile_tinkers:forgotten, trait Homeground (extra damage to the Undergarden's creatures outside c:bosses, faster through its stone)",
    "slingshot": "Tinkers or Exile ranged; its ammo (pebbles, goo, gronglets) stays as throwables",
    "spear": "Denizens spawn with a Tinkers javelin in its place and throw that (Exile Compat's DenizenSpears mixins)",
}
ENCHANTS = ("longevity", "ricochet", "self_sling")

# Spawn gear as Tinkers builds, through Tinkers' own mob equipment (tinkering/mob_equipment, run on FinalizeSpawnEvent
# after the mob's own finalizeSpawn): entity -> [(slot, items it replaces, Tinkers tool, part materials)]. Materials
# come from the Materials tab at or below the mob's act. The Forgotten (Act 5, "armour and bone") get steel, the Act 4
# metal their cloggrum stood beside, on bone; the miner's pickaxe and the champion's broad axe have forgotten-metal heads
# (#616). Denizens
# (Act 4) get wood for wood, and a stone-tipped javelin for their spear: Exile Compat's DenizenSpears mixins let their
# throw goal use it (the mod's goal checks for its own spear).
STEEL, BONE, WOOD, ROCK = "tconstruct:steel", "tconstruct:bone", "tconstruct:wood", "tconstruct:rock"
FORGOTTEN = "exile_tinkers:forgotten"   # forgotten metal, an Exile Tinkers material since #616
SPAWN_GEAR = {
    "forgotten": [
        ("mainhand", ["forgotten_pickaxe"], "pickaxe", [FORGOTTEN, BONE, BONE]),    # the depleted mines' miners
        ("mainhand", ["cloggrum_battleaxe"], "broad_axe", [FORGOTTEN, BONE, STEEL, BONE]),  # the 1-in-50 champion
        ("mainhand", ["cloggrum_sword"], "sword", [STEEL, BONE, BONE]),
        ("mainhand", ["cloggrum_axe"], "hand_axe", [STEEL, BONE, BONE]),
        ("head", ["ancient_helmet"], "plate_helmet", [STEEL, STEEL]),
        ("chest", ["ancient_chestplate", "cloggrum_chestplate"], "plate_chestplate", [STEEL, STEEL]),
        ("legs", ["ancient_leggings"], "plate_leggings", [STEEL, STEEL]),
    ],
    "denizen": [
        ("mainhand", ["spear"], "javelin", [ROCK, WOOD, WOOD, WOOD]),
        ("mainhand", ["minecraft:wooden_sword"], "sword", [WOOD, WOOD, WOOD]),
        ("mainhand", ["minecraft:wooden_axe"], "hand_axe", [WOOD, WOOD, WOOD]),
    ],
}

# ---------------------------------------------------------------- items with their own place
ITEMS = {  # id: (act, gate, change, notes)
    "catalyst": (ACT, "steel, an ender pearl and stone, at the workbench", "recipe",
                 "the key: lights a deepslate- or depthrock-brick frame (the gate); copper in its recipe became steel"),
    "crumbling_catalyst": (DEEP, "cloggrum, depthrock and a forgotten nugget", "keep", "a breakable Catalyst made below: a second way home"),
    "raw_cloggrum": (ACT, "cloggrum ore", "keep", "smelts to cloggrum: Undergarden building metal (bars, tiles, lanterns, bucket)"),
    "cloggrum_ingot": (ACT, "smelt raw cloggrum", "keep", "building metal and the Crumbling Catalyst; not a Tinkers tier (design call 2)"),
    "cloggrum_nugget": (ACT, "cloggrum", "keep", ""),
    "raw_froststeel": (ACT, "froststeel ore in shiverstone (Frostfields)", "keep", ""),
    "froststeel_ingot": (ACT, "smelt raw froststeel", "keep", "Exile Tinkers material exile_tinkers:froststeel: Shatter (#616)"),
    "froststeel_nugget": (ACT, "froststeel", "keep", ""),
    "utheric_shard": (ACT, "utherium ore; utheric growths", "keep", "nine make a cluster"),
    "utheric_cluster": (ACT, "nine utheric shards", "keep", "purified to utherium in a mana pool over a rogdorium block"),
    "utherium_crystal": (ACT, "a utheric cluster in a mana pool over a rogdorium block (Act 3 pool)", "keep",
                         "Exile Tinkers material exile_tinkers:utherium: Rotbane (#616); a utherium block is the corrupting catalyst"),
    "regalium_crystal": (ACT, "regalium ore", "keep", "role: the Stoneborn's barter crystal (they buy and sell for it, in code); trades to coins in #617"),
    "rogdorium": (ACT, "rogdorium ore in dreadrock", "keep", "role: the purifying catalyst (a rogdorium block under a mana pool); Denizen totems"),
    "rogdorium_block": (ACT, "nine rogdorium", "keep", "the purifying catalyst under a mana pool (was the infuser's fuel)"),
    "utherium_block": (ACT, "nine utherium crystals", "keep", "the corrupting catalyst under a mana pool (was the infuser's utherium slot)"),
    "rogdorium_nugget": (ACT, "rogdorium", "keep", ""),
    "forgotten_nugget": (DEEP, "the Forgotten and the Forgotten Guardian", "keep", "nine make a forgotten ingot"),
    "forgotten_ingot": (DEEP, "the Forgotten Guardian; nine forgotten nuggets", "keep",
                        "the Undergarden's core: Exile Tinkers material exile_tinkers:forgotten, Homeground (#616); the Crumbling Catalyst"),
    "brute_tusk": (ACT, "Brutes", "keep", "bone meal; Tinkers material candidate"),
    "goo_ball": (ACT, "Scintling trails", "keep", "throwable; goo blocks, leads, sticky pistons"),
    "twistytwig": (ACT, "wigglewood", "keep", "leads, scaffolding, blisterbombs"),
    "blisterbomb": (ACT, "blisterberries and twistytwigs", "keep", "throwable that bursts into blisterberry gas"),
    "depthrock_pebble": (ACT, "depthrock pebbles", "keep", "throwable"),
    "ditchbulb": (ACT, "ditchbulb plants", "keep", "paste and torches"),
    "ditchbulb_paste": (ACT, "ditchbulbs", "keep", ""),
    "droopvine_item": (ACT, "droopvines", "keep", "food row; glows"),
    "gloomgourd_seeds": (ACT, "gloomgourds", "keep", "farming"),
    "underbeans": (ACT, "underbean bushes", "keep", "food row; farming"),
    "underbean_on_a_stick": (ACT, "underbeans and a fishing rod", "keep", "steers a ridden Dweller"),
    "mogmoss": (ACT, "Mogs", "keep", "rugs"), "blue_mogmoss": (ACT, "Smog Mogs", "keep", "rugs"),
    "gwibling_bucket": (ACT, "a Gwibling in a bucket", "keep", "jar and aquarium critter"),
    "virulent_mix_bucket": (ACT, "virulent mix pools", "keep", "the infected-depths fluid; Virulence"),
    "denizen_mask": (ACT, "Denizen camps", "keep", "a head-slot cosmetic, no armour: decor 1, a trophy"),
    "music_disc_gloomper_anthem": (ACT, "Gloompers; depleted mines", "keep", ""),
    "music_disc_gloomper_secret": (ACT, "depleted mines", "keep", ""),
    "music_disc_limax_maximus": (ACT, "depleted mines", "keep", ""),
    "music_disc_mammoth": (ACT, "Denizen camps", "keep", ""),
    "music_disc_relict": (DEEP, "the catacombs; the Forgotten Guardian", "keep", ""),
}
FOOD = {  # id: (calories, carbs, protein, fat, vitamins, tier, group, poison) after the vanilla rows they copy
    "droopvine_item": (80, 4, 0, 0, 7, "raw", "fruit", 0), "underbeans": (120, 8, 3, 0, 4, "raw", "root", 0),
    "roasted_underbeans": (250, 10, 4, 0, 4, "campfire", "cooked", 0), "blisterberry": (80, 4, 0, 0, 6, "raw", "fruit", 0),
    "rotten_blisterberry": (60, 3, 0, 0, 2, "raw", "never", 0.8), "goo_ball": (40, 2, 0, 0, 0, "raw", "never", 0.3),
    "gloomgourd_pie": (900, 14, 3, 8, 6, "complex", "cooked", 0), "raw_dweller_meat": (300, 0, 9, 6, 0, "raw", "raw_meat", 0.1),
    "dweller_steak": (400, 0, 12, 8, 0, "campfire", "cooked", 0), "raw_gwibling": (200, 0, 8, 2, 1, "raw", "raw_fish", 0.1),
    "cooked_gwibling": (300, 0, 12, 4, 2, "campfire", "cooked", 0), "raw_gloomper_leg": (250, 0, 8, 4, 0, "raw", "raw_meat", 0.1),
    "gloomper_leg": (350, 0, 11, 6, 0, "campfire", "cooked", 0), "blood_globule": (60, 0, 2, 0, 1, "raw", "never", 0.3),
    "bloody_stew": (450, 8, 6, 2, 8, "cooked", "cooked", 0), "inky_stew": (450, 8, 4, 2, 10, "cooked", "cooked", 0),
    "indigo_stew": (450, 8, 4, 2, 10, "cooked", "cooked", 0), "veiled_stew": (450, 8, 4, 2, 10, "cooked", "cooked", 0),
    "slop_bowl": (200, 6, 2, 1, 2, "cooked", "cooked", 0.2),
}
BLOCK_GLOBS = [  # glob, name, act, gate, station, skill, level, change, notes; later rows win (ores after the stone palettes)
    ("*", "Undergarden blocks (anything not listed)", ACT, UG, "", "", "", "keep", "catch-all"),
    ("*grongle*", "Grongle wood set", ACT, "felled in the Undergarden; pieces at the carpentry bench", "exile:carpentry_bench", "construction", 28, "keep", "decor (rule 6)"),
    ("*smogstem*", "Smogstem wood set", ACT, "felled in the Undergarden; pieces at the carpentry bench", "exile:carpentry_bench", "construction", 28, "keep", "decor (rule 6)"),
    ("*wigglewood*", "Wigglewood wood set", ACT, "felled in the Undergarden; pieces at the carpentry bench", "exile:carpentry_bench", "construction", 28, "keep", "decor (rule 6)"),
    ("*ancient_root*", "Ancient root wood set", DEEP, "the Forgotten Field's old trees; pieces at the carpentry bench", "exile:carpentry_bench", "construction", 36, "keep", "decor (rule 6)"),
    ("*depthrock*", "Depthrock palette", ACT, "Undergarden stone; pieces at the masonry table", "exile:masonry_table", "construction", 28, "keep", "decor; depthrock bricks also frame the portal"),
    ("*shiverstone*", "Shiverstone palette", ACT, "Frostfields stone; pieces at the masonry table", "exile:masonry_table", "construction", 28, "keep", "decor"),
    ("*tremblecrust*", "Tremblecrust palette", ACT, "deep Undergarden stone; pieces at the masonry table", "exile:masonry_table", "construction", 28, "keep", "decor"),
    ("*dreadrock*", "Dreadrock palette", ACT, "dreadrock spires; pieces at the masonry table", "exile:masonry_table", "construction", 28, "keep", "decor"),
    ("*_ore", "Undergarden ores", ACT, "mined in the Undergarden", "", "mining", 28, "keep",
     "Undergarden-only, so exile-ores stays the one Overworld ore table; coal, iron and gold ores drop vanilla's"),
    ("*diamond_ore", "Undergarden diamond ores", ACT, "not generated: diamond is an Act 6 material", "", "", "", "worldgen",
     "placed_feature undergarden:diamond_ore places none"),
    ("forgotten_block", "Block of Forgotten Metal", DEEP, "nine forgotten ingots", "", "", "", "keep", "storage"),
    ("undergarden_portal", "Undergarden Portal", ACT, "made by the Catalyst", "", "", "", "hide", "technical block"),
    ("carved_gloomgourd", "Carved Gloomgourd", ACT, "carve a gloomgourd", "", "", "", "keep", "on a body of blocks it builds a Minion, a turret ally"),
]
CUTS = {  # id: (kind, what does the job, why) -- rule 1, one mod per job
    "infuser": ("block", "botania:mana_pool (mechanic:mana_pool_infusion, the one single-item infuser)",
                "its four recipes are mana infusions now, over a rogdorium block (purifying) or a utherium block (corrupting)"),
    "cloggrum_bucket": ("item", "minecraft:bucket (the one bucket)",
                        "a second bucket system (water, lava, milk, mobs); virulent mix has its own bucket item"),
}
# The infuser's recipes as mana-pool infusions (Botania's format, as Ars' essences already are): id -> (input, output,
# mana, catalyst block). Purifying recipes stand on rogdorium, corrupting ones on utherium.
INFUSIONS = {
    "utherium_crystal": ("undergarden:utheric_cluster", "undergarden:utherium_crystal", 3000, "undergarden:rogdorium_block"),
    "rogdoric_gronglet": ("undergarden:gronglet", "undergarden:rogdoric_gronglet", 1000, "undergarden:rogdorium_block"),
    "denizen_totem": ("undergarden:ancient_root", "undergarden:denizen_totem", 2000, "undergarden:rogdorium_block"),
    "utheric_gronglet": ("undergarden:gronglet", "undergarden:utheric_gronglet", 1000, "undergarden:utherium_block"),
}
MOBS = {  # entity: (kind, act, band, where, note)
    "rotling": ("mob", ACT, BAND, "everywhere but the Frostfields' heart", "rotspawn"),
    "rotwalker": ("mob", ACT, BAND, "everywhere", "rotspawn"),
    "rotbelcher": ("mob", ACT, BAND, "everywhere", "rotspawn; spits"),
    "rotbeast": ("mob", ACT, BAND, "the depths, infected depths and smog spires", "rotspawn; the heaviest of them"),
    "brute": ("mob", ACT, BAND, "forests and fields", "neutral until hit; drops tusks"),
    "dweller": ("mob", ACT, BAND, "forests and smog spires", "rideable; steered with an underbean on a stick"),
    "greater_dweller": ("mob", ACT, BAND, "the depths", "rideable"),
    "gloomper": ("mob", ACT, BAND, "forests and bogs", "food"),
    "gwib": ("mob", ACT, BAND, "the ancient and icy seas", "hostile in water"),
    "gwibling": ("mob", ACT, BAND, "the ancient and icy seas", "food; bucketable"),
    "mog": ("mob", ACT, BAND, "forests and fields", "mogmoss"),
    "smog_mog": ("mob", ACT, BAND, "smog spires and the barren abyss", "blue mogmoss"),
    "muncher": ("mob", ACT, BAND, "everywhere", ""),
    "nargoyle": ("mob", ACT, BAND, "everywhere", ""),
    "scintling": ("mob", ACT, BAND, "forests, bogs and seas", "leaves goo"),
    "sploogie": ("mob", ACT, BAND, "everywhere", ""),
    "stoneborn": ("mob", ACT, BAND, "forests and fields", "trades: check its wares in play (#617)"),
    "denizen": ("mob", ACT, BAND, "the depths; Denizen camps", "camp chests, masks, totems"),
    "minion": ("mob", ACT, BAND, "built by players from a carved gloomgourd", "a turret ally"),
    "mysterious_pot": ("mob", DEEP, DEEP_BAND, "the catacombs", "a pot that is not one"),
    "forgotten": ("mob", DEEP, DEEP_BAND, "the catacombs", "drops forgotten nuggets"),
    "forgotten_guardian": ("miniboss", DEEP, DEEP_BAND, "the catacombs", "drops the forgotten ingot: the Undergarden's core"),
}
TABLE_ACT = {"chests/catacombs": DEEP, "chests/denizen_camp": ACT, "chests/depleted_mine/mound": ACT,
             "chests/depleted_mine/normal": ACT, "pots/forgotten_vestige/house": DEEP}
STRUCTS = {"catacombs": DEEP, "forgotten_vestige": DEEP, "denizen_camp": ACT, "depleted_mine": ACT}
# The portal frame: deepslate and depthrock masonry only, so the way down is built where the deep mine ends.
FRAME = ["minecraft:deepslate_bricks", "minecraft:cracked_deepslate_bricks", "minecraft:deepslate_tiles",
         "minecraft:cracked_deepslate_tiles", "minecraft:polished_deepslate", "minecraft:reinforced_deepslate",
         "undergarden:depthrock_bricks", "undergarden:depthrock_tiles", "undergarden:polished_depthrock",
         "undergarden:shiverstone_bricks", "undergarden:dreadrock_bricks"]

# ---------------------------------------------------------------- helpers
rows = []
def row(item, name, kind, act, gate, change, station="", skill="", level="", mech="", repl="", notes=""):
    rows.append([NS, item, name, kind, "-" if change == "cut" else act, gate, station, skill, level, change, mech, repl, notes])

def W(path, obj):
    full = os.path.join(DP, path); os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f: json.dump(obj, f, indent=2); f.write("\n")

def load(idx):
    for n in sorted(os.listdir(idx)):
        if n.startswith("The_Undergarden") and n.endswith(".json"): return json.load(open(os.path.join(idx, n)))
    sys.exit("no index for The Undergarden in " + idx)

def name_of(d, p):
    return d["lang"].get(f"item.{NS}.{p}") or d["lang"].get(f"block.{NS}.{p}") or ""

_base_is_gear = gl.is_gear
def is_gear(i):
    if ":" not in i: return False
    if i.startswith(NS + ":"): return bool(GEAR_RE.match(i.split(":", 1)[1]))
    return _base_is_gear(i)
gl.is_gear = is_gear  # teach the bosses rules this mod's gear

def gear_note(p):
    return next((n for k, n in GEAR_NOTES.items() if p.startswith(k)), "")

# ---------------------------------------------------------------- ledger
def ledger(d):
    blocks = {b.split(":", 1)[1] for b in d["blocks"]}
    for g in BLOCK_GLOBS:
        glob_, name, act, gate, st, sk, lv, change, notes = g
        item = f"{NS}:{glob_}"
        row(item, name, "block", act, gate, change, st, sk, lv, "datapack" if change != "keep" else "none", notes=notes)
    gear = sorted(i.split(":", 1)[1] for i in d["items"] if is_gear(i))
    for p in gear:
        row(f"{NS}:{p}", name_of(d, p), "item", "-", "removed: all gear is Tinkers", "cut", mech="datapack", repl=GEAR,
            notes=(gear_note(p) + "; " if gear_note(p) else "") + "recipe off, out of every loot table")
    for p, (act, gate, change, notes) in ITEMS.items():
        row(f"{NS}:{p}", name_of(d, p), "block" if p in blocks else "item", act, gate, change,
            mech="datapack" if change != "keep" else "none", notes=notes)
    for p, (kind, repl, why) in CUTS.items():
        row(f"{NS}:{p}", name_of(d, p), kind, "-", "removed: " + why, "cut", mech="datapack", repl=repl, notes="recipe off")
    for p in FOOD:
        if p not in ITEMS:
            row(f"{NS}:{p}", name_of(d, p), "item", ACT, "Undergarden plants and game", "keep", mech="none", notes="food row")
    row(f"{NS}:*_spawn_egg", "Undergarden spawn eggs", "item", 0, "creative only", "hide", mech="datapack")
    for p in ("*_boat", "*_chest_boat"):
        row(f"{NS}:{p}", "Undergarden boats", "item", ACT, "Undergarden planks", "keep", mech="none", notes="transport on its seas")
    for e in ENCHANTS:
        row(f"enchantment:{NS}:{e}", e.replace("_", " ").title(), "enchantment", "-",
            "slingshot enchantments, gone with the slingshot; not in the enchanting tags (replace:true lists)", "cut",
            mech="datapack", repl="Tinkers modifier (gear family)")
    for e, (kind, act, band, where, note) in MOBS.items():
        row(f"mob:{NS}:{e}", d["lang"].get(f"entity.{NS}.{e}", e), kind, act, f"{where}; level band {band}",
            "loot" if e != "minion" else "keep", mech="datapack" if e != "minion" else "none",
            notes=(note + "; " if note else "") + "bestiary page in Exile Core")
    row(f"dimension:{NS}:{NS}", "The Undergarden", "dimension", ACT, UG, "gate", mech="datapack",
        notes="the deep layer below the deep mine (#331, #321); small beside the Reaches. Its catacombs are Act 5")
    for s, act in STRUCTS.items():
        row(f"structure:{NS}:{s}", s.replace("_", " ").title(), "structure", act, CATACOMBS if act == DEEP else UG, "loot" if s != "forgotten_vestige" else "keep",
            mech="datapack" if s != "forgotten_vestige" else "none")
    row(f"mechanic:{NS}:portal_frame", "The Undergarden portal frame", "mechanic", ACT,
        "deepslate or depthrock masonry (undergarden:portal_frame_blocks, replaced)", "gate", mech="datapack",
        notes="stone bricks no longer work: the portal is built at the bottom of the deep mine")
    row(f"mechanic:{NS}:infusing", "Infusing (purifying and corrupting)", "mechanic", ACT, "a mana pool over a rogdorium or utherium block",
        "merge", mech="datapack", repl="botania:mana_pool", notes="the infuser's four recipes, as botania:mana_infusion with a catalyst")
    row(f"mechanic:{NS}:spawn_gear", "Forgotten and Denizen spawn gear", "mechanic", DEEP,
        "Forgotten: steel-on-bone Tinkers pickaxe, broad axe, sword or hand axe and steel plate armour; Denizens: wooden "
        "Tinkers sword, hand axe or stone-tipped javelin", "merge", mech="datapack",
        repl="Tinkers mob equipment (undergarden/tinkering/mob_equipment)",
        notes="was ancient armour, cloggrum and forgotten weapons, vanilla wooden tools and the spear; Denizens throw the "
              "javelin through Exile Compat's DenizenSpears mixins; forgotten metal heads once #616 lands")
    row(f"mechanic:{NS}:held_gear_drops", "Cut gear in Undergarden mobs' drops", "mechanic", "-",
        "any cut gear a mob still holds (spawned before the swap, or by a spawner that skips it)", "cut", mech="datapack",
        repl="Exile Frontier CutDrops (#exile_frontier:cut_from_drops/undergarden)")
    row(f"mechanic:{NS}:utheric_infection", "Utheric infection", "mechanic", ACT, "utheric growths and the infected depths", "keep",
        mech="none", notes="a hazard; Virulent Resistance from purified food. A pollution cousin of #321's firedamp")
    row(f"mechanic:{NS}:stoneborn_trades", "Stoneborn trades", "mechanic", ACT, "Stoneborn in the forests", "hook",
        mech="core-hook", notes="its wares are in code; bring them to the pack's coins and acts (#617)")
    row(f"loot:{NS}:*", "Undergarden chests and drops", "loot", ACT, "per table: Act 4, the catacombs Act 5", "loot",
        mech="datapack", notes="gear and diamonds out (act materials in their place), enchantments stripped")

# ---------------------------------------------------------------- data pack
def datapack(d):
    for rid, r in sorted(d["recipes"].items()):
        if not rid.startswith(NS + ":"): continue
        res = r.get("result"); out = res.get("id", "") if isinstance(res, dict) else ""
        if is_gear(out) or out.split(":")[-1] in CUTS or r.get("type") == "undergarden:infuser_conversion":
            W(f"{NS}/recipe/{rid.split(':')[1]}.json", OFF)
    for name, (inp, outp, mana, cat) in INFUSIONS.items():
        W(f"{NS}/recipe/mana_infusion/{name}.json", {
            "type": "botania:mana_infusion", "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "botania"}],
            "input": {"item": inp}, "mana": mana, "output": {"count": 1, "id": outp},
            "catalyst": {"type": "botania:block", "block": cat}})
    # CutDrops: the gear Forgotten and Denizens spawn holding (a sub-tag the depths generator's tag includes)
    W("exile_frontier/tags/item/cut_from_drops/undergarden.json", {
        "_comment": "Generated by tools/progression/generators/undergarden: cut gear Undergarden mobs spawn with",
        "replace": False, "values": [{"id": i, "required": False} for i in sorted(x for x in d["items"] if is_gear(x))]})
    for mob, swaps in SPAWN_GEAR.items():
        W(f"{NS}/tinkering/mob_equipment/{mob}.json", {
            "_comment": "Generated by tools/progression/generators/undergarden (SPAWN_GEAR): its spawn gear as Tinkers builds",
            "conditions": [{"type": "neoforge:mod_loaded", "modid": m} for m in (NS, "tconstruct")],
            "entity": f"{NS}:{mob}",
            "equip": [{"chance": 1.0, "slot": slot, "priority": 100, "tool": f"tconstruct:{tool}",
                       "match": {"type": "mantle:set", "items": [i if ":" in i else f"{NS}:{i}" for i in items]},
                       "materials": [{"type": "tconstruct:fixed", "material": m} for m in mats]}
                      for slot, items, tool, mats in swaps]})
    cat = dict(d["recipes"]["undergarden:catalyst"])
    cat["key"] = dict(cat["key"], C={"tag": "c:ingots/steel"})
    W(f"{NS}/recipe/catalyst.json", cat)
    W(f"{NS}/tags/block/portal_frame_blocks.json", {"replace": True, "values": FRAME})
    pf = d["worldgen"]["worldgen/undergarden:placed_feature/diamond_ore"]
    W(f"{NS}/worldgen/placed_feature/diamond_ore.json",
      dict(pf, placement=[{"type": "minecraft:count", "count": 0}] + [p for p in pf["placement"] if p.get("type") != "minecraft:count"]))
    report = {}
    for tid, tbl in sorted(d["loot_tables"].items()):
        path = tid.split(":", 1)[1]
        if not tid.startswith(NS + ":") or path.startswith("blocks/"): continue
        mob = path.split("/")[-1] if path.startswith("entities/") else None
        act = TABLE_ACT.get(path) or (MOBS[mob][1] if mob in MOBS else ACT)
        if path == "entities/forgotten_guardian":
            out = gl.boss([gl.it("undergarden:forgotten_ingot", 1, 2), gl.it("undergarden:forgotten_nugget", 4, 12)], DEEP, 4, 8,
                          extra=[{"rolls": 1, "entries": [gl.it("undergarden:music_disc_relict"), {"type": "minecraft:empty", "weight": 9}]}])
            changes = ["custom: the forgotten ingot (core), nuggets, 4-8 sapphire beads, a disc"]
        else:
            ctx = gl.Ctx(act, tid); out = gl.rewrite_table(tbl, ctx); changes = sorted(set(ctx.changes))
            if not changes: continue
        W(f"{NS}/loot_table/{path}.json", out); report[tid] = (act, changes)
    return report

def foods():
    out = {}
    for p, (cal, ca, pr, fa, vi, tier, group, poison) in FOOD.items():
        e = {"calories": cal, "carbs": ca, "protein": pr, "fat": fa, "vitamins": vi, "tier": tier, "group": group}
        if poison: e["poison"] = poison
        out[f"{NS}:{p}"] = e
    with open(FOODS, "w") as f: json.dump(out, f, indent=2); f.write("\n")

def main(argv):
    idx = argv[argv.index("--index") + 1] if "--index" in argv else _IDX
    d = load(idx)
    ledger(d); report = datapack(d); foods()
    header = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
    with open(LEDGER, "w", newline="") as f:
        w = csv.writer(f, lineterminator="\n"); w.writerow(header); w.writerows(rows)
    for tid, (act, ch) in sorted(report.items()):
        print(f"{tid} (Act {act}): {', '.join(ch)}")
    print(len(rows), "ledger rows;", len(report), "loot overrides")

if __name__ == "__main__":
    main(sys.argv[1:])
