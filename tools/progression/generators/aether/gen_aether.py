#!/usr/bin/env python3
"""The aether family: The Aether 1.5.10, Integrated Aether 1.0.2 and Enhanced Extinguishing, fitted to Acts 5-7.

    python3 tools/progression/generators/aether/gen_aether.py INDEX_DIR

INDEX_DIR holds index_jars.py output for the three jars (aether*.json, integrated-aether*.json,
aether-enhanced-extinguishing*.json). Writes docs/progression/ledger/aether.csv and, under
datapacks/exile-progression/data/{aether,integrated_aether}/, the recipe removals, the Botania mana-infusion
replacements for the Altar, the loot rewrites and the tags. The design and Ian's verdicts (2026-11-29) are in
docs/inspiration/2026-11-29-the-aether.md and docs/progression/families/aether.md. Rerunning is safe: it rewrites the
same files.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/aether.csv is kept by hand now. A run on 30 Nov changed aether.csv (5+/7- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/aether.csv"), "generators/aether/gen_aether.py")
import copy, glob, json, os, re, sys
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
from structure_tables import report, skip  # noqa: E402  (structure chests are structure_loot.py's, #726)
from ledger_rows import upsert  # noqa: E402  (other tools' rows in aether.csv survive a rerun, #1021)

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/aether.csv")
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
LEVEL = {5: 30, 6: 38, 7: 46}
PORTAL = "The Aether: the glowstone portal carries only players who have killed the Gale Orrery (Exile Core dimension lock)"
GOLD = "exile_commons:sapphire_bead"
TINKERS = "Tinkers + Apotheosis (gear family)"
ACCESSORY = "Curios accessories (Artifacts and Exile Core's pool, docs/accessories.md)"

# --- what goes ---------------------------------------------------------------------------------------------
GEAR = re.compile(r"^aether:(\w+_(sword|pickaxe|axe|shovel|hoe|lance)|\w+_(helmet|chestplate|leggings|boots|gloves)(_\w+_trim)?"
                  r"|hammer_of_\w+|vampire_blade|pig_slayer|lightning_knife|phoenix_bow(_pulling_\d)?|\w*dart_shooter|\w+_dart"
                  r"|cloud_staff|nature_staff)$")
ACCESSORIES = re.compile(r"^aether:(\w+_cape|invisibility_cloak|\w+_pendant|\w+_ring|shield_of_repulsion|regeneration_stone"
                         r"|iron_bubble|golden_feather)$")
OTHER_CUTS = {
    "aether:golden_parachute": ("Aerclouds (a cold aercloud breaks any fall) and Exile Tinkers' wings from the Orrery Gimbal", "Parachutes"),
    "aether:cold_parachute": ("Aerclouds (a cold aercloud breaks any fall) and Exile Tinkers' wings from the Orrery Gimbal", "Parachutes"),
    "aether:life_shard": ("Exile Core's food-variety hearts (#21)", "Max health is Core's (Ian, 2026-11-29)"),
    "aether:altar": ("Tinkers repair; Botania's mana pool for its conversions", "Second repair route; conversions moved to mana infusion"),
    "aether:freezer": ("vanilla ice, packed ice, blue ice and obsidian", "Every output is made the vanilla way (the Dreams & Desires freezing cut's reasoning)"),
}
LOOT_DROP = {"minecraft:experience_bottle", "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion",
             "aether:golden_parachute", "aether:cold_parachute", "aether:life_shard", "aether:skyroot_poison_bucket",
             "aether:skyroot_remedy_bucket", "aether:skyroot_bucket",
             "minecraft:arrow"}  # vanilla arrows are hidden: Tinkers arrows replace them (vanilla ledger)
VANILLA_GEAR = re.compile(r"^minecraft:(\w+_(sword|pickaxe|axe|shovel|hoe|helmet|chestplate|leggings|boots)|bow|crossbow|shield|trident|mace|fishing_rod)$")

# The Altar's conversions, now in Botania's mana pool (mana per item).
INFUSION_MANA = {"enchanted_gravitite": 5000, "quicksoil_glass": 1000, "golden_aercloud": 2000, "healing_stone": 1500,
                 "enchanted_berry": 500}

# Dungeon reward pools added on top of what survives (act, coins min-max, extra item, its min-max).
REWARD = {"chests/dungeon/bronze/bronze_dungeon_reward": (5, (3, 5), "aether:zanite_gemstone", (4, 8)),
          "chests/dungeon/silver/silver_dungeon_reward": (6, (4, 7), "aether:enchanted_gravitite", (2, 4)),
          "chests/dungeon/gold/gold_dungeon_reward": (7, (6, 10), "aether:ambrosium_block", (2, 4))}

# One Apotheosis gem per player from each of the seven fights (#739, docs/bosses/aether-side-bosses.md "Drops"):
# epic below level 55, mythic from 55. Apotheosis 8 names gem grades by purity: epic is "normal", mythic "flawless".
GEM_TABLE = "exile_core:boss_shares/aether_gem_{}"
# The three dungeon bosses roll the gem per player through Exile Core's boss shares (#889).
GEM_SHARES = {"slider": "normal", "valkyrie_queen": "normal", "sun_spirit": "flawless"}
# The four Keepers' trial-spawner ejects are already one per player present (vanilla's trial rule): the gem and
# 3-5 sapphire beads' worth go into the eject table. Winds, Tides and Suns share one table, so it pays the Act 6 grade; the
# Hand of Suns' mythic gem waits on its own table (#734).
EJECT = {"spawners/meridian/keeper": "normal", "spawners/meridian/meridian_keeper": "flawless"}


def gem_pool(purity):
    return {"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "apotheosis:random_gem", "purities": [purity]}]}


def load(index_dir):
    jars = {}
    for p in glob.glob(os.path.join(index_dir, "*.json")):
        d = json.load(open(p, encoding="utf-8"))
        for m in d.get("mods", []):
            if m["id"] in ("aether", "integrated_aether", "aether_enhanced_extinguishing"):
                jars[m["id"]] = d
                break
    return jars


def ids_of(d, ns):
    return sorted(i for i in set(d.get("items", [])) | set(d.get("blocks", [])) if i.startswith(ns + ":"))


def name_of(d, i):
    ns, p = i.split(":")
    return d["lang"].get(f"item.{ns}.{p}") or d["lang"].get(f"block.{ns}.{p}") or ""


def act_of(i):
    p = i.split(":")[1]
    if "gravitite" in p or p.startswith(("aerogel", "angelic", "light_angelic", "silver_dungeon")) or p == "victory_medal":
        return 6
    if p.startswith(("hellfire", "light_hellfire", "gold_dungeon", "sun_altar")) or i.startswith("integrated_aether:"):
        return 7
    return 5


def row(mod, item, name="", kind="", act="5", gate="", station="", skill="", level="", change="keep", mech="none", rep="", notes=""):
    return dict(zip(COLS, [mod, item, name, kind, str(act), gate or PORTAL, station, skill, str(level) if level else "",
                           change, mech, rep, notes]))


def ledger_rows(jars):
    a = jars["aether"]
    R = []
    # catch-alls first; specific rows after (later rows win)
    R.append(row("aether", "aether:*", "The Aether blocks and items (anything not listed)", "block", 5, notes="catch-all"))
    R.append(row("aether", "aether:*_spawn_egg", "Spawn eggs", "item", 5, gate="Creative only", change="hide"))
    R.append(row("aether", "aether:skyroot_*", "Skyroot wood set", "block", 5, gate=PORTAL + "; pieces at the carpentry bench",
                 station="exile:carpentry_bench", skill="construction", level=30,
                 notes="Wood rule: skyroot handles are the lightest; Every Compat completes the set"))
    R.append(row("aether", "aether:*holystone*", "Holystone palette", "block", 5, gate=PORTAL + "; pieces at the masonry table",
                 station="exile:masonry_table", skill="construction", level=30, notes="Building stone only (material-roles)"))
    for pat, nm in (("aether:icestone*", "Icestone set"), ("aether:aerogel*", "Aerogel set"), ("aether:quicksoil*", "Quicksoil and its glass")):
        R.append(row("aether", pat, nm, "block", act_of(pat), station="exile:masonry_table", skill="construction",
                     level=LEVEL[act_of(pat)], notes="Blocks, not materials"))
    for pat, nm, a_ in (("aether:carved_*", "Bronze dungeon stone", 5), ("aether:sentry_stone", "Sentry stone", 5),
                        ("aether:*angelic_*", "Silver dungeon stone", 6), ("aether:angelic_stone", "Angelic stone", 6),
                        ("aether:*hellfire_*", "Gold dungeon stone", 7), ("aether:hellfire_stone", "Hellfire stone", 7),
                        ("aether:pillar*", "Pillars", 6)):
        R.append(row("aether", pat, nm, "block", a_, gate="Aether dungeons only (decor from the walls)", notes="loot-only decor"))
    for pat in ("aether:locked_*", "aether:trapped_*", "aether:boss_doorway_*", "aether:treasure_doorway_*"):
        R.append(row("aether", pat, "Dungeon mechanism stone", "block", act_of(pat), gate="Dungeon structure only", change="hide",
                     notes="Locks, traps and doors of the dungeons"))
    for i, nm in (("aether:aether_portal", "Aether Portal"), ("aether:aether_portal_frame", "Aether Portal Frame"),
                  ("aether:book_of_lore", "Book of Lore"), ("aether:chest_mimic", "Chest Mimic"), ("aether:frosted_ice", "Frosted Ice"),
                  ("aether:unstable_obsidian", "Unstable Obsidian")):
        R.append(row("aether", i, nm, "block" if i != "aether:book_of_lore" else "item", 5, change="hide",
                     notes={"aether:aether_portal_frame": "Free portal item; start_with_portal off",
                            "aether:book_of_lore": "Guide books are hidden (the Ledger replaces them)"}.get(i, "Placed by the world, not offered")))
    R.append(row("aether", "aether:skyroot_*bucket", "Skyroot buckets", "item", 5, change="hide",
                 notes="The iron bucket carries every fluid; their recipes are removed"))
    # gear and accessories
    for i in ids_of(a, "aether"):
        if GEAR.match(i):
            R.append(row("aether", i, name_of(a, i), "item", "-", gate="removed: all gear is Tinkers", change="cut", mech="datapack",
                         rep=TINKERS, notes="recipe off, out of every loot table"))
        elif ACCESSORIES.match(i):
            R.append(row("aether", i, name_of(a, i), "item", "-", gate="removed: accessories are ours", change="cut", mech="datapack",
                         rep=ACCESSORY, notes="recipe off, out of every loot table; Accessories' screen hidden by config"))
    for i, (rep, why) in OTHER_CUTS.items():
        R.append(row("aether", i, name_of(a, i), "block" if i in ("aether:altar", "aether:freezer") else "item", "-",
                     gate="removed", change="cut", mech="datapack", rep=rep, notes=why))
    # materials (one role each; the hooks are issues)
    R += [
        row("aether", "aether:ambrosium_ore", "Ambrosium Ore", "block", 5, skill="mining", level=30),
        row("aether", "aether:ambrosium_shard", "Ambrosium Shard", "item", 5, mech="none",
            notes="Verb: the light that burns in the Aether. Ambrosium torches stay lit where every other flame is snuffed "
                  "(Enhanced Extinguishing, Exile Compat #639), and it fuels the Incubator. Not edible (config). Was 'Alchemy's "
                  "healing salt': salts turn the map by an angle, so healing would be a number (#634, DESIGN-CALLS)"),
        row("aether", "aether:zanite_ore", "Zanite Ore", "block", 5, skill="mining", level=30),
        row("aether", "aether:zanite_gemstone", "Zanite Gemstone", "item", 5, station="tconstruct:part_builder", mech="core-hook",
            notes="Verb: Cling. Exile Tinkers material exile_tinkers:zanite (diamond-tier head): use the tool on a block while "
                  "falling and it bites in, stopping the fall. Was Plunge, which is the warhammer's Smash (#633, DESIGN-CALLS)"),
        row("aether", "aether:zanite_block", "Block of Zanite", "block", 5),
        row("aether", "aether:gravitite_ore", "Gravitite Ore", "block", 6, gate=PORTAL + "; an Act 6 (diamond-tier) pick",
            skill="mining", level=38, change="retag", mech="datapack", notes="needs_diamond_tool added (the Aether gave it iron)"),
        row("aether", "aether:enchanted_gravitite", "Enchanted Gravitite", "block", 6, gate="Gravitite ore infused in a Botania mana pool",
            station="botania:mana_pool", mech="core-hook",
            notes="Verb: Uplift. Exile Tinkers material exile_tinkers:gravitite (netherite-tier head): a full hit throws the "
                  "target about three blocks up, less by knockback resistance; Galebrass's Ballast inverted (#633)"),
        row("aether", "aether:golden_amber", "Golden Amber", "item", 5, gate=PORTAL + "; stripped from golden oak logs",
            mech="datapack", notes="Verb: seals. The sealed finish at the Alchemy bench (alchemy_finishes/aether.json), "
                                   "beside beeswax: a shared role, Ian's call in DESIGN-CALLS (keep as the Aether's wax, or cut) (#634)"),
        row("aether", "aether:icestone", "Icestone", "block", 5, station="exile:masonry_table", skill="mining", level=30,
            mech="datapack", notes="Verb: freezes the fluids beside it, water to ice and lava to obsidian (the Aether's own, "
                                   "kept), which no ice does. Also a room_cold source for room climate (#436, #634)"),
        row("aether", "aether:swet_ball", "Swet Ball", "item", 5, change="retag", mech="none",
            notes="Already #c:slime_balls (the Aether tags it); its grass-spreading conversions stay"),
        row("aether", "aether:healing_stone", "Healing Stone", "item", 5, gate="Holystone infused in a Botania mana pool",
            station="botania:mana_pool", change="recipe", mech="datapack", notes="Altar recipe moved to mana infusion"),
        row("aether", "aether:enchanted_berry", "Enchanted Berry", "item", 5, gate="Blue berry infused in a Botania mana pool",
            station="botania:mana_pool", change="recipe", mech="datapack", notes="Altar recipe moved to mana infusion"),
        row("aether", "aether:quicksoil_glass", "Quicksoil Glass", "block", 5, gate="Quicksoil infused in a Botania mana pool",
            station="botania:mana_pool", change="recipe", mech="datapack", notes="Altar recipe moved to mana infusion"),
        row("aether", "aether:golden_aercloud", "Golden Aercloud", "block", 5, gate=PORTAL + "; found, or a cold aercloud in a mana pool",
            station="botania:mana_pool", change="recipe", mech="datapack", notes="Altar recipe moved to mana infusion"),
        row("aether", "aether:blue_aercloud", "Blue Aercloud", "block", 5, gate=PORTAL + "; found only", change="recipe",
            mech="datapack", notes="Freezer recipe removed with the Freezer"),
        row("aether", "aether:incubator", "Incubator", "block", 5, station="exile:workbench", skill="construction", level=30,
            notes="The one way to hatch moas (husbandry)"),
        row("aether", "aether:*_moa_egg", "Moa eggs", "item", 5, gate="Found in the Aether and dungeon chests; hatched in the Incubator",
            notes="Moas: the Act 5-6 mount that glides and jumps in the air"),
        row("aether", "aether:sun_altar", "Sun Altar", "block", 7, gate="Works once the Sun Spirit is slain (the Aether's own rule)",
            notes="Sets the Aether's time; furniture"),
        row("aether", "aether:*_dungeon_key", "Dungeon keys", "item", 5, gate="The dungeon's boss", notes="Open each dungeon's treasure chest"),
        row("aether", "aether:silver_dungeon_key", "Silver Dungeon Key", "item", 6, gate="The Valkyrie Queen"),
        row("aether", "aether:gold_dungeon_key", "Gold Dungeon Key", "item", 7, gate="The Sun Spirit"),
        row("aether", "aether:victory_medal", "Victory Medal", "item", 6, gate="Valkyries in the silver dungeon",
            notes="Ten summon the Valkyrie Queen (the Aether's own rule)"),
        row("aether", "aether:music_disc_*", "Aether music discs", "item", 5, gate="Dungeon loot only", change="recipe", mech="datapack",
            notes="The Altar's disc conversions are gone with it"),
        row("aether", "aether:present", "Present", "block", 5, gate="Holiday trees in season", notes="Seasonal (generate_holiday_tree_seasonally)"),
    ]
    for i, nm in (("aether:blue_berry", "Blue Berry"), ("aether:white_apple", "White Apple"), ("aether:blue_gummy_swet", "Blue Gummy Swet"),
                  ("aether:golden_gummy_swet", "Golden Gummy Swet"), ("aether:candy_cane", "Candy Cane"),
                  ("aether:gingerbread_man", "Gingerbread Man")):
        R.append(row("aether", i, nm, "item", 5, change="config" if "gummy" in i else "keep", mech="config" if "gummy" in i else "none",
                     notes="Core food table" + ("; healing_gummy_swets off, so they feed" if "gummy" in i else "")))
    # mobs, bosses, structures, the dimension, mechanics
    mobs = {"aerbunny": 5, "aerwhale": 5, "flying_cow": 5, "phyg": 5, "sheepuff": 5, "moa": 5, "aechor_plant": 5, "blue_swet": 5,
            "golden_swet": 5, "cockatrice": 5, "whirlwind": 5, "evil_whirlwind": 5, "zephyr": 5, "sentry": 5, "mimic": 5,
            "valkyrie": 6, "fire_minion": 7}
    bands = {5: "360-450", 6: "450-550", 7: "550-650"}
    for m, a_ in mobs.items():
        R.append(row("aether", f"mob:aether:{m}", m.replace("_", " ").title(), "mob", a_, gate=f"The Aether; level band {bands[a_]}",
                     change="loot", mech="datapack", notes="drops: no gear"))
    for m, a_, lv, where in (("slider", 5, 40, "bronze dungeon"), ("valkyrie_queen", 6, 50, "silver dungeon; ten Victory Medals"),
                             ("sun_spirit", 7, 60, "gold dungeon")):
        R.append(row("aether", f"mob:aether:{m}", m.replace("_", " ").title(), "boss", a_,
                     gate=f"{where}; side boss beside rung {a_}, level {lv} (band {bands[a_]})", change="loot", mech="datapack",
                     notes="Side boss, its own fight scaled for four; a plan to the boss BRIEF is #635"))
    for s, a_ in (("bronze_dungeon", 5), ("silver_dungeon", 6), ("gold_dungeon", 7)):
        R.append(row("aether", f"structure:aether:{s}", s.replace("_", " ").title(), "structure", a_,
                     gate=f"The Aether; reshaped by Integrated Aether", change="loot", mech="datapack", notes="gear out of every chest"))
    R.append(row("aether", "structure:aether:ruined_portal", "Aether ruined portals", "structure", "-", gate="off",
                 change="cut", mech="config", rep="the Gale Orrery's dimension lock (no free frames)",
                 notes="add_ruined_portal_automatically=false"))
    R.append(row("aether", "dimension:aether:the_aether", "The Aether", "dimension", 5, gate=PORTAL, change="gate", mech="core-hook",
                 notes="exile_core/exile/dimension_locks/aether.json; advancement aether:exile/orrery_slain"))
    for mech, nm, ch, rep, notes in (
            ("mechanic:aether:altar_repair", "Altar repairing", "cut", "Tinkers repair", "97 repairing recipes removed"),
            ("mechanic:aether:freezing", "Freezer recipes", "cut", "vanilla ice and obsidian", "9 freezing recipes removed"),
            ("mechanic:aether:accessories", "Aether accessory slots and tab", "config", "", "disable_accessory_button; accessories are Curios"),
            ("mechanic:aether:tools_debuff", "Non-Aether tools mine slowly", "config", "", "off, or every Tinkers tool would be slow there"),
            ("mechanic:aether:startup_loot", "Book of Lore and parachutes on entry", "config", "", "enable_startup_loot off"),
            ("mechanic:aether:placement_bans", "No torches, fire or lanterns in the Aether", "keep", "",
             "Enhanced Extinguishing turns placed torches and lanterns out instead; Exile Compat snuffs every mod's burning "
             "blocks and bans #exile_compat:igniters there (#639)")):
        R.append(row("aether", mech, nm, "mechanic", "-" if ch == "cut" else 5, gate="removed" if ch == "cut" else PORTAL, change=ch,
                     mech="config" if ch == "config" else "datapack" if ch == "cut" else "none", rep=rep, notes=notes))
    # Integrated Aether
    R.append(row("integrated_aether", "integrated_aether:*", "Integrated Aether items", "item", 7,
                 gate="The Meridian Observatory (maps in the silver and gold dungeons)", notes="Keys and seals of the observatory"))
    for i, a_ in (("hour_of_winds", 6), ("hour_of_tides", 6), ("hour_of_suns", 7)):
        R.append(row("integrated_aether", f"integrated_aether:{i}", i.replace("_", " ").title(), "item", a_,
                     gate="A Keeper's wing of the Meridian Observatory", notes="Opens its wing's vault"))
    for m, a_ in (("keeper_of_winds", 6), ("keeper_of_tides", 6), ("keeper_of_suns", 7), ("keeper_of_meridian", 7)):
        R.append(row("integrated_aether", f"mob:integrated_aether:{m}", m.replace("_", " ").title(), "miniboss", a_,
                     gate=f"Meridian Observatory trial spawners; level band {bands[a_]}", change="loot", mech="datapack",
                     notes="Vault keepers (the Meridian's drops the Meridian Key); plans #635"))
    R.append(row("integrated_aether", "structure:integrated_aether:meridian_observatory", "Meridian Observatory", "structure", 7,
                 gate="The Aether; found by the maps in silver and gold dungeon chests", change="loot", mech="datapack"))
    for s in ("moa_roost", "skyroot_waystation", "surveyors_post", "wrecked_skiff", "zanite_prospect"):
        R.append(row("integrated_aether", f"structure:integrated_aether:{s}", s.replace("_", " ").title(), "structure", 5,
                     gate="The Aether surface", change="loot", mech="datapack", notes="Outposts"))
    R.append(row("aether_enhanced_extinguishing", "aether_enhanced_extinguishing:*", "Extinguished torch, wall torch and lantern",
                 "block", 5, gate="A torch or lantern placed in the Aether goes out",
                 notes="Kept; Exile Compat extends it pack-wide (#639)"))
    # Exile Compat's pack-wide extension of Enhanced Extinguishing (the Module extension session's row, #639)
    R.append(row("exile_compat", "exile_compat:snuffed/*", "Snuffed twins of every mod's burning blocks", "block", 5,
                 gate="Not offered: a burning block placed in #aether:ultracold becomes its twin", mech="datapack",
                 notes="Verb: snuff. Enhanced Extinguishing extended pack-wide (Ian 2026-11-29): 185 twins, 75 lit-state "
                       "blocks turned off, 23 jack o'lanterns swapped to carved pumpkins, igniters banned in the Aether. "
                       "No items; drops the source. mods/exile-compat README, Extinguishing; #639"))
    return R


# --- data pack ---------------------------------------------------------------------------------------------
def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")




def result_id(r):
    res = r.get("result")
    if isinstance(res, dict):
        return res.get("id") or res.get("item")
    return res if isinstance(res, str) else None


def recipes(a):
    removed, infused = [], []
    for rid, r in sorted(a["recipes"].items()):
        if not isinstance(r, dict):
            continue
        t, out, path = r.get("type", ""), result_id(r) or "", rid.split(":", 1)[1]
        gone = (t in ("aether:repairing", "aether:freezing", "aether:enchanting", "aether:accessory_freezable")
                or GEAR.match(out) or ACCESSORIES.match(out) or out in OTHER_CUTS or out in LOOT_DROP or out == "aether:book_of_lore"
                or VANILLA_GEAR.match(out)  # vanilla shields etc. (no vanilla gear, README rule)
                or (t == "minecraft:smithing_transform" and GEAR.match(out or "")))
        if not gone:
            continue
        removed.append(rid)
        short = out.split(":")[-1]
        if t == "aether:enchanting" and short in INFUSION_MANA:
            ing = r.get("ingredient") or r.get("ingredients")
            ing = ing[0] if isinstance(ing, list) else ing
            infused.append(short)
            write(os.path.join(DP, "aether/recipe/exile/infusion", short + ".json"), {
                "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "botania"}],
                "type": "botania:mana_infusion", "input": ing, "mana": INFUSION_MANA[short],
                "output": {"count": (r.get("result") or {}).get("count", 1), "id": out}})
    # Removals go to Exile Core's recipe rules (docs/recipe-rules.md, #606), not one neoforge:false file each.
    write(os.path.join(DP, "exile_core/exile/recipe_rules/progression/aether.json"), {
        "_comment": "Generated by tools/progression/generators/aether/gen_aether.py (the Aether's gear, accessories, Altar and "
                    "Freezer recipes). Edit the generator, not this file.",
        "remove": sorted(removed)})
    return removed, infused


def fix_entries(entries, log):
    out = []
    for e in entries:
        if not isinstance(e, dict):
            out.append(e)
            continue
        e = dict(e)
        if "children" in e:
            e["children"] = fix_entries(e["children"], log)
            if not e["children"]:
                continue
        n = e.get("name")
        if e.get("type") == "minecraft:item" and isinstance(n, str):
            if GEAR.match(n) or ACCESSORIES.match(n) or VANILLA_GEAR.match(n) or n in LOOT_DROP:
                log.append("-" + n)
                continue
            if n in ("minecraft:emerald", "minecraft:diamond"):
                log.append(f"{n}>{GOLD}")
                e["name"] = GOLD
        out.append(e)
    return out


def loot(jar, ns):
    """Rewrites the mod's mob and gameplay tables; its chests are structure_loot.py's (#726)."""
    changed = {}
    for rid, t in sorted(jar["loot_tables"].items()):
        if not rid.startswith(ns + ":") or t is None:
            continue
        path = rid.split(":", 1)[1]
        if path.startswith("blocks/") or skip(rid, t):
            continue
        log, new = [], copy.deepcopy(t)
        pools = []
        for p in new.get("pools", []):
            p = dict(p)
            p["entries"] = fix_entries(p.get("entries", []), log)
            if p["entries"]:
                pools.append(p)
            else:
                log.append("pool removed")
        new["pools"] = pools
        if path in REWARD:
            act, (cmin, cmax), extra, (emin, emax) = REWARD[path]
            new["pools"].append({"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": GOLD, "functions": [
                {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": cmin, "max": cmax}}]}]})
            new["pools"].append({"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": extra, "functions": [
                {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": emin, "max": emax}}]}]})
            log.append(f"+coins +{extra}")
        if path in EJECT:
            new["pools"].append(gem_pool(EJECT[path]))
            new["pools"].append({"rolls": 1, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": GOLD, "functions": [
                {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 3, "max": 5}}]}]})
            log.append(f"+{EJECT[path]} gem +coins")
        if log:
            write(os.path.join(DP, ns, "loot_table", path + ".json"), new)
            changed[path] = sorted(set(log))
    return changed


def gem_shares():
    """Per-player gem tables in Exile Core's namespace and the boss share files that roll them."""
    for purity in sorted(set(GEM_SHARES.values()) | set(EJECT.values())):
        ns, path = GEM_TABLE.format(purity).split(":")
        write(os.path.join(DP, ns, "loot_table", path + ".json"), {"type": "minecraft:entity", "pools": [gem_pool(purity)]})
    for boss, purity in sorted(GEM_SHARES.items()):
        write(os.path.join(DP, "aether/exile/boss_shares", boss + ".json"),
              {"boss": "aether:" + boss, "per_player": GEM_TABLE.format(purity)})


def tags():
    # Tinkers' picks hit the Slider (it takes damage only from #minecraft:pickaxes); required:false keeps it safe
    write(os.path.join(DP, "aether/tags/item/slider_damaging_items.json"), {"replace": False, "values": [
        {"id": f"tconstruct:{t}", "required": False} for t in ("pickaxe", "sledge_hammer", "vein_hammer", "pickadze")]})
    write(os.path.join(DP, "minecraft/tags/block/needs_diamond_tool.json"), {"replace": False, "values": [
        {"id": "aether:gravitite_ore", "required": False}]})


def main(argv):
    jars = load(argv[0])
    missing = {"aether", "integrated_aether", "aether_enhanced_extinguishing"} - set(jars)
    if missing:
        sys.exit(f"index lacks {sorted(missing)}")
    rows = ledger_rows(jars)
    mods = {r["mod"] for r in rows}
    upsert(LEDGER, rows, owned=lambda r: r["mod"] in mods)
    removed, infused = recipes(jars["aether"])
    la = loot(jars["aether"], "aether")
    li = loot(jars["integrated_aether"], "integrated_aether")
    report("gen_aether")
    tags()
    gem_shares()
    print(f"{len(rows)} ledger rows; {len(removed)} recipes removed; mana infusion: {', '.join(infused)}; "
          f"loot rewritten: aether {len(la)}, integrated_aether {len(li)}")
    for p, log in {**la, **{"integrated_aether:" + k: v for k, v in li.items()}}.items():
        print(" ", p, ", ".join(log)[:200])


if __name__ == "__main__":
    main(sys.argv[1:])
