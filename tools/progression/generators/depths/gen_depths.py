#!/usr/bin/env python3
"""Depths family (#327, #328, #574): Aquamirae's Ice Maze at Acts 3 to 5, Deeper and Darker's Otherside at Act 6, and
Alex's Caves' six cave biomes at Acts 2 to 8 (gen_alexscaves.py).

    python3 tools/progression/generators/depths/gen_depths.py --index DIR

DIR holds index_jars.py output for the jars (aquamirae*, deeperdarker*, alexscaves*). Writes, re-runnably:
  - docs/progression/ledger/depths.csv                          every id of the three mods: act, gate, change
  - datapacks/exile-progression/data/aquamirae|deeperdarker|alexscaves/... loot overrides, recipes off or rewritten,
    loot modifiers off, two emerald ore placements off
  - Exile Core foods/alexscaves.json and furniture/alexscaves.json
Loot rewriting reuses the bosses family's rules (bosses/gen_loot.py): vanilla and cut gear become the table's act
materials, emeralds become coins, enchantments are stripped.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/depths.csv is kept by hand now. A run on 30 Nov changed 117 files (651+/3440- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/depths.csv"), "generators/depths/gen_depths.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import csv, importlib.util, json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_alexscaves

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
DP = os.path.join(REPO, "datapacks/exile-progression/data")
LEDGER = os.path.join(REPO, "docs/progression/ledger/depths.csv")
_spec = importlib.util.spec_from_file_location("gen_loot", os.path.join(HERE, "..", "bosses", "gen_loot.py"))
gl = importlib.util.module_from_spec(_spec); _spec.loader.exec_module(gl)

GEAR = "Tinkers + Apotheosis (gear family)"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
MAZE = "the Ice Maze (Aquamirae's frozen-ocean biome)"
OTHERSIDE = "the Otherside: the Ancient City portal lit with the Heart of the Deep, the Warden's drop (Act 6)"

# ---------------------------------------------------------------- Aquamirae
AQ_GEAR = {  # id: (Tinkers idea or what does the job, note)
    "terrible_helmet": "", "terrible_chestplate": "", "terrible_leggings": "", "terrible_boots": "",
    "terrible_cleaver": "", "terrible_blade": "", "terrible_fang": "", "terrible_chakram": "",
    "terrible_upgrade_smithing_template": "", "abyssal_upgrade_smithing_template": "",
    "abyssal_tiara": "", "abyssal_heaume": "", "abyssal_brigandine": "", "abyssal_leggings": "", "abyssal_boots": "",
    "remnant_saber": "", "shatterblade": "", "shatterspike": "", "dagger_of_greed": "Tinkers modifier idea: Greed (coins on kill)",
    "tidepiercer": "Tinkers modifier idea: Tidepiercer (more damage below sea level); Cornelia drops it by code, the cut-drops hook removes it",
    "maze_rose": "", "tempest_trident": "", "jawbreaker": "", "dreadwake": "Tinkers modifier idea: Dreadwake (execute below a threshold)",
    "rune_of_the_storm": "Tinkers modifier idea: Storm Rune (stronger in cold biomes); its rune smithing recipe is off",
}
AQ_DIVING = {"salvager_helmet", "salvager_suit", "salvager_waders", "salvager_boots"}
AQ_ACT = {  # id: (act, gate, change, notes)
    "fin": (3, "Ice Maze fish and eels", "keep", "Tinkers material candidate (#347)"),
    "esca": (3, "Anglerfish lure; ship stores", "keep", "light-giving lure: lamps and bubbles"),
    "sharp_bones": (3, "Maze creatures", "keep", "Tinkers material candidate (#347); bone meal"),
    "angler_fang": (4, "Anglerfish", "keep", "Tinkers material candidate (#347); bone meal"),
    "abyssal_amethyst": (4, "Maze Mother; treasure pouches", "keep", "Abyssal Sight: one on a Tinkers helmet, night vision while under water (#347)"),
    "ship_graveyard_echo": (4, "the Shipbreaker's trace; deep maze creatures", "keep", "the Echo Compass's charge"),
    "maelstrom_vestige": (5, "the frozen chest", "keep", "Tinkers material candidate (#347); its only recipe (Dreadwake) is off"),
    "niveis_tear": (4, "Ice Maze", "keep", "check its use in play"),
    "dead_sea_scroll": (4, "Eels", "keep", "check its use in play"),
    "void_squid": (4, "treasure pouches", "keep", "food with a code effect (hunger in place of health); food row"),
    "shell_horn": (5, "Maze captains on frozen pirate ships", "keep", "summons Captain Cornelia near water in the Ice Maze (the Act 5 boss call)"),
    "frozen_key": (5, "Captain Cornelia's drop", "keep", "opens the frozen chest deep in the maze"),
    "echo_compass": (4, "a compass and a Ship Graveyard Echo", "keep", "points to the nearest echo: an exploration verb"),
    "logbook": (3, "pirate ships, outposts and shelters", "keep", "lore book; a rumor-map source (inspiration idea 2)"),
    "luminescent_bubble": (3, "esca and oxyhelium", "keep", "light"),
    "luminescent_lamp": (3, "esca, oxyhelium and a stick", "keep", "light; decor 1 (furniture row)"),
    "oxyhelium": (3, "grows under the maze ice", "keep", "plant: sticks"),
    "wisteria_niveis": (3, "grows on the maze ice", "keep", "plant: green dye"),
    "esca_skewer": (3, "a stick, wisteria, esca and oxyhelium", "keep", "food row"),
    "spinefish": (3, "Spinefish", "keep", "food row; Tide 2 may add it to the frozen-ocean catch (#322)"),
    "cooked_spinefish": (3, "cook a spinefish", "keep", "food row"),
    "jellyfish_jelly": (4, "Abyssal Scyphoid", "keep", "food row"),
    "sea_stew": (3, "spinefish, fin and oxyhelium", "keep", "food row"),
    "sea_casserole": (4, "treasure pouches", "keep", "food row"),
    "poseidon_breakfast": (4, "spinefish, esca and jelly", "keep", "food row"),
    "music_disc_horizon": (4, "ship holds", "keep", ""),
    "music_disc_forsaken_drownage": (5, "Captain Cornelia", "keep", ""),
    "cracked_record": (4, "treasure pouches", "keep", ""),
    "pirate_pouch": (3, "found in the maze; right-click to open", "hide", "loot container, not craftable"),
    "treasure_pouch": (4, "maze creatures and Cornelia; right-click to open", "hide", "loot container, not craftable"),
    "frozen_chest": (5, "deep in the maze; the Frozen Key opens it", "hide", "structure container"),
    "golden_moth_jar": (3, "a Golden Moth bottled by Aquamirae's own code", "merge", "one jar: the moth joins supplementaries:jar_catchable (#314)"),
    "handheld_2x": (0, "technical model", "hide", ""),
}
for p in ("painting_anglerfish", "painting_aurora", "painting_oxyhelium", "painting_tortured_soul"):
    AQ_ACT[p] = (5, "the frozen chest", "keep", "collectible painting: decor 2 (furniture row), a museum piece")
AQ_MOBS = {  # entity: (kind, act, band, habitat note, behaviour)
    "golden_moth": ("mob", 3, "20-28", "maze arches", "drops gold; jar_catchable"),
    "scuttler": ("mob", 3, "20-28", "maze ice", ""),
    "shellback": ("mob", 3, "20-28", "maze shallows", ""),
    "spinefish": ("mob", 3, "20-28", "maze water", ""),
    "maw": ("mob", 3, "20-28", "maze water", ""),
    "abyssal_scyphoid": ("mob", 4, "28-36", "deep maze water", ""),
    "anglerfish": ("mob", 4, "28-36", "deep maze water", ""),
    "eel": ("mob", 4, "28-36", "burrows in the maze floor", ""),
    "tortured_soul": ("mob", 4, "28-36", "pirate shelters", ""),
    "maze_mother": ("miniboss", 4, "28-36", "deep maze water", "drops abyssal amethyst: the Act 4 maze prize"),
    "captain_cornelia": ("boss", 5, "36-45", "called with the Shell Horn near maze water", "drops the Frozen Key, treasure pouches, cobalt and 6-10 sapphire beads"),
}
# Bestiary pages (Exile Frontier ships them): entity -> (weaknesses, resistances); kind, act and level come from the
# mob tables, the level is the middle of the band. Lore and behaviour lines are in Frontier's en_us.json.
AQ_HABITAT = ["minecraft:deep_frozen_ocean", "minecraft:deep_cold_ocean"]  # aquamirae-common ice_maze_biomes (default kept)
DD_HABITAT = ["deeperdarker:otherside"]
BESTIARY = {
    "aquamirae": {"golden_moth": ([], []), "scuttler": (["blunt"], ["cold"]), "shellback": (["blunt"], ["blades", "cold"]),
                  "spinefish": (["fire"], ["cold"]), "maw": (["fire"], ["cold"]), "abyssal_scyphoid": (["lightning"], ["cold"]),
                  "anglerfish": (["fire"], ["cold"]), "eel": (["piercing"], ["cold"]), "tortured_soul": (["fire"], ["cold"]),
                  "maze_mother": (["blunt", "fire"], ["cold"]), "captain_cornelia": (["fire"], ["cold"])},
    "deeperdarker": {"sculk_snapper": (["blunt"], []), "sculk_leech": (["fire"], []), "sculk_centipede": (["blunt"], []),
                     "shattered": (["piercing"], []), "shriek_worm": (["ranged"], ["blunt"]), "sludge": (["fire"], ["blunt"]),
                     "angler_fish": (["fire"], []), "anger_pot": (["blunt"], ["blades"]), "fear_pot": (["blunt"], ["blades"]),
                     "sorrow_pot": (["blunt"], ["blades"]), "stalker": (["fire"], ["piercing"])},
}
STRUCT_HABITAT = {"tortured_soul": ["aquamirae:pirate_shelter"], "anger_pot": ["deeperdarker:ancient_temple"],
                  "fear_pot": ["deeperdarker:ancient_temple"], "sorrow_pot": ["deeperdarker:ancient_temple"],
                  "stalker": ["deeperdarker:ancient_temple"]}
FRONTIER = os.path.join(REPO, "mods/exile-frontier/src/main/resources/data")

AQ_TABLE_ACT = {"chests/camp_barrel": 3, "chests/maze_camp_chest": 3, "chests/ship_1": 3, "chests/ship_2": 4,
                "chests/frozen_chest": 5, "stashes/pirate_pouch": 3, "stashes/treasure_pouch": 4,
                "entities/maze_captain": 3, "entities/maze_pillager": 3, "entities/maze_vindicator": 3}
AQ_STRUCTS = {"pirate_ship": 3, "pirate_outpost": 3, "shipwreck": 3, "surface/arch": 3, "surface/spiral": 3, "pirate_shelter": 4}

# ---------------------------------------------------------------- Deeper and Darker
DD_GEAR_GLOBS = [
    ("deeperdarker:resonarium_*", "Resonarium tools and armour (with trim models)", ""),
    ("deeperdarker:warden_*", "Warden tools and armour (with trim models)", ""),
    ("deeperdarker:sonorous_staff*", "Sonorous Staff", "Iron's Spells' eldritch school (Act 6) carries the sonic boom"),
    ("deeperdarker:soul_elytra*", "Soul Elytra", "Exile Tinkers wings (gear family)"),
]
DD_KEEP_AFTER_GEAR = {  # ids that the gear globs above would catch but are materials
    "resonarium": (6, "Sludge", "Sonic Ward: two on a Tinkers armour piece, each piece a fifth off the Warden's sonic boom (#347)"),
    "warden_carapace": (6, "the Warden; Ancient City and temple chests", "rings the ancient compass; the reinforced echo shard it made is cut (#347)"),
}
DD_ITEMS = {  # id: (act, gate, change, notes)
    "heart_of_the_deep": (6, "the Warden's drop", "keep", "the key to the Otherside portal; rung 6's Echo Heart, renamed in the style pass"),
    "reinforced_echo_shard": (-1, "removed: its uses (warden armour, Soul Elytra) are cut", "cut", "deeperdarker:resonarium (Sonic Ward, #347)"),
    "ancient_compass": (6, "a compass ringed with warden carapace", "keep", "points to the Otherside's ancient temples"),
    "ancient_compass_*": (6, "technical model", "hide", "compass needle frames"),
    "resonarium_plate": (-1, "removed: its only use is resonarium armour", "cut", "Tinkers + Apotheosis (gear family)"),
    "resonarium_upgrade_smithing_template": (-1, "removed: gear template", "cut", GEAR),
    "warden_upgrade_smithing_template": (-1, "removed: gear template", "cut", GEAR),
    "soul_crystal": (6, "Stalkers; temple fountains", "keep", "Soulbound: Tinkers' keep-through-death modifier takes a soul crystal, not an echo shard (#347)"),
    "soul_dust": (6, "Sculk Leeches and Snappers", "keep", ""),
    "sculk_bone": (6, "Shattered", "keep", "Echolocation: three on a Tinkers helmet light moving creatures within 16 blocks (#347)"),
    "grime_ball": (6, "Otherside grime", "keep", "fires to grime bricks"),
    "grime_brick": (6, "a fired grime ball", "keep", ""),
    "gleam_gel": (6, "sculk gleam", "keep", "light"),
    "lite": (6, "gleam gel", "keep", "light"),
    "angler_fish": (6, "Otherside Angler Fish", "keep", "food row"),
    "cooked_angler_fish": (6, "cook an angler fish", "keep", "food row"),
    "bloom_berries": (6, "blooming stems", "keep", "food row"),
    "*_gloomsherd": (6, "Otherside pots and amber", "keep", "pottery sherds: decor"),
    "gloomsherd": (6, "Otherside pots", "keep", "pottery sherd"),
    "*sculk_transmitter*": (-1, "removed: wireless redstone", "cut", "create:redstone_link"),
    "*_spawn_egg": (0, "creative only", "hide", ""),
}
DD_BLOCK_GLOBS = [  # glob, name, act, gate, station, skill, level, notes
    ("deeperdarker:*", "Deeper and Darker blocks (anything not listed)", 6, OTHERSIDE, "", "", "", "catch-all"),
    ("deeperdarker:echo_*", "Echo wood set", 6, "Felled in the Otherside; pieces at the carpentry bench", "exile:carpentry_bench", "construction", 38, "decor (rule 6); Every Compat completes the set"),
    ("deeperdarker:*bloom*", "Bloom wood set", 6, "Felled in the Otherside; pieces at the carpentry bench", "exile:carpentry_bench", "construction", 38, "decor (rule 6)"),
    ("deeperdarker:*gloomslate*", "Gloomslate palette", 6, "Otherside stone; pieces at the masonry table", "exile:masonry_table", "construction", 38, "decor"),
    ("deeperdarker:*sculk_stone*", "Sculk stone palette", 6, "Otherside stone; pieces at the masonry table", "exile:masonry_table", "construction", 38, "decor"),
    ("deeperdarker:*sculk_grime*", "Sculk grime palette", 6, "grime bricks at the masonry table", "exile:masonry_table", "construction", 38, "decor"),
    ("deeperdarker:*_ore", "Otherside ores", 6, "mined in the Otherside", "", "mining", 38, "drop vanilla raw ores; Otherside-only, so exile-ores stays the one Overworld ore table"),
    ("deeperdarker:*_emerald_ore", "Otherside emerald ores", -1, "removed: emerald is gone (coins are never made)", "", "", "", "not placed (their ore features are no_op); smelting, blasting and crushing recipes off"),
    ("deeperdarker:soundproof_glass", "Soundproof Glass", 6, "glass and sculk", "", "", "", "blocks vibrations: a stealth verb for Ancient Cities"),
]
DD_MOBS = {
    "sculk_snapper": ("mob", 6, "45-55", "Otherside; tames with a bone", ""),
    "sculk_leech": ("mob", 6, "45-55", "Otherside sculk", ""),
    "sculk_centipede": ("mob", 6, "45-55", "Otherside", ""),
    "shattered": ("mob", 6, "45-55", "Otherside; blind, hunts by sound", ""),
    "shriek_worm": ("mob", 6, "45-55", "Otherside floors", ""),
    "sludge": ("mob", 6, "45-55", "Otherside", "drops resonarium"),
    "angler_fish": ("mob", 6, "45-55", "Otherside water", ""),
    "anger_pot": ("mob", 6, "45-55", "ancient temples", "drops gloomsherds"),
    "fear_pot": ("mob", 6, "45-55", "ancient temples", "drops gloomsherds"),
    "sorrow_pot": ("mob", 6, "45-55", "ancient temples", "drops gloomsherds"),
    "stalker": ("miniboss", 6, "45-55", "ancient temples", "drops a soul crystal"),
}
DD_GLM_OFF = {g: "deeperdarker:resonarium_upgrade_smithing_template" for g in (
    "resonarium_upgrade_from_ancient_city", "resonarium_upgrade_from_common_trial_chambers", "resonarium_upgrade_from_stronghold_corridor")}
DD_GLM_OFF["warden_upgrade_from_ancient_city"] = "deeperdarker:warden_upgrade_smithing_template"

# ---------------------------------------------------------------- helpers
rows = []
def row(mod, item, name, kind, act, gate, change, station="", skill="", level="", mech="", repl="", notes=""):
    if change in ("cut",):
        act = "-"
    rows.append([mod, item, name, kind, act, gate, station, skill, level, change, mech, repl, notes])

def W(path, obj):
    full = os.path.join(DP, path); os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f: json.dump(obj, f, indent=2); f.write("\n")

def load(idx, prefix):
    for n in sorted(os.listdir(idx)):
        if n.startswith(prefix) and n.endswith(".json"): return json.load(open(os.path.join(idx, n)))
    sys.exit("no index for " + prefix)

def name_of(d, i):
    ns, p = i.split(":"); return d["lang"].get(f"item.{ns}.{p}") or d["lang"].get(f"block.{ns}.{p}") or ""

def rewrite(tid, tbl, act):
    ctx = gl.Ctx(act, tid); out = gl.rewrite_table(tbl, ctx)
    return out, sorted(set(ctx.changes))

# The bosses rules know vanilla gear; teach them these mods' gear (and the cut sculk transmitters) too.
_cut_ids = {"aquamirae:" + p for p in list(AQ_GEAR) + list(AQ_DIVING)}
_base_is_gear = gl.is_gear
def is_gear(i):
    if ":" not in i: return False
    if i in _cut_ids or "sculk_transmitter" in i: return True
    if i.startswith("deeperdarker:") and any(s in i for s in ("resonarium_", "warden_", "sonorous", "soul_elytra")) \
            and i.split(":")[1] not in DD_KEEP_AFTER_GEAR:
        return True
    return _base_is_gear(i)
gl.is_gear = is_gear

# ---------------------------------------------------------------- Aquamirae out
def aquamirae(d):
    for p, note in AQ_GEAR.items():
        row("aquamirae", "aquamirae:" + p, name_of(d, "aquamirae:" + p), "item", "-", "removed: all gear is Tinkers", "cut",
            mech="datapack", repl=GEAR, notes=(note + "; " if note else "") + "recipe off, out of every loot table")
    for p in sorted(AQ_DIVING):
        row("aquamirae", "aquamirae:" + p, name_of(d, "aquamirae:" + p), "item", "-", "removed: diving gear", "cut",
            mech="datapack", repl="create:copper_diving_helmet (Create's diving gear)", notes="recipe off, out of every loot table")
    for p, (act, gate, change, notes) in AQ_ACT.items():
        repl = "supplementaries:jar" if change == "merge" else ""
        row("aquamirae", "aquamirae:" + p, name_of(d, "aquamirae:" + p), "block" if "aquamirae:" + p in d["blocks"] else "item",
            act, gate, change, mech="datapack" if change != "keep" else "none", repl=repl, notes=notes)
    row("aquamirae", "aquamirae:oxygen_tank", "Oxygen Tank", "item", 0, "a name with no item: Aquamirae registers none", "hide",
        mech="none", notes="translation key only (lang); nothing to obtain")
    row("aquamirae", "aquamirae:*_spawn_egg", "Aquamirae spawn eggs", "item", 0, "creative only", "hide", mech="datapack")
    for e, (kind, act, band, hab, beh) in AQ_MOBS.items():
        row("aquamirae", "mob:aquamirae:" + e, d["lang"].get(f"entity.aquamirae.{e}", e), kind, act,
            f"{MAZE}: {hab}; level band {band}", "loot" if e != "shipbreaker" else "keep", mech="datapack",
            notes=(beh + "; " if beh else "") + "bestiary page in Exile Frontier")
    row("aquamirae", "mechanic:aquamirae:shipbreaker", "The Shipbreaker", "mechanic", 4,
        f"{MAZE}: a roaming leviathan encounter you survive, not a mob you kill", "keep", mech="none",
        notes="leaves the Ship Graveyard Echo; no bestiary page (it is not an entity)")
    for s, act in AQ_STRUCTS.items():
        row("aquamirae", "structure:aquamirae:" + s, s.replace("_", " ").replace("/", " ").title(), "structure", act, MAZE, "keep", mech="none")
    row("aquamirae", "mechanic:aquamirae:ice_maze", "The Ice Maze", "mechanic", 3,
        "deep frozen and deep cold oceans, which the biome modifier turns into the maze (aquamirae-common ice_maze_biomes, default kept)", "config", mech="config",
        notes="Acts 3-5 by depth: surface and ships (3), deep water, shelters and the Shipbreaker (4), Cornelia and the frozen chest (5)")
    row("aquamirae", "recipe:aquamirae:rune_smithing", "Rune smithing", "recipe", "-", "removed with the rune", "cut",
        mech="datapack", repl="Tinkers modifiers (gear family)")
    row("aquamirae", "loot:aquamirae:*", "Aquamirae chests, stashes and drops", "loot", 3, "per table: Acts 3 to 5", "loot",
        mech="datapack", notes="gear out (act materials in its place), emeralds to coins, enchantments stripped")
    # data pack
    for rid, r in d["recipes"].items():
        out = (r.get("result") or {}).get("id", "") if isinstance(r.get("result"), dict) else ""
        if is_gear(out) or rid in ("aquamirae:rune_smithing", "aquamirae:abyssal_upgrade_smithing_template", "aquamirae:terrible_upgrade_smithing_template") \
                or rid.startswith("aquamirae:bone_meal_from_remnant"):
            W(f"aquamirae/recipe/{rid.split(':')[1]}.json", OFF)
    report = {}
    for tid, tbl in sorted(d["loot_tables"].items()):
        path = tid.split(":")[1]
        if path.startswith("blocks/"): continue
        mob = path.split("/")[-1] if path.startswith("entities/") else None
        act = AQ_TABLE_ACT.get(path) or (AQ_MOBS[mob][1] if mob in AQ_MOBS else None)
        if path == "entities/captain_cornelia":
            out = gl.boss([gl.it("aquamirae:frozen_key"), gl.tg("c:ingots/cobalt", 2, 4), gl.it("aquamirae:treasure_pouch", 4, 6)], 5, 6, 10,
                          extra=[{"rolls": 1, "entries": [gl.it("aquamirae:music_disc_forsaken_drownage"), {"type": "minecraft:empty", "weight": 9}]}])
            changes = ["custom: key, cobalt, pouches, 6-10 sapphire beads (salvager helmet out)"]
        else:
            out, changes = rewrite(tid, tbl, act)
            if not changes: continue
        W(f"aquamirae/loot_table/{path}.json", out); report[tid] = (act, changes)
    return report

# ---------------------------------------------------------------- Deeper and Darker out
def deeperdarker(d):
    for glob_, name, a, gate, st, sk, lv, notes in DD_BLOCK_GLOBS:
        cut = a == -1
        row("deeperdarker", glob_, name, "block", a, gate, "cut" if cut else "keep", station=st, skill=sk, level=lv,
            mech="datapack" if cut else "none", repl="nothing: emerald trading is gone (exile_commons coins)" if cut else "", notes=notes)
    row("deeperdarker", "recipe:deeperdarker:compatibility/create/crushing/*", "Otherside ore crushing", "recipe", 6,
        "Create crushing of gloomslate and sculk stone ores", "recipe", station="create:crushing_wheel", mech="datapack",
        notes="experience nuggets out of every result (no vanilla XP, rule 8); the emerald ones are off")
    for glob_, name, repl in DD_GEAR_GLOBS:
        row("deeperdarker", glob_, name, "item", "-", "removed: all gear is Tinkers", "cut", mech="datapack",
            repl=repl or GEAR, notes="recipe off, out of every loot table and loot modifier")
    for p, (act, gate, notes) in DD_KEEP_AFTER_GEAR.items():
        row("deeperdarker", "deeperdarker:" + p, name_of(d, "deeperdarker:" + p), "item", act, gate, "keep", mech="none", notes=notes)
    for p, (act, gate, change, notes) in DD_ITEMS.items():
        cut = change == "cut"
        row("deeperdarker", "deeperdarker:" + p, name_of(d, "deeperdarker:" + p), "item", act, gate, change,
            mech="datapack" if change != "keep" else "none", repl=notes if cut else "", notes="" if cut else notes)
    for e in ("catalysis", "reverberation", "sculk_smite", "volume"):
        row("deeperdarker", f"enchantment:deeperdarker:{e}", e.replace("_", " ").title(), "enchantment", "-",
            "not in the enchanting tags (they are replace:true lists)", "cut", mech="datapack", repl="Tinkers modifier (gear family)")
    for e, (kind, act, band, hab, beh) in DD_MOBS.items():
        row("deeperdarker", "mob:deeperdarker:" + e, d["lang"].get(f"entity.deeperdarker.{e}", e), kind, act,
            f"{hab}; level band {band}", "keep", mech="none", notes=(beh + "; " if beh else "") + "bestiary page in Exile Frontier")
    row("deeperdarker", "dimension:deeperdarker:otherside", "The Otherside", "dimension", 6, OTHERSIDE, "keep", mech="none",
        notes="The Warden's realm (#328). Small, not a pillar: the Reaches stay the big dimensions")
    row("deeperdarker", "structure:deeperdarker:ancient_temple", "Ancient Temple", "structure", 6, "the Otherside", "loot", mech="datapack")
    row("deeperdarker", "loot:deeperdarker:*", "Deeper and Darker chests and drops", "loot", 6, "the Otherside", "loot", mech="datapack",
        notes="diamond gear and templates out (Act 6 materials in their place), enchantments stripped")
    row("deeperdarker", "mechanic:deeperdarker:template_loot_modifiers", "Gear templates added to vanilla chests", "mechanic", "-",
        "removed", "cut", mech="datapack", repl=GEAR, notes="four loot modifiers set to never fire; carapace and Heart of the Deep stay")
    row("deeperdarker", "config:deeperdarker:snapper_books", "Sculk Snapper enchanted books", "config", "-", "snapperDropLimit = 0",
        "cut", mech="config", repl="Tinkers modifiers (gear family)", notes="pack/config/deeperdarker-common.toml")
    for rid, r in d["recipes"].items():
        if not rid.startswith("deeperdarker:"): continue
        res = r.get("result"); out = res.get("id", "") if isinstance(res, dict) else ""
        if is_gear(out) or "sculk_transmitter" in rid or out.endswith("resonarium_plate") or "smithing_template" in out:
            W(f"deeperdarker/recipe/{rid.split(':')[1]}.json", OFF)
    for rid, r in d["recipes"].items():  # no XP nuggets, no emeralds (rules 8 and coins)
        p = rid.split(":")[1]
        if "emerald" in p:
            W(f"deeperdarker/recipe/{p}.json", OFF); continue
        if p.startswith("compatibility/create/crushing/") and any(x.get("id") == "create:experience_nugget" for x in r.get("results", [])):
            r2 = json.loads(json.dumps(r)); r2["results"] = [x for x in r2["results"] if x.get("id") != "create:experience_nugget"]
            W(f"deeperdarker/recipe/{p}.json", r2)
    for cf in ("ore_gloomslate_emerald", "ore_sculk_emerald"):  # emerald ore is not placed anywhere in the pack
        assert f"worldgen/deeperdarker:configured_feature/{cf}" in d["worldgen"], cf
        W(f"deeperdarker/worldgen/configured_feature/{cf}.json", {"type": "minecraft:no_op", "config": {}})
    for g, item in DD_GLM_OFF.items():  # same modifier, a condition that never passes (the entry list cannot shrink)
        W(f"deeperdarker/loot_modifiers/{g}.json", {"type": "deeperdarker:add", "conditions": [
            {"condition": "minecraft:random_chance", "chance": 0.0}], "item": item, "min": 1, "max": 1})
    report = {}
    for tid, tbl in sorted(d["loot_tables"].items()):
        path = tid.split(":")[1]
        if not tid.startswith("deeperdarker:") or path.startswith("blocks/"): continue
        out, changes = rewrite(tid, tbl, 6)
        if changes:
            W(f"deeperdarker/loot_table/{path}.json", out); report[tid] = (6, changes)
    return report

def bestiary(ns, mobs, d):
    for e, (weak, res) in BESTIARY[ns].items():
        kind, act, band, _, _ = mobs[e]
        lo, hi = (int(x) for x in band.split("-"))
        page = {"entity": f"{ns}:{e}", "kind": {"mob": "monster", "miniboss": "boss", "boss": "boss"}[kind], "act": act,
                "level": (lo + hi) // 2, "habitat": STRUCT_HABITAT.get(e, AQ_HABITAT if ns == "aquamirae" else DD_HABITAT)}
        if e == "golden_moth": page["kind"] = "creature"
        if f"{ns}:entities/{e}" in d["loot_tables"]: page["drops"] = f"{ns}:entities/{e}"
        if weak: page["weaknesses"] = weak
        if res: page["resistances"] = res
        page["lore"] = f"exile_frontier.bestiary.{ns}.{e}.lore"
        page["behaviour"] = f"exile_frontier.bestiary.{ns}.{e}.behaviour"
        full = os.path.join(FRONTIER, ns, "exile/bestiary", e + ".json"); os.makedirs(os.path.dirname(full), exist_ok=True)
        with open(full, "w") as f: json.dump(page, f, indent=2); f.write("\n")

def main(argv):
    idx = argv[argv.index("--index") + 1] if "--index" in argv else _IDX
    aq, dd, ac = load(idx, "aquamirae"), load(idx, "deeperdarker"), load(idx, "alexscaves")
    ac_gear = gen_alexscaves.gear_ids(ac)
    _prev = gl.is_gear
    gl.is_gear = lambda i: i in ac_gear or _prev(i)
    gl.MOD_ACT.update(gen_alexscaves.item_acts(ac))
    report = {**aquamirae(aq), **deeperdarker(dd), **gen_alexscaves.run(ac, row, W, gl)}
    bestiary("aquamirae", AQ_MOBS, aq); bestiary("deeperdarker", DD_MOBS, dd)
    # Frontier's CutDrops strips these from any mob's drops, for bosses that drop held gear in code
    cut = sorted(i for d in (aq, dd, ac) for i in d["items"] if gl.is_gear(i) and i.split(":")[0] in ("aquamirae", "deeperdarker", "alexscaves"))
    # other families add theirs as sub-tags (data/exile_frontier/tags/item/cut_from_drops/<family>.json); include each
    subs = sorted("#exile_frontier:cut_from_drops/" + n[:-5] for n in os.listdir(os.path.join(DP, "exile_frontier/tags/item/cut_from_drops"))
                  if n.endswith(".json")) if os.path.isdir(os.path.join(DP, "exile_frontier/tags/item/cut_from_drops")) else []
    W("exile_frontier/tags/item/cut_from_drops.json", {"_comment": "Generated by tools/progression/generators/depths: cut gear no mob may drop (CutDrops)",
                                                       "replace": False, "values": [{"id": i, "required": False} for i in cut + subs]})
    header = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
    with open(LEDGER, "w", newline="") as f:
        w = csv.writer(f, lineterminator="\n"); w.writerow(header); w.writerows(rows)
    for tid, (act, ch) in sorted(report.items()):
        print(f"{tid} (Act {act}): {', '.join(ch)}")
    print(len(rows), "ledger rows;", len(report), "loot overrides")

if __name__ == "__main__":
    main(sys.argv[1:])
