#!/usr/bin/env python3
"""The factory-sim family's MineTorio rows (#1146, #1148): every id of MineTorio 1.21.1-0.1.0-beta.112, taken, cut or merged.

    python3 tools/progression/generators/minetorio/gen_minetorio.py INDEX_DIR

INDEX_DIR holds index_jars.py output for the MineTorio jar (minetorio*.json; the pack index has it once the jar is
installed). Writes:
  - docs/progression/ledger/factory-sim.csv: one row per MineTorio id (its en_us lang file: items, blocks and
    entities), a few mechanic rows for its systems and config, and one placeholder row each for Manifold,
    Satiscraftory and Resource Nodes (#1140, #1141, #1142);
  - datapacks/exile-progression/data/minetorio/neoforge/biome_modifier/deposits.json: its ore patches off;
  - datapacks/exile-progression/data/minetorio/recipe/<id>.json: the kept small pieces' recipes in pack materials
    (the key tech items are big-grid specs in tools/progression/big_recipes/minetorio.json, #700);
  - datapacks/exile-progression/data/exile_core/exile/recipe_rules/progression/minetorio.json: every other recipe of
    the jar removed by id.
The audit is docs/progression/families/factory-sim.md; this applies it. Rerunning is safe: it rewrites the same files.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/factory-sim.csv is kept by hand now. The MineTorio jar is not in the installed pack, so it could not be checked on 30 Nov.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/factory-sim.csv"), "generators/minetorio/gen_minetorio.py")
import csv, glob, json, os, re, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/factory-sim.csv")
RULES = os.path.join(DP, "exile_core/exile/recipe_rules/progression/minetorio.json")
BIGS = [os.path.join(ROOT, "tools/progression/big_recipes", f) for f in ("minetorio.json", "manifold.json", "satiscraftory.json")]
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
NS = "minetorio"
LEVEL = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75}
BAND = {3: "200-280", 4: "280-360", 5: "360-450", 6: "450-550", 7: "550-650", 8: "650-750"}
PRINCIPLE = "README § Principles (many roads, each distinct)"

# --- cut: the pack already has a road from the same lens with the same verb (families/factory-sim.md, "Cut") -------
CUTS = {
    "Create belts and arms (Acts 0-6); Satiscraftory lane belts (Act 7, #1141)": r"(\w+_)?(transport_belt|underground_belt|splitter)$|(\w+_)?inserter$",
    "Create trains and Steam 'n' Rails (vehicles family)": r"rail(_bed|_signal|_chain_signal)?$|train_stop$|locomotive$|(cargo|fluid|artillery)_wagon$",
    "AE2, Create packages and frogports, Create schematics, Schematic Energistics (storage, create-core)":
        r"(construction|logistic)_robot$|flying_robot_frame$|roboport$|logistic_chest_\w+$|blueprint(_book)?$"
        r"|(deconstruction|upgrade)_planner$|(copy|cut)_paste_tool$|ghost$",
    "Crafts & Additions, Oritech, Ender IO wires, Create: New Age (create-power, late-tech); FE breakers #1117":
        r"(small|medium|big)_electric_pole$|substation$|boiler$|steam_(engine|turbine)$|solar_panel$|accumulator$"
        r"|heat_(pipe|exchanger)$|nuclear_(reactor|fuel)$|power_switch$|(used_up_)?uranium_fuel_cell$|uranium_23[58]$|centrifuge$",
    "Oritech's refinery and oil springs, TFMG (late-tech, materials)":
        r"pumpjack$|oil_refinery$|chemical_plant$|\w*_barrel$|crude_oil_deposit$|solid_fuel$|rocket_fuel$|pump$|storage_tank$",
    "Resource Nodes (#1142), Create's drills and the ore table; infinite water waits for Act 7":
        r"(burner|electric)_mining_drill$|(stone|steel|electric)_furnace$|(iron_ore|copper_ore|coal|stone|uranium_ore)_deposit$|offshore_pump$",
    "None needed: modules speed only MineTorio's machines, all cut; the pack's road is drive shards and echo cores (#1116)":
        r"(speed|effectivity|productivity)_module(_[23])?$|beacon$",
    "Tinkers gear, prefabs and CelesTech implants (gear family, rule 6); flight waits for Act 9":
        r"(light|heavy|modular)_armor$|power_armor(_mk2)?$|\w+_equipment$",
    "The gun line (guns), Superb Warfare's turrets, mines and vehicles (warfare), Create Big Cannons; Exile Core flasks for poison and slowness":
        r"pistol$|submachine_gun$|(combat_)?shotgun$|rocket_launcher$|flamethrower(_ammo|_turret)?$|\w*_magazine$"
        r"|(piercing_)?shotgun_shell$|\w*cannon_shell$|(explosive_)?rocket$|atomic_bomb$|(cluster_)?grenade$"
        r"|(poison|slowdown)_capsule$|land_mine$|(gun|laser|artillery)_turret$|artillery_(shell|targeting_remote)$"
        r"|discharge_defense_remote$|tank$|car$|explosives$",
    "Cosmonautics (late-tech); the satellite's job becomes the orbit kit's source (#1145)":
        r"rocket_silo$|satellite$|rocket_control_unit$|low_density_structure$",
    "Create, Exile Core and the stations (chunk loading is never offered: the engine runs unloaded factories, #1143)":
        r"radar$|chunk_loader$|(wooden|iron|steel)_chest$|small_lamp$|pipe(_to_ground)?$|repair_pack$|wrench$",
    "Vanilla walls and Superb Warfare's fortifications (warfare)": r"stone_wall$|gate$",
    "Create's mechanical crafter and the stations; Satiscraftory's constructor (Act 7, #1141)": r"assembling_machine_[123]$",
    "Almost Unified: its intermediates merge into the #c: items, so no conversion is left to make": r"dimensional_converter$",
    "Create's drills and dirt (vanilla); Create schematics for terrain": r"landfill$",
}
# Plain intermediates and raw resources with no `c:` tag of MineTorio's own: the pack's item does the job.
INTERMEDIATES = {
    "electronic_circuit": "create:electron_tube", "advanced_circuit": "#c:silicon", "processing_unit": "#c:silicon",
    "engine_unit": "create:precision_mechanism", "electric_engine_unit": "createaddition:electric_motor",
    "battery": "createaddition:modular_accumulator", "steel_plate": "#c:plates/steel", "plastic_bar": "#c:plates/plastic",
    "sulfur": "#c:dusts/sulfur", "coal": "minecraft:coal", "stone": "minecraft:cobblestone",
    "iron_ore": "#c:raw_materials/iron", "copper_ore": "#c:raw_materials/copper", "uranium_ore": "#c:raw_materials/uranium",
}
# Merged by Almost Unified: MineTorio ships these in the `c:` tags itself (data/c/tags/item/...).
MERGES = {"iron_plate": "#c:plates/iron", "copper_plate": "#c:plates/copper", "iron_gear_wheel": "#c:gears/iron",
          "iron_stick": "#c:rods/iron", "copper_cable": "#c:wires/copper"}
HIDES = {
    "lab": "Engine research reimplements the lab on Manifold (#1145); MineTorio's research is off",
    "guide_book": "Guide books are hidden (rule 4): the Ledger explains",
    **{f"{p}_science_pack": "The engine's act kits replace Factorio's packs (#1145); research is off"
       for p in ("automation", "logistic", "military", "chemical", "production", "utility", "space")},
}

# --- taken (families/factory-sim.md, "Taken") ---------------------------------------------------------------------
ENG, SUM, CON = "engineering", "summoning", "construction"
# id -> (act, change, skill, station, gate, notes)
TAKEN = {
    "arithmetic_combinator": (4, "recipe", ENG, "", "Engineering 22: nether quartz's timing (Act 4)", "numeric signals: the road beside the four boolean wire colours and CC: Tweaked's programs (#22); verb: compute a number from signals"),
    "decider_combinator": (4, "recipe", ENG, "", "Engineering 22: a comparator and nether quartz (Act 4)", "numeric signals; verb: compare and pass a signal"),
    "constant_combinator": (4, "recipe", ENG, "exile:workbench", "Engineering 22 at the workbench", "numeric signals; verb: set a number by hand"),
    "red_wire": (4, "recipe", ENG, "exile:workbench", "Engineering 22: redstone carries signals", "circuit wire: redstone's role (signals, never power)"),
    "green_wire": (4, "recipe", ENG, "exile:workbench", "Engineering 22: redstone carries signals", "circuit wire: redstone's role (signals, never power)"),
    "display_panel": (4, "recipe", ENG, "exile:workbench", "Engineering 22 at the workbench", "shows a signal's value in the world (rule 4: skeuomorphic)"),
    "programmable_speaker": (4, "recipe", ENG, "exile:workbench", "Engineering 22 at the workbench", "plays an alert on a signal"),
    "defender_capsule": (5, "recipe", SUM, "", "Summoning 30: cobalt frames (Act 5)", "Summoning's tech road: a thrown drone that fights beside you; verb: deploy, not cast or raise"),
    "distractor_capsule": (6, "recipe", SUM, "", "Summoning 38: sculk sensors from the Deep Dark (Act 6)", "Summoning's tech road: a decoy that draws the enemy's fire"),
    "destroyer_capsule": (7, "recipe", SUM, "", "Summoning 46: silicon and plastic (Act 7)", "Summoning's tech road: drones that chase and explode"),
    "spidertron": (9, "recipe", ENG, "", "Engineering 65: aluminium airframe, lithium cells (Act 9)", "the late legged vehicle (entity too); verb: walk a base-carrying mech over any terrain"),
    "spidertron_remote": (9, "recipe", ENG, "exile:workbench", "Engineering 65: Prometheum's non-locality (Act 9)", "drives a spidertron from afar"),
    "dimension_gate": (7, "recipe", ENG, "", "Engineering 46: biter frames from nests, nickel coils (Act 7)", "opens the biter dimension; an 18-block frame that charges from power (gateChargeGigajoules 50) and keeps both ends loaded while open: FE intake and the chunk loading are #632 checks"),
    "gate_frame": (7, "keep", "", "", "Placed by the dimension gate", "part of the gate's structure"),
    "biter_frame": (7, "keep", ENG, "exile:workbench", "Nest horns, carapace and worm resin from killing nests and biters (fight), or synthetic biomass (tech)", "its crafting_shaped recipe stays; the frame the gate is built from"),
    "synthetic_biomass": (7, "recipe", ENG, "exile:workbench", "Engineering 46: plastic (Act 7)", f"a second road to the biter frame: grow it, not hunt it ({PRINCIPLE})"),
    "stone_brick": (0, "recipe", CON, "exile:masonry_table", "Stonecutting stone", "a paving floor: walkers on it move faster and no mob spawns on it (MineTorio's floors); decor family may fold it into a Chipped group"),
    "concrete": (1, "recipe", CON, "exile:masonry_table", "Stonecutting concrete (Act 1)", "a faster paving floor, no spawns; concrete's role is poured structure"),
    "hazard_concrete": (1, "recipe", CON, "exile:masonry_table", "Concrete and dyes", "looks (decor)"),
    "refined_concrete": (4, "recipe", CON, "exile:masonry_table", "Concrete and steel (Act 4)", "the fastest paving floor, no spawns; burrowers can't dig under any concrete"),
    "refined_hazard_concrete": (4, "recipe", CON, "exile:masonry_table", "Refined concrete and dyes", "looks (decor)"),
    "biter_carapace": (3, "keep", "", "", "Biter and spitter drops (biterCarapaceChance)", "biter frame ingredient"),
    "nest_horn": (3, "keep", "", "", "A nest destroyed by a weapon (nestHornDrops)", "biter frame ingredient"),
    "worm_resin": (5, "keep", "", "", "Worm drops (wormResinChance)", "biter frame ingredient"),
}
# Mob drops MineTorio gives no use yet ("no use yet", its guide): kept as drops; jobs asked of gear and alchemy.
DROPS = {"acid_gland": 7, "flyer_stinger": 7, "pincer_claw": 7, "digging_claw": 5, "charger_horn": 5,
         "plasma_bladder": 6, "tanker_plate": 7}
DROP_NOTE = "MineTorio gives it no use yet: an orphaned mob drop, made a Core alchemy ingredient or a Tinkers modifier by its verb (#1133)"
BOSS_DROPS = {"queen_heart": (7, "The Queen, roaming the biter dimension"), "overmind_ganglion": (8, "The Overmind, leading the biter dimension's attacks")}
WITHERED = re.compile(r"withered_\w+_leaves$")

# --- mobs: sizes follow cumulative pollution (#1115); waves come through Exile Core's invasions (#1146) -------------
# Acts follow the audit's table and MineTorio's evolution order (its guide: chargers 30%, burrowers 40%, bombardiers
# 60%, tankers 70%, overminds 80%). Flyers live only in the biter dimension (its guide, "enemies found nowhere
# else"), so all four sizes open with it at Act 7, not Act 5 as the audit's table had them.
MOB_ACT = {"small_biter": 3, "medium_biter": 4, "big_biter": 6, "behemoth_biter": 7,
           "small_spitter": 4, "medium_spitter": 4, "big_spitter": 6, "behemoth_spitter": 7,
           "small_worm": 5, "medium_worm": 5, "big_worm": 6, "behemoth_worm": 7,
           "charger": 5, "burrower": 5, "bombardier": 6, "tanker": 7, "queen": 7, "overmind": 8}
for size in ("small", "medium", "big", "behemoth"):
    for kind in ("pincer", "spitter", "stinger"):
        MOB_ACT[f"{size}_{kind}_flyer"] = 7
PROJECTILES = {"fire_spit": 4, "plasma_blob": 6, "queen_barb": 7}
BOSSES = {"queen", "overmind"}
CUT_ENTITIES = {"train": "Create trains and Steam 'n' Rails (vehicles family)"}


def row(item, name, kind, act, gate, change, station="", skill="", level="", mechanism="", replaced_by="", notes=""):
    if skill and not level and isinstance(act, int):
        level = LEVEL[act]
    return {"mod": NS, "item": item, "name": name, "kind": kind, "act": act, "gate": gate, "station": station, "skill": skill,
            "level": level, "change": change, "mechanism": mechanism, "replaced_by": replaced_by, "notes": notes}


def load_index(idx_dir):
    paths = glob.glob(os.path.join(idx_dir, "minetorio*.json"))
    if not paths:
        sys.exit(f"no minetorio*.json in {idx_dir}: index the jar with tools/progression/index_jars.py")
    with open(paths[0], encoding="utf-8") as f:
        return json.load(f)


def lang_ids(idx):
    """id -> (name, kinds) from the en_us lang file: item, block and entity keys under minetorio."""
    out = {}
    for k, v in idx["lang"].items():
        m = re.match(r"^(item|block|entity)\.minetorio\.([a-z0-9_]+)$", k)
        if m:
            name, kinds = out.get(m.group(2), (v, set()))
            out[m.group(2)] = (name, kinds | {m.group(1)})
    return out


def classify(i, name, kinds):
    """The one ledger row for a MineTorio id."""
    full = f"{NS}:{i}"
    if i.endswith("_spawn_egg"):
        return row(full, name, "item", MOB_ACT.get(i[:-len("_spawn_egg")], 3), "Creative only", "hide", mechanism="datapack")
    if kinds == {"entity"}:
        if i in CUT_ENTITIES:
            return row(f"mob:{full}", name, "mob", "-", "Not offered: see replaced_by", "cut", mechanism="datapack",
                       replaced_by=CUT_ENTITIES[i], notes="the train entity of its cut rail set")
        if i in PROJECTILES:
            a = PROJECTILES[i]
            return row(f"mob:{full}", name, "mob", a, "A projectile of its biters", "keep", mechanism="none", notes="projectile")
        a = MOB_ACT[i]
        boss = i in BOSSES
        if i == "overmind":
            gate = f"Leads attack groups from evolution 80% (Act 8); level band {BAND[a]}"
        elif i == "queen" or "flyer" in i:
            gate = f"The biter dimension (Act 7), through the dimension gate; level band {BAND[a]}"
        else:
            gate = f"Nests from the Frontier ring (nestMinDistanceFromSpawn 3000); level band {BAND[a]}"
        notes = ("named optional mid-boss of the biter wars; MineTorio fight and guaranteed trophy retained; no ladder core (#1529)" if boss else
                 "size by the world's cumulative pollution (evolution, #1115); waves through Exile Core's invasions, Smog Night is theirs (#1146)")
        return row(f"mob:{full}", name, "boss" if boss else "mob", a, gate, "keep" if boss else "hook" if a > 3 else "config",
                   mechanism="none" if boss else "core-hook" if a > 3 else "config", notes=notes)
    if i in TAKEN:
        a, ch, sk, st, gate, notes = TAKEN[i]
        return row(full, name, "block" if "block" in kinds else "item", a, gate, ch, station=st, skill=sk,
                   mechanism="datapack" if ch == "recipe" else "none", notes=notes)
    if i in DROPS:
        return row(full, name, "item", DROPS[i], "A biter-dimension or nest mob's drop", "keep", mechanism="none", notes=DROP_NOTE)
    if i in BOSS_DROPS:
        a, src = BOSS_DROPS[i]
        return row(full, name, "item", a, src, "keep", mechanism="none", notes="verb: alchemy ingredient: walks to " + ("Bane Oil" if i == "queen_heart" else "Hooked Oil") + " on the oil map (#1529)")
    if WITHERED.match(i):
        return row(full, name, "block", 3, "Exile Core's air withers leaves where it is bad (MineTorio's own tree-killing off)",
                   "hook", mechanism="core-hook", notes="#1146: Exile Core's air model swaps leaves for these")
    if i == "biter_spawner":
        return row(full, name, "block", 3, "Biter nests generate from the Frontier ring (nestMinDistanceFromSpawn 3000)",
                   "config", mechanism="config", notes="nests expand (nestExpansionMinutes 30); a polluted region draws their waves (#1146)")
    if i == "body":
        return row(full, name, "block", 0, "Placed where a player dies", "hook", mechanism="core-hook",
                   replaced_by="gravestone:gravestone",
                   notes="MineTorio keeps a dead player's things in a body block; no config key turns it off. Which of it and Gravestone takes the drops is a #632 boot check")
    if i in MERGES:
        return row(full, name, "item", 1, "Not offered: see replaced_by", "merge", mechanism="config", replaced_by=MERGES[i],
                   notes="Almost Unified: MineTorio ships it in this tag")
    if i in INTERMEDIATES:
        return row(full, name, "item", "-", "Not offered: see replaced_by", "cut", mechanism="datapack", replaced_by=INTERMEDIATES[i],
                   notes="Factorio intermediate")
    if i in HIDES:
        return row(full, name, "block" if "block" in kinds else "item", 1, "Not offered", "hide", mechanism="datapack", notes=HIDES[i])
    for repl, pat in CUTS.items():
        if re.fullmatch(pat, i):
            return row(full, name, "block" if "block" in kinds else "item", "-", "Not offered: see replaced_by", "cut",
                       mechanism="datapack", replaced_by=repl, notes="entity too" if "entity" in kinds else "")
    raise SystemExit(f"unclassified MineTorio id: {i}")


MECHANICS = [
    row("mechanic:minetorio:pollution", "Pollution", "mechanic", "-", "Off (enablePollution=false)", "cut", mechanism="config",
        replaced_by="Exile Core's air (PollutionService), fed by the engine's per-component rates (#1145)",
        notes="its own pollution off also stops its own pollution-drawn attacks; waves come through Exile Core's invasions (#1146)"),
    row("mechanic:minetorio:research", "Research and 190 technologies", "mechanic", 1, "Off (enableResearch=false): every MineTorio recipe left is open",
        "hook", mechanism="config", replaced_by="Engine research on Manifold (#1145)",
        notes="its technology JSON format (data/minetorio/technology) is the engine's format; the pack's tree is the Ledger's (#22)"),
    row("mechanic:minetorio:tree_killing", "Pollution kills trees", "mechanic", "-", "Off (pollutionKillsTrees=false)", "cut", mechanism="config",
        replaced_by="Exile Core's air withers leaves into MineTorio's withered leaves (#1146)"),
    row("mechanic:minetorio:machine_breaking", "Biters and meltdowns destroy machines", "mechanic", "-",
        "Off (bitersDestroyMachines=false, meltdownDestroysMachines=false)", "cut", mechanism="config",
        replaced_by="Breaches stay repairable: biters attack players and defences, never tear machines down"),
    row("mechanic:minetorio:hand_crafting", "Hand crafting (G)", "mechanic", "-", "Its key and inventory tab are removed", "cut",
        mechanism="core-hook", replaced_by="Exile Core's stations",
        notes="Exile Compat minetorio.NoHandCraftKeyMixin and HiddenTabsMixin (Ian, 2026-12-02); every minetorio:machine recipe is removed or replaced by a grid recipe"),
    row("mechanic:minetorio:train_chunk_loading", "Trains load chunks", "mechanic", "-", "Off (trainsLoadChunks=false)", "cut",
        mechanism="config", replaced_by="Never offered: the engine's measured clock runs unloaded factories (#1143)"),
    row("mechanic:minetorio:ore_patches", "Ore patches (deposits)", "mechanic", "-", "Its biome modifier removed", "cut",
        mechanism="datapack", replaced_by="Resource Nodes (#1142)",
        notes="the biter dimension uses overworld biomes, so its patches go too; its rich nodes are Resource Nodes' (#1142)"),
    row("mechanic:minetorio:biter_nests", "Biter nests in the world", "mechanic", 3, "From the Frontier ring (nestMinDistanceFromSpawn 3000)",
        "config", mechanism="config", notes="enableBiters=true; nests expand every ~30 min, faster with evolution"),
    row("dimension:minetorio:biter_dimension", "The biter dimension", "dimension", 7, "Through a charged dimension gate (Act 7)",
        "keep", mechanism="none", notes="an expedition world: dense nests, the Queen (7) and the Overmind (8)"),
    row("config:minetorio-client.toml", "Factorio art from an installed copy", "config", "-", "Off (factorioArt=OFF)", "cut",
        mechanism="config", replaced_by="MineTorio's own placeholder art; the pack ships no Factorio assets"),
]
PLACEHOLDERS = [
    row("mechanic:manifold:engine", "Manifold: the factory simulation engine", "mechanic", 0,
        "Always on: loaded components tick live, unloaded ones step every 20 ticks inside a 2 ms budget", "hook",
        mechanism="fork", notes="docs/simulation-engine.md; two clocks #1143, units W (#35), adapters #1144"),
]
for r in PLACEHOLDERS:
    r["mod"] = r["item"].split(":")[1]

# Resource Nodes (the fork in mods/resource-nodes, #1142). Specific rows follow the glob: later rows win for an id.
NODE_ROWS = [
    row("jd_resource_nodes:node_*", "Resource node (impure, normal, pure)", "block", 0,
        "Found in the world: an ore as a node, purity weights 60/30/10; mined by hand, Create drills, later the miner",
        "worldgen", mechanism="fork",
        notes="NodeStrain: reserve 64/160/400 harvests by purity, refill slows with strain, spent at the reserve (#1142); "
              "nodes placed per act ring by exile-ores node_* features (#1221); "
              "harvests post a BreakEvent for the ore (Mining XP, #1222)"),
    row("jd_resource_nodes:node_*emerald_*", "Emerald node", "block", "-", "Not offered: see replaced_by", "cut",
        mechanism="config", replaced_by="none: emeralds are not a pack material (disabled_nodes_global)"),
    row("jd_resource_nodes:node_pressurizer", "Node pressurizer", "block", 7,
        "Engineering 46 at the engineering bench: a motor, a pump and capacitors on steel", "recipe",
        skill=ENG, mechanism="datapack",
        notes="burns FE to relieve a node's strain (rated 128 FE/t holds a node at its pure rate); one road of the open "
              "condition strain relief (NodeStrainAccess.relieve)"),
    row("jd_resource_nodes:node_configurator", "Node configurator", "item", 0, "Creative only: an operator's tool",
        "hide", mechanism="datapack", notes="sets a node's purity and output by hand; creative and ops only"),
    row("mechanic:jd_resource_nodes:strain", "Node strain and relief", "mechanic", 0,
        "Always on: every node harvest adds strain; anything that relieves strain answers it (Act 7 pressurizer first)",
        "hook", mechanism="fork", notes="api.NodeStrainAccess is open to any mod or script (README § Principles)"),
    row("mechanic:jd_resource_nodes:scanner", "The V-key node scanner", "mechanic", 0, "Off by config",
        "config", mechanism="config", replaced_by="satiscraftory resource scanner (Act 1, #1141)",
        notes="scanner_enabled=false and the key unbound"),
]
# Manifold, the engine (mods/manifold). Its buildings are crafted at the bench like any block (Ian, 2026-11-30: "move
# the Factorio stuff into the normal crafting"); the build gun places a crafted building at reach (its building_costs
# data name the building itself). Stations come from the big-grid specs; the generic test blocks are hidden.
BENCH = "Engineering {} at the engineering bench: {}"
GRAND = "Engineering {} at the grand assembly table: {}"
ENGINE_ROWS = [
    row("manifold:container", "Container", "block", 6, BENCH.format(38, "a chest boxed in steel and iron rods"),
        "recipe", skill=ENG, mechanism="datapack",
        notes="the engine's edge to chests, hoppers, Create funnels and AE2 (IItemHandler, rate-limited)"),
    row("manifold:machine", "Constructor", "block", 7, BENCH.format(46, "nickel, silicon, certus quartz, copper wire"),
        "recipe", skill=ENG, mechanism="datapack", notes="the engine's machine; recipes in machine_recipes data, power and pollution from machine_kind data"),
    row("manifold:splitter", "Splitter", "block", 7, BENCH.format(46, "nickel chutes and a silicon gate"),
        "recipe", skill=ENG, mechanism="datapack", notes="lane belts are Act 7 (Ian: Create's belts before)"),
    row("manifold:merger", "Merger", "block", 7, BENCH.format(46, "nickel chutes and a silicon gate"),
        "recipe", skill=ENG, mechanism="datapack"),
    row("manifold:grid_interface", "Grid interface", "block", 7,
        "Engineering 46 at the engineering bench: nickel coils, a silicon switch, capacitors", "recipe", skill=ENG,
        mechanism="datapack", notes="FE in and out of the engine grid at 2 kW per FE/t (#35)"),
    row("manifold:cable_cutter", "Cable cutter", "item", 6, "Copper wire, an iron plate and shears", "recipe",
        mechanism="datapack", notes="removes engine cables; its recipe is in Satiscraftory's data"),
    row("manifold:lab", "Lab", "block", 1, "Engineering 5 at the workbench: a brass casing and sheets, glass panes, a book",
        "recipe", station="exile:workbench", skill=ENG, mechanism="datapack",
        notes="verb: research. Eats research kits from a Create funnel or chute (its item edge) or the engine's lanes and "
              "containers; one world-wide queue (/manifold research); finished technologies become patterns every "
              "machine may run (#1145)"),
    row("manifold:consumer", "Consumer (void sink)", "block", "-", "Not offered: see replaced_by", "cut",
        mechanism="datapack", replaced_by="teardown (#37) and townsfolk orders: no void sink (design call 17)"),
    row("manifold:producer", "Producer (creative source)", "block", 0, "Creative only", "hide", mechanism="datapack",
        notes="a test source of items"),
    row("manifold:power_producer", "Power producer (creative source)", "block", 0, "Creative only", "hide",
        mechanism="datapack", notes="a test source of power"),
    row("manifold:power_link", "Power link", "item", 0, "Creative only", "hide", mechanism="datapack",
        notes="the generic linker; Satiscraftory's cable is the player's"),
    row("manifold:multiblock_filler", "Multiblock filler", "block", 0, "Placed by multiblocks", "hide",
        mechanism="none", notes="technical block"),
]
for r in ENGINE_ROWS:
    r["mod"] = "manifold"

# Satiscraftory (mods/satiscraftory, GPLv3): buildings are crafted at the bench in each act's materials and the build
# gun places them at reach; its tier unlocks are cut (the recipes' materials and research gate it); its intermediates
# are the pack's c: items (#1141).
SATIS_ROWS = [
    row("satiscraftory:resource_scanner", "Resource scanner", "item", 1, "Brass and iron plates and a compass at the workbench",
        "recipe", mechanism="datapack", notes="finds nodes and shows purity; reads Satiscraftory's old node index until #1271"),
    row("satiscraftory:build_gun", "Build gun", "item", 2, "Electrum, Shardglass, brass and iron at the workbench", "recipe",
        mechanism="datapack", notes="places crafted engine buildings at reach, lays lane belts in a line; demolish refunds the building"),
    row("satiscraftory:miner_mk1", "Miner", "block", 6, 'Engineering 38 at the engineering bench: coil, shaft, echo shards, cogwheels, steel component, screws, steel plates and rods', "recipe",
        skill=ENG, mechanism="datapack",
        notes="scans real ore under the drill, six blocks minimum, up to 120 items per minute (#1271)"),
    row("satiscraftory:biomass_burner", "Biomass burner", "block", 6, 'Engineering 38 at the engineering bench: steel plates and rods, copper coil, copper wire, blast bricks and iron grate rods',
        "recipe", skill=ENG, mechanism="datapack", notes="the engine grid's first generator (300 kW), organic fuels"),
    row("satiscraftory:power_pole_mk1", "Power pole", "block", 6, 'Engineering 38 at the engineering bench: steel rods, copper wire and LV relays', "recipe",
        skill=ENG, mechanism="datapack"),
    row("satiscraftory:cable", "Cable", "item", 6, "Copper wire", "recipe", mechanism="datapack",
        notes="links engine power poles and machines"),
    row("satiscraftory:screws", "Screws", "item", 6, "Iron rods", "recipe", mechanism="datapack",
        notes="kept: no other live screw (tfmg:screw is cut)"),
    row("satiscraftory:belt_mk1", "Lane belt", "block", 7, BENCH.format(46, "plastic, steel, iron rods"), "recipe",
        skill=ENG, mechanism="datapack", notes="Ian: Create's belts for Acts 0-6, lane belts from Act 7"),
    row("satiscraftory:belt_mk2", "Lane belt Mk2", "block", 8, GRAND.format(55, "platinum, plastic, screws"), "recipe",
        skill=ENG, mechanism="datapack"),
    row("satiscraftory:belt_mk3", "Lane belt Mk3", "block", 9, GRAND.format(65, "prometheum, titanium, plastic"), "recipe",
        skill=ENG, mechanism="datapack"),
    row("satiscraftory:iron_plate", "Iron plate", "item", 1, "Unified into create:iron_sheet", "merge", mechanism="datapack",
        replaced_by="create:iron_sheet (#c:plates/iron)"),
    row("satiscraftory:iron_rod", "Iron rod", "item", 1, "Unified into createaddition:iron_rod", "merge", mechanism="datapack",
        replaced_by="createaddition:iron_rod (#c:rods/iron)"),
    row("satiscraftory:copper_sheet", "Copper sheet", "item", 0, "Unified into create:copper_sheet", "merge", mechanism="datapack",
        replaced_by="create:copper_sheet (#c:plates/copper)"),
    row("satiscraftory:wire", "Wire", "item", 3, "Unified into createaddition:copper_wire", "merge", mechanism="datapack",
        replaced_by="createaddition:copper_wire (#c:wires/copper)"),
    row("satiscraftory:iron_resource_node", "Iron resource node", "block", 0, "Not generated", "hide", mechanism="datapack",
        notes="stays registered for old worlds; Resource Nodes' nodes replace it"),
    row("satiscraftory:copper_resource_node", "Copper resource node", "block", 0, "Not generated", "hide",
        mechanism="datapack", notes="stays registered for old worlds; Resource Nodes' nodes replace it"),
    row("mechanic:satiscraftory:node_worldgen", "Satiscraftory's own node worldgen", "mechanic", "-",
        "Not offered: see replaced_by", "cut", mechanism="datapack", replaced_by="Resource Nodes (one node system)"),
    row("mechanic:satiscraftory:tier_unlocks", "Satiscraftory's tier unlocks", "mechanic", "-",
        "Not offered: see replaced_by", "cut", mechanism="fork", replaced_by="bench recipes in act materials; research #1145"),
]
for r in SATIS_ROWS:
    r["mod"] = "satiscraftory"

for r in NODE_ROWS:
    r["mod"] = "jd_resource_nodes"


# --- recipes ------------------------------------------------------------------------------------------------------
def shaped(out, pattern, key, count=1, category="redstone"):
    return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": NS}], "type": "minecraft:crafting_shaped",
            "category": category, "pattern": pattern, "key": {k: ing(v) for k, v in key.items()},
            "result": {"id": f"{NS}:{out}", "count": count}}


def shapeless(out, items, count=1, category="misc"):
    return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": NS}], "type": "minecraft:crafting_shapeless",
            "category": category, "ingredients": [ing(v) for v in items], "result": {"id": f"{NS}:{out}", "count": count}}


def cutting(out, src, count=1):
    return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": NS}], "type": "minecraft:stonecutting",
            "ingredient": ing(src), "result": {"id": f"{NS}:{out}", "count": count}}


def ing(v):
    return {"tag": v[1:]} if v.startswith("#") else {"item": v}


# Small kept pieces, 3x3 or less. Each metal and part by its role (material-roles.md): redstone carries signals,
# quartz keeps time, copper carries power, iron is the plain housing.
RECIPES = {
    "constant_combinator": shaped("constant_combinator", ["RTR", "IWI"], {"R": "#c:dusts/redstone", "T": "minecraft:redstone_torch", "I": "#c:plates/iron", "W": "#c:wires/copper"}),
    "red_wire": shapeless("red_wire", ["#c:dusts/redstone", "#c:strings", "#c:dyes/red"], 2, "redstone"),
    "green_wire": shapeless("green_wire", ["#c:dusts/redstone", "#c:strings", "#c:dyes/green"], 2, "redstone"),
    "display_panel": shaped("display_panel", ["GGG", "RLR", "III"], {"G": "#c:glass_panes", "R": "#c:dusts/redstone", "L": "#c:dusts/glowstone", "I": "#c:plates/iron"}),
    "programmable_speaker": shaped("programmable_speaker", ["INI", "QRQ", "IWI"], {"I": "#c:plates/iron", "N": "minecraft:note_block", "Q": "#c:gems/quartz", "R": "#c:dusts/redstone", "W": "#c:wires/copper"}),
    "spidertron_remote": shaped("spidertron_remote", [" P ", "ARA", "ASA"], {"P": "#c:ingots/prometheum", "A": "#c:plates/aluminum", "R": "#c:dusts/redstone", "S": "#c:silicon"}),
    "synthetic_biomass": shapeless("synthetic_biomass", ["#c:plates/plastic", "#c:plates/plastic", "minecraft:rotten_flesh", "#c:slime_balls"]),
    "stone_brick": cutting("stone_brick", "#c:stones"),
    "concrete": cutting("concrete", "#c:concretes", 2),
    "hazard_concrete": shapeless("hazard_concrete", ["minetorio:concrete"] * 4 + ["#c:dyes/yellow", "#c:dyes/black"], 4, "building"),
    "refined_concrete": shaped("refined_concrete", ["CCC", "CSC", "CCC"], {"C": "minetorio:concrete", "S": "#c:plates/steel"}, 8, "building"),
    "refined_hazard_concrete": shapeless("refined_hazard_concrete", ["minetorio:refined_concrete"] * 4 + ["#c:dyes/yellow", "#c:dyes/black"], 4, "building"),
}
KEEP_JAR = {"minetorio:biter_frame_crafting_table"}  # already a crafting_shaped recipe of drops (or synthetic biomass)


def big_specs():
    specs = []
    for path in BIGS:
        with open(path, encoding="utf-8") as f:
            specs += json.load(f)["recipes"]
    return specs


def big_ids():
    return {r["id"] for r in big_specs()}


def with_big_grid(rows):
    """Station and note exactly as tools/progression/big_recipes.py writes them, so the two agree on a rerun."""
    sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
    import big_recipes
    targets = big_recipes.ledger_targets(big_specs())
    for r in rows:
        if r["item"] in targets:
            r["station"], note = targets[r["item"]]
            r["notes"] = big_recipes.with_note(r["notes"], note)
    return rows


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def main(argv):
    if len(argv) != 1:
        sys.exit(__doc__)
    idx = load_index(argv[0])
    ids = lang_ids(idx)
    rows = [classify(i, n, k) for i, (n, k) in sorted(ids.items())]
    rows = with_big_grid(rows + MECHANICS + PLACEHOLDERS + NODE_ROWS + ENGINE_ROWS + SATIS_ROWS)
    with open(LEDGER, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=COLS, lineterminator="\n")
        w.writeheader()
        w.writerows(rows)

    write_json(os.path.join(DP, NS, "neoforge/biome_modifier/deposits.json"), {"type": "neoforge:none"})
    for rid, recipe in RECIPES.items():
        write_json(os.path.join(DP, NS, "recipe", rid + ".json"), recipe)
    ours = {f"{NS}:{r}" for r in RECIPES} | big_ids() | KEEP_JAR
    remove = sorted(set(idx["recipes"]) - ours)
    write_json(RULES, {"_comment": "Generated by tools/progression/generators/minetorio/gen_minetorio.py (factory-sim, #1146): "
                                   "every MineTorio recipe but the kept pieces'. Rerun the generator to change it.",
                       "remove": remove})

    from collections import Counter
    print(f"{len(ids)} MineTorio ids; {len(rows)} rows: " + ", ".join(f"{k} {v}" for k, v in sorted(Counter(r['change'] for r in rows).items())))
    print(f"{len(RECIPES)} recipes written, {len(big_ids())} big-grid specs, {len(remove)} jar recipes removed of {len(idx['recipes'])}")


if __name__ == "__main__":
    main(sys.argv[1:])
