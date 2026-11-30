#!/usr/bin/env python3
"""Generate the late-tech family's ledger, data pack overrides and Core data.
Run from anywhere: python3 gen.py  (writes into /home/user/friendsgiving-mc-27)."""
import json, os, re, csv, copy, fnmatch

REPO = "/home/user/friendsgiving-mc-27"
IDX = "/home/user/content-index"
DP = os.path.join(REPO, "datapacks/exile-progression/data")
FALSE = {"neoforge:conditions": [{"type": "neoforge:false"}]}
PRESENT = {"create", "ae2", "irons_spellbooks", "extendedae", "tconstruct", "tfmg", "chemlib", "minecraft"}

def load(name):
    return json.load(open(os.path.join(IDX, name)))

ORI = load("oritech-neoforge-1.21.1-1.2.14.json")
CEL = load("celestech-0.1.10-alpha-1.21.1-neoforge.json")
CS = load("creatingspace-1.21.1-1.7.23.json")
COS = load("cosmonautics-26.08.307.json")

written = {"recipe_off": 0, "recipe_rewrite": 0, "loot": 0, "worldgen": 0}

def wjson(path, obj):
    full = os.path.join(DP, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")

def loads_here(r):
    """Would this recipe load in our pack (its mod conditions are met)?"""
    for c in r.get("neoforge:conditions", []):
        if c.get("type") == "neoforge:mod_loaded" and c.get("modid") not in PRESENT:
            return False
        if c.get("type") == "neoforge:false":
            return False
    return True

def results(r):
    out = []
    for k in ("result", "results", "salida", "salidas", "resultado", "output"):
        v = r.get(k)
        if v is None:
            continue
        vs = v if isinstance(v, list) else [v]
        for x in vs:
            if isinstance(x, str):
                out.append(x)
            elif isinstance(x, dict):
                i = x.get("id") or x.get("item")
                if isinstance(i, dict):
                    i = i.get("id")
                if isinstance(i, str):
                    out.append(i)
    return out

def rpath(rid):
    ns, p = rid.split(":", 1)
    return f"{ns}/recipe/{p}.json"

def off(rid):
    wjson(rpath(rid), FALSE)
    written["recipe_off"] += 1

def put(rid, obj):
    wjson(rpath(rid), obj)
    written["recipe_rewrite"] += 1

def name_of(d, i):
    ns, p = i.split(":", 1)
    return d["lang"].get(f"item.{ns}.{p}") or d["lang"].get(f"block.{ns}.{p}") or p.replace("_", " ").title()

ROWS = []
def row(mod, item, act, gate, change, name="", kind="", station="", skill="", level="", mechanism="", replaced_by="", notes=""):
    ROWS.append(dict(mod=mod, item=item, name=name, kind=kind, act=str(act), gate=gate, station=station, skill=skill,
                     level=str(level), change=change, mechanism=mechanism, replaced_by=replaced_by, notes=notes))

LV = {7: 46, 8: 55, 9: 65}

# =====================================================================================================================
# ORITECH
# =====================================================================================================================
O = "oritech"
oids = sorted(set(ORI["items"]) | set(ORI["blocks"]))
for k in ORI["lang"]:
    p = k.split(".")
    if p[0] in ("item", "block") and len(p) == 3 and p[1] == O:
        oids.append(f"{O}:{p[2]}")
oids = sorted(set(oids))

GEAR = ["exo_boots", "exo_chestplate", "exo_helmet", "exo_leggings", "exo_jetpack", "jetpack", "jetpack_elytra",
        "jetpack_exo_elytra", "hand_drill", "chainsaw", "electric_mace", "portable_laser", "promethium_axe",
        "promethium_pickaxe"]
AUG = ["simple_augment_station", "advanced_augment_station", "arcane_augment_station", "augment_application_block"]
ENCH = ["enchanter_block", "enchantment_catalyst_block"]
SPAWN = ["spawner_cage_block", "spawner_controller_block"]
PIPES = ["item_pipe", "item_pipe_duct_block", "framed_item_pipe", "transparent_item_pipe", "fluid_pipe",
         "fluid_pipe_duct_block", "framed_fluid_pipe", "pipe_booster_block", "item_filter_block"]
PIPE_TECH = ["item_pipe_connection", "framed_item_pipe_connection", "transparent_item_pipe_connection",
             "fluid_pipe_connection", "framed_fluid_pipe_connection"]
DRONES = ["drone_port_block"]
NUKES = ["nuke", "low_yield_nuke"]
FLUXITE = ["fluxite", "fluxite_block", "still_molten_fluxite_block", "still_molten_fluxite_bucket"]
TECH_HIDE = ["addon_indicator_block", "black_hole_inner", "black_hole_middle", "black_hole_outer", "creative_storage_block",
             "creative_tank_block", "creative_tank_item_model", "tank_item_model", "superconductor_connection", "framed_superconductor_connection",
             "hangar_door_helper", "machine_core_hidden", "pump_trunk_block", "quarry_beam_ring",
             "reactor_explosion_large", "reactor_explosion_medium", "reactor_explosion_small", "tech_door_hinge",
             "frame_gantry_arm", "block_destroyer_head", "block_fertilizer_head", "block_placer_head",
             "reactor_cold_indicator_block", "reactor_hot_indicator_block", "reactor_medium_indicator_block",
             "machine_combi_addon", "tainted_refinery_block"]
# merged into the pack's one item (ChemLib for elements; the first mod in act order for alloys; AE2 for silicon)
MERGE = {
    "steel_ingot": "#c:ingots/steel", "steel_block": "#c:storage_blocks/steel", "steel_dust": "#c:dusts/steel",
    "electrum_ingot": "#c:ingots/electrum", "electrum_block": "#c:storage_blocks/electrum", "electrum_dust": "#c:dusts/electrum",
    "silicon": "#c:silicon (AE2's silicon)", "silicon_block": "#c:storage_blocks/silicon",
    "nickel_ingot": "#c:ingots/nickel (ChemLib)", "nickel_nugget": "#c:nuggets/nickel (ChemLib)",
    "nickel_block": "#c:storage_blocks/nickel (ChemLib)", "nickel_dust": "#c:dusts/nickel (ChemLib)",
    "platinum_ingot": "#c:ingots/platinum (ChemLib)", "platinum_nugget": "#c:nuggets/platinum (ChemLib)",
    "platinum_block": "#c:storage_blocks/platinum (ChemLib)", "platinum_dust": "#c:dusts/platinum (ChemLib)",
    "uranium_dust": "#c:dusts/uranium (ChemLib)", "plutonium_dust": "#c:dusts/plutonium (ChemLib)",
    "copper_dust": "#c:dusts/copper (ChemLib)", "iron_dust": "#c:dusts/iron (ChemLib)", "gold_dust": "#c:dusts/gold (ChemLib)",
    "copper_nugget": "#c:nuggets/copper", "coal_dust": "#c:dusts/coal", "quartz_dust": "#c:dusts/quartz",
}
CUT_SILICON = ["raw_silicon", "still_silicon_wash_block", "still_silicon_wash_bucket"]

ACT8 = ["platinum", "uranium", "plutonium", "reactor", "accelerator", "particle_collector", "atomic_forge", "duratium",
        "overcharged_crystal", "heisenberg", "super_ai_chip", "advanced_computing_engine", "machine_core_5",
        "machine_core_6", "unstable_container", "black_hole", "shrinker", "strange_matter", "unholy_intelligence",
        "dubios_container", "flux_gate", "superconductor", "large_storage_block", "big_solar_panel_block",
        "bio_generator_block", "ion_thruster", "silicon_wafer", "endstone_platinum", "machine_ultimate_addon",
        "advanced_battery", "reinforced_carbon_sheet", "deep_drill_block"]
ACT9 = ["prometheum", "machine_core_7"]

def ori_act(p):
    if any(p.startswith(a) or a in p for a in ACT9):
        return 9
    if any(a in p for a in ACT8):
        return 8
    return 7

MACHINE_STATIONS = {
    "pulverizer_block", "fragment_forge_block", "foundry_block", "centrifuge_block", "assembler_block",
    "powered_furnace_block", "refinery_block", "cooler_block", "atomic_forge_block", "laser_arm_block",
    "deep_drill_block", "particle_collector_block", "accelerator_controller", "reactor_controller"}

row(O, "oritech:*", 7, "Engineering 46; nickel (Act 7) and the Oritech machine core", "gate", kind="item",
    station="exile:engineering_bench", skill="engineering", level=46, mechanism="datapack",
    notes="Default for Oritech: the multiblock and FE tier opens at Act 7. Every machine needs nickel (motor, magnetic coil), so nickel's Act 7 placement gates the tier. Specific rows follow.")

# wave 3 (consolidation): change, act, replaced_by, notes
W3 = {
    "biosteel_ingot": ("merge", "#c:ingots/steel (alloyed:steel_ingot)", "Wave 3: one steel. Biosteel (iron + biopolymer) did steel's job; its one kept use, the bio generator, takes #c:ingots/steel."),
    "biosteel_block": ("merge", "#c:storage_blocks/steel", "Wave 3: one steel."),
    "biosteel_dust": ("merge", "#c:dusts/steel", "Wave 3: one steel."),
    "still_molten_biosteel_block": ("cut", "#c:ingots/steel", "Wave 3: molten biosteel only fed the cut Productive Metalworks compat."),
    "still_molten_biosteel_bucket": ("cut", "#c:ingots/steel", "Wave 3."),
    "biomass": ("merge", "createbiomass:biomass_powder", "Wave 3: one biomass (create-power: Create: Biomass). Oritech's grinder and pulverizer biomass recipes are off; its recipes that took #c:fuels/bio take biomass powder."),
    "biomass_block": ("merge", "createaddition:biomass_pellet_block", "Wave 3: one biomass storage block (create-power keeps CA's pallet for bio-pellets)."),
    "solid_biofuel": ("merge", "createbiomass:bio_pellet", "Wave 3: one solid biofuel (create-power: THE solid biofuel is the bio-pellet). The bio generator and the biopolymer centrifuge take the pellet."),
    "packed_wheat": ("cut", "minecraft:hay_block", "Wave 3: a second wheat bale; it only fed the cut biomass routes."),
    "steam_engine_block": ("cut", "create:steam_engine", "Wave 3: one steam engine. Create's boiler and steam engine with the Crafts & Additions alternator turn steam into power from Act 2."),
    "steam_boiler_addon": ("cut", "create:steam_engine (Create's boiler)", "Wave 3: made Oritech generators boil water for the cut steam engine."),
    "wrench": ("cut", "create:wrench", "Wave 3: one wrench. Oritech's is a pipe wrench and its pipes are cut."),
    # #407: the energy wires (Ender IO conduits, Act 3) carry FE, so the energy pipe goes the way of the item and fluid pipes
    **{k: ("cut", "enderio:conduit (an energy wire)", "One-mod rule (#407): the energy wires (Ender IO conduits, Act 3, 10,000 FE/t, docs/wiring-conduits.md) carry FE at the pipe's rate. The charger and the reactor energy port take an energy wire instead.")
       for k in ("energy_pipe", "energy_pipe_duct_block", "framed_energy_pipe")},
    **{k: ("cut", "enderio:conduit (an energy wire)", "Technical part of a cut pipe (#407).")
       for k in ("energy_pipe_connection", "framed_energy_pipe_connection")},
    "ceiling_light": ("merge", "light_bulb_addon_create_crafts_and__addions:ceiling_light", "Wave 3 (create-power's request): plain decor (steel and glowstone, no power, no function); Advanced Electricity's ceiling light is the pack's industrial ceiling light."),
    "ceiling_light_hanging": ("merge", "light_bulb_addon_create_crafts_and__addions:ceiling_light", "Wave 3: the hanging form of the merged ceiling light (chain plus light)."),
    # wave 3b (frameworks)
    "small_tank_block": ("cut", "create:fluid_tank (placed) and createdieselgenerators:canister (carried)", "Wave 3b (frameworks): one fluid-storage framework, Create's tanks. The refinery module takes a Create fluid tank."),
    "camo_paint": ("cut", "mechanic:dye_framework", "Wave 3b (frameworks): one colour framework (the 16 vanilla dyes); Oritech's machine paints only recoloured its own machines."),
    "diamond_paint": ("cut", "mechanic:dye_framework", "Wave 3b (frameworks): one colour framework (the 16 vanilla dyes); Oritech's machine paints only recoloured its own machines."),
    "fluxite_paint": ("cut", "mechanic:dye_framework", "Wave 3b (frameworks): one colour framework (the 16 vanilla dyes); Oritech's machine paints only recoloured its own machines."),
    "industrial_paint": ("cut", "mechanic:dye_framework", "Wave 3b (frameworks): one colour framework (the 16 vanilla dyes); Oritech's machine paints only recoloured its own machines."),
    "netherite_paint": ("cut", "mechanic:dye_framework", "Wave 3b (frameworks): one colour framework (the 16 vanilla dyes); Oritech's machine paints only recoloured its own machines."),
    "orange_paint": ("cut", "mechanic:dye_framework", "Wave 3b (frameworks): one colour framework (the 16 vanilla dyes); Oritech's machine paints only recoloured its own machines."),
    "redstone_paint": ("cut", "mechanic:dye_framework", "Wave 3b (frameworks): one colour framework (the 16 vanilla dyes); Oritech's machine paints only recoloured its own machines."),
    "sculk_paint": ("cut", "mechanic:dye_framework", "Wave 3b (frameworks): one colour framework (the 16 vanilla dyes); Oritech's machine paints only recoloured its own machines."),
    "white_paint": ("cut", "mechanic:dye_framework", "Wave 3b (frameworks): one colour framework (the 16 vanilla dyes); Oritech's machine paints only recoloured its own machines."),
    "small_uranium_dust": ("cut", "#c:dusts/uranium (ChemLib)", "Wave 3: after the redstone-to-uranium recipes were cut it only round-tripped with uranium dust (nine to one and back)."),
}
for i in oids:
    p = i.split(":", 1)[1]
    nm = name_of(ORI, i)
    a = ori_act(p)
    if p in W3:
        ch, rb, nt = W3[p]
        kind = "fluid" if p.startswith("still_") else "block" if i in ORI["blocks"] else "item"
        row(O, i, "-" if ch == "cut" else a, "none" if ch == "cut" else "Act material", ch, nm, kind, mechanism="datapack", replaced_by=rb, notes=nt)
    elif p in GEAR:
        row(O, i, "-", "none", "cut", nm, "item", mechanism="datapack", replaced_by="tconstruct (Tinkers gear); flight is Exile Tinkers' wings",
            notes="Gear rule (audit 2026-11-28: powered gear cut). Asks gear for a drill-head and jetpack-module modifier.")
    elif p in AUG:
        row(O, i, "-", "none", "cut", nm, "block", mechanism="datapack", replaced_by="celestech implants (celestech:implant_table)",
            notes="Audit: one implant system, CelesTech's. Augment definitions (oritech:augment/*) removed too.")
    elif p in ENCH:
        row(O, i, "-", "none", "cut", nm, "block", mechanism="datapack", replaced_by="apotheosis via exile:arcana_bench",
            notes="Audit: one enchanting path.")
    elif p in SPAWN:
        row(O, i, "-", "none", "cut", nm, "block", mechanism="datapack", replaced_by="fauna rules (no spawners; Apotheosis spawner module also cut)",
            notes="A mob farm in a box; rule 5.")
    elif p in PIPES:
        rb = "create:fluid_pipe" if "fluid" in p else "create:belt, chutes and funnels"
        row(O, i, "-", "none", "cut", nm, "block", mechanism="datapack", replaced_by=rb,
            notes="Audit: Create carries items and fluids; Oritech keeps only energy cables. Recipes that used these pipes now take a hopper or a copper sheet.")
    elif p in PIPE_TECH:
        row(O, i, "-", "none", "cut", nm, "block", mechanism="datapack", replaced_by="create:fluid_pipe" if "fluid" in p else "create:chute",
            notes="Technical part of a cut pipe.")
    elif p in DRONES:
        row(O, i, "-", "none", "cut", nm, "block", mechanism="datapack", replaced_by="create trains and Aeronautics vehicles",
            notes="Audit: drones cut.")
    elif p == "target_designator":
        row(O, i, 7, "Engineering 46", "hook", nm, "item", skill="engineering", level=46, mechanism="fork",
            replaced_by="nothing once the drone port is gone", notes="Links drone ports; check in the fork whether any kept machine needs it, then cut. Stays craftable until then.")
    elif p in NUKES:
        row(O, i, "-", "none", "cut", nm, "block", mechanism="datapack", replaced_by="createbigcannons (contraption weapons)",
            notes="Map-scale explosives from a crafting grid; Big Cannons are the pack's siege weapons.")
    elif p in FLUXITE:
        row(O, i, 7 if p in ("fluxite", "fluxite_block") else "-", "Act material (fluix, Act 7)" if p in ("fluxite", "fluxite_block") else "none", "merge" if p in ("fluxite", "fluxite_block") else "cut", nm, "item",
            mechanism="datapack", replaced_by="#c:gems/fluix (ae2:fluix_crystal)" if p != "fluxite_block" else "#c:storage_blocks/fluix",
            notes="Materials: Oritech's fluxite merges into AE2's fluix; every Oritech recipe that took fluxite now takes #c:gems/fluix, and fluxite byproducts are dropped.")
    elif p in CUT_SILICON:
        row(O, i, "-", "none", "cut", nm, "item", mechanism="datapack", replaced_by="#c:silicon (AE2 silicon from quartz dust)",
            notes="One silicon recipe: AE2's. Oritech's sand route and silicon-wash chain are removed.")
    elif p in MERGE:
        row(O, i, a, "Act material", "merge", nm, "item", mechanism="datapack", replaced_by=MERGE[p],
            notes="One item per element or alloy (Almost Unified, materials family picks the survivor). Oritech's recipes keep working; their output is unified.")
    elif p in TECH_HIDE:
        row(O, i, 7 if "creative" not in p else 7, "not obtainable", "hide", nm, "block", mechanism="datapack",
            notes="Technical or creative block; never offered.")
    elif p.startswith("resource_node_"):
        if p == "resource_node_emerald":
            row(O, i, "-", "none", "cut", nm, "block", mechanism="datapack", replaced_by="none: emeralds leave the pack (coins)",
                notes="Removed from the rare node list (worldgen override) and its deep drill recipe.")
        elif p == "resource_node_platinum":
            row(O, i, "-", "none", "cut", nm, "block", mechanism="datapack", replaced_by="oritech:endstone_platinum_ore (platinum is End-only, Act 8)",
                notes="Removed from the Overworld rare node list; platinum is Sperrylite in the End.")
        else:
            row(O, i, 8, "Deep drill (Act 8) over a bedrock node", "worldgen", nm, "block", station="oritech:deep_drill_block",
                skill="mining", level=55, mechanism="datapack",
                notes="Audit: the deep drill is Act 7 infinite ore. Node boulders no longer carry free ore blocks (configured features overridden).")
    elif p in ("nickel_ore", "deepslate_nickel_ore"):
        row(O, i, 7, "Mining 46; Act 7 tool tier", "hook", nm, "block", skill="mining", level=46, mechanism="datapack",
            replaced_by="datapacks/exile-ores (world generation places nickel, #7)",
            notes="Oritech's nickel generation stays on until exile-ores places nickel (rule 9); then turn off oritech:ore_nickel.")
    elif p == "deepslate_platinum_ore":
        row(O, i, 8, "Mining 55", "worldgen", nm, "block", skill="mining", level=55, mechanism="datapack",
            notes="Overworld platinum turned off (biome modifier none); only the End's endstone ore spawns. Overworld rare nodes no longer show it.")
    elif p == "endstone_platinum_ore":
        row(O, i, 8, "Mining 55; the outer End", "hook", nm, "block", skill="mining", level=55, mechanism="datapack",
            replaced_by="datapacks/exile-ores (#7)", notes="Platinum (Sperrylite) in the End, Act 8. Oritech's End feature stays until exile-ores places it.")
    elif p in ("deepslate_uranium_ore", "uranium_crystal"):
        row(O, i, 8, "Mining 55; Act 8 tool tier", "hook", nm, "block", skill="mining", level=55, mechanism="datapack",
            replaced_by="datapacks/exile-ores (#7)", notes="Uraninite; Oritech's uranium patches stay until exile-ores places uranium. Use is gated by the reactor (Act 8).")
    elif p == "fuel_generator_block":
        row(O, i, "-", "none", "cut", nm, "block", mechanism="datapack", replaced_by="createdieselgenerators:diesel_engine",
            notes="Wave 2, create-power under R1: Diesel's engine is the one combustion engine (rotation into the Crafts & Additions alternator). Its fuelgen/* recipes go with it.")
    elif p.startswith("still_biofuel"):
        row(O, i, "-", "none", "cut", nm, "fluid", mechanism="datapack", replaced_by="createdieselgenerators:biodiesel",
            notes="Wave 2, create-power: Oritech's centrifuge biofuel line is cut (centrifuge/fluid/biofuel, refinery/biodiesel); biodiesel is Diesel's. Solid biofuel stays (bio generator, biopolymer).")
    elif p.startswith("still_sulfuric_acid"):
        row(O, i, 7, "Made by its Oritech machine", "keep", nm, "fluid", station="oritech:refinery_block", skill="engineering", level=46,
            mechanism="none",
            notes="Wave 3b: the one sulfuric acid. Materials merged chemlib:sulfuric_acid_bucket into this (AU), so merging this way too would make a cycle. The leach takes #c:sulfuric_acid, which holds both.")
    elif p.startswith("still_oil") or p == "still_oil_bucket":
        row(O, i, 7, "Oil springs; pumped with Oritech's pump", "keep", nm, "fluid", station="oritech:pump_block",
            mechanism="none", notes="Crude oil, Act 7: finite wells (materials). Oil springs keep generating.")
    elif p.startswith("still_"):
        row(O, i, a, "Made by its Oritech machine", "keep", nm, "fluid", station="oritech:refinery_block", skill="engineering", level=LV[a], mechanism="none")
    elif p in MACHINE_STATIONS:
        row(O, i, a, f"Engineering {LV[a]}", "gate", nm, "block", station="exile:engineering_bench", skill="engineering", level=LV[a], mechanism="datapack",
            notes="A physical station: its block id is the station for its recipes.")
    elif p == "banana":
        row(O, i, 0, "Jungle leaves (Oritech's loot table)", "keep", nm, "item", skill="farming", level=1, mechanism="none",
            notes="Oritech overrides minecraft:blocks/jungle_leaves to add it: the vanilla family owns that table and must merge it.")
    elif p in ("packed_wheat",):
        row(O, i, 1, "Wheat", "keep", nm, "item", mechanism="none", notes="Biomass input.")
    elif p in ("deep_drill_block",):
        pass
    else:
        kind = "block" if i in ORI["blocks"] else "item"
        if a != 7:
            row(O, i, a, f"Engineering {LV[a]}; Act {a} inputs", "gate", nm, kind, skill="engineering", level=LV[a], mechanism="datapack",
                notes="Act set by its inputs (platinum, uranium, duratium or the flux gate = Act 8; prometheum = Act 9).")

# mechanics and loot
row(O, "mechanic:oritech:deep_drill", 8, "Engineering 55; the deep drill (duratium, overcharged crystal) over a bedrock node", "gate", "Deep drill (infinite ore)", "mechanic",
    station="oritech:deep_drill_block", skill="engineering", level=55, mechanism="datapack",
    notes="Audit gates it to Act 7 at the earliest; its own recipe (duratium, Heisenberg compensator) lands it at Act 8, with Ore Excavation's endless veins (Hardmode). Emerald and Overworld platinum nodes removed. Overlaps Create: Ore Excavation (design call).")
row(O, "mechanic:oritech:ore_chain", 7, "Engineering 46", "hook", "Oritech ore chain (third tier)", "mechanic", mechanism="fork",
    replaced_by="the pack's five steps: crush, wash, roast, reduce, refine",
    notes="Pulverizer = crush, fragment forge = wash, foundry = reduce, centrifuge = refine. Data keeps one recipe per step (dry centrifuge, sheol refining, atomic-forge dusts, Create compat mixing/crushing/washing removed). The fork renames the steps and adds SO2 capture (#8).")
row(O, "mechanic:oritech:reactor", 8, "Engineering 55; uranium (Act 8)", "hook", "Fission reactor and radiation", "mechanic",
    station="oritech:reactor_controller", skill="engineering", level=55, mechanism="fork",
    replaced_by="Exile Core radiation hazard (Tinkers lead lining protects)",
    notes="Ian's ruling (wave 3): Oritech's uranium reactor is the pack's one reactor; New Age's thorium reactor is cut (create-power). Materials: UF6 enrichment, coolant loop, spent fuel to plutonium and waste in lead casks, meltdown kept (safeMode stays false). Radiation needs Core's hazard system.")
row(O, "mechanic:oritech:particle_accelerator_portals", 8, "none", "config", "Accelerator lights portals", "mechanic", mechanism="config",
    notes="Collisions that light Nether and End portals are switched off (speed thresholds set unreachable): the Descent is the only way into the Nether and the stronghold the way to the End.")
row(O, "mechanic:oritech:augments", "-", "none", "cut", "Player augments", "mechanic", mechanism="datapack",
    replaced_by="celestech implants", notes="All 29 oritech:augment/* definitions removed.")
row(O, "mechanic:oritech:enchanting", "-", "none", "cut", "Soul enchanting", "mechanic", mechanism="datapack", replaced_by="apotheosis via exile:arcana_bench")
row(O, "mechanic:oritech:jei_rei", "-", "none", "cut", "JEI and REI plugins", "mechanic", mechanism="none", replaced_by="emi",
    notes="Never loads: neither JEI nor REI ships (#4). The fork may strip the plugins.")
row(O, "mechanic:oritech:units_and_screens", 7, "none", "hook", "FE, RF/t and machine GUIs", "mechanic", mechanism="fork",
    replaced_by="J and W (#35) on in-world screens (#38)", notes="Fork work from #8.")
row(O, "mechanic:oritech:pollution", 7, "none", "hook", "Generators and processors pollute", "mechanic", mechanism="core-hook",
    replaced_by="Exile Core pollution and garbage", notes="Design change 6 of the fork.")
row(O, "mechanic:oritech:netherite_foundry", 7, "none", "hook", "Netherite in the foundry", "mechanic", mechanism="fork",
    replaced_by="the one netherite recipe (4 scrap + 4 gold) in Tinkers' foundry",
    notes="Oritech's foundry made netherite from 1 gold + 1 scrap; removed. The fork adds ingredient counts so the foundry can run 4 + 4.")
for _rid, _nm, _ch, _rb, _nt in [
    ("recipe:oritech:grinder/biobasic", "Biomatter to biomass (grinder)", "cut", "createbiomass:milling/biomass_from_sources", "Wave 3: one biomass route (Create: Biomass, Act 1)."),
    ("recipe:oritech:pulverizer/biobasic", "Biomatter to biomass (pulverizer)", "cut", "createbiomass:milling/biomass_from_sources", "Wave 3."),
    ("recipe:oritech:grinder/hay_block", "Hay to biomass (grinder)", "cut", "createbiomass:milling/biomass_from_sources", "Wave 3."),
    ("recipe:oritech:pulverizer/hay_block", "Hay to biomass (pulverizer)", "cut", "createbiomass:milling/biomass_from_sources", "Wave 3."),
    ("recipe:oritech:pulverizer/recycle/biomass", "Recycling to biomass", "cut", "createbiomass:milling/biomass_from_sources", "Wave 3."),
    ("recipe:oritech:assembler/solidbiofuel", "Solid biofuel in the assembler", "cut", "createbiomass:bio_pellet (Create compactor)", "Wave 3: one solid biofuel."),
    ("recipe:oritech:centrifuge/fluid/biopolymer_bioblock", "Biopolymer from a biomass block", "cut", "recipe:oritech:centrifuge/fluid/biopolymer_biomass", "Wave 3: one biopolymer recipe, from the bio-pellet."),
    ("recipe:oritech:foundry/alloy/biosteel", "Biosteel in the foundry", "cut", "#c:ingots/steel", "Wave 3: one steel."),
    ("recipe:oritech:steamgen/steameng", "Steam engine fuel", "cut", "create:steam_engine", "Wave 3."),
    ("recipe:oritech:uranium_dustblock", "Nine small uranium dusts to one", "cut", "#c:dusts/uranium", "Wave 3: small uranium dust cut."),
]:
    row(O, _rid, "-", "none", _ch, _nm, "recipe", mechanism="datapack", replaced_by=_rb, notes=_nt)
row(O, "recipe:oritech:centrifuge/fluid/biopolymer_biomass", 7, "Engineering 46", "recipe", "Biopolymer from bio-pellets", "recipe",
    station="oritech:centrifuge_block", skill="engineering", level=46, mechanism="datapack",
    notes="Wave 3: takes createbiomass:bio_pellet; the bio generator burns pellets, biomass powder and biopolymer. Biopolymer keeps the weed killer.")
row(O, "recipe:oritech:centrifuge/fluid/clumpacid/*", 7, "Engineering 46", "recipe", "Acid leach", "recipe", station="oritech:centrifuge_block",
    skill="engineering", level=46, mechanism="datapack",
    notes="Wave 3: takes #c:sulfuric_acid (Oritech's acid, the survivor, and ChemLib's, which materials tagged).")
row(O, "recipe:oritech:refinery/oil*", 7, "Engineering 46", "recipe", "Crude oil refining", "recipe", station="oritech:refinery_block",
    skill="engineering", level=46, mechanism="datapack",
    notes="Wave 3b (frameworks): oilbase and oilalt take #c:crude_oil; #c:oil also holds Petrolpark's sunflower cooking oil.")
row(O, "recipe:oritech:crafting/refinerymodule*", 7, "Engineering 46", "recipe", "Refinery module", "recipe", mechanism="datapack",
    notes="Wave 3b: takes create:fluid_tank in place of the cut portable tank.")
row(O, "recipe:oritech:centrifuge/compat/ae2/endericcompound", 7, "Engineering 46", "recipe", "Enderic compound from ender dust", "recipe",
    station="oritech:centrifuge_block", mechanism="datapack", notes="Wave 3 (storage): takes #c:dusts/ender_pearl; AE2's ender dust merges into Garnished's crushed ender pearl.")
row(O, "loot:minecraft:blocks/jungle_leaves", 0, "none", "keep", "Jungle leaves (bananas)", "loot", mechanism="none",
    notes="Oritech replaces vanilla's table; request to vanilla to merge (keep saplings and sticks, add oritech:banana).")

# ---------------- Oritech recipes ----------------
ORI_OFF = set()
CUT_ITEMS = set()
for r in ROWS:
    if r["mod"] == O and r["change"] in ("cut",) and not r["item"].startswith(("mechanic:", "loot:")):
        CUT_ITEMS.add(r["item"])
CUT_ITEMS |= {"oritech:raw_silicon", "oritech:fluxite", "oritech:fluxite_block"}
CUT_ITEMS |= {"oritech:" + k for k in W3}
ORI_EXTRA_OFF = {"oritech:silicon_from_smelting_raw_silicon"}
ORI_OFF_IDS = [
    # by-hand alloys: the one recipe is the foundry (or the materials family's mixing for steel and electrum)
    "crafting/alloy/adamant", "crafting/alloy/electrum", "crafting/alloy/steel", "crafting/alloy/rawsilicon",
    # Create compat: second recipes on Create machines
    *[k.split(":", 1)[1] for k in ORI["recipes"] if k.startswith(("oritech:mixing/compat/create/", "oritech:crushing/compat/create/", "oritech:splashing/compat/create/"))],
    "compat/ae2/charger/fluxite", "laser/compat/ae2/chargedquartz", "laser/fluxite",
    "foundry/alloy/netherite", "foundry/alloy/compat/ironsspellbooks/mithrilscrap",
    # particle collisions that conjure act materials or gear
    "particle/diamond", "particle/echo_shard", "particle/elytra", "particle/heavy_core", "particle/nether_star",
    "particle/netherite", "particle/platinum_dust", "particle/plutonium", "particle/fluxite",
    # second routes in the ore chain
    *[k.split(":", 1)[1] for k in ORI["recipes"] if k.startswith("oritech:atomicforge/dust/")],
    *[k.split(":", 1)[1] for k in ORI["recipes"] if k.startswith("oritech:refinery/rawsheol/") or k.startswith("oritech:refinery/compat/create/rawsheol")],
    *[k.split(":", 1)[1] for k in ORI["recipes"] if re.match(r"oritech:centrifuge/clump/", k) or k in ("oritech:centrifuge/compat/create/clump/zinc", "oritech:centrifuge/compat/clump/crushed_uranium")],
    "atomicforge/duratium", "atomicforge/urandust", "atomicforge/compensatoralt",
    "centrifuge/redstoneuran",
    # silicon: AE2's is the one
    "centrifuge/fluid/siliconwash", "centrifuge/fluid/siliconwashbad", "centrifuge/fluid/siliconwafers", "refinery/siliconwashing",
    # plastic: oil route only (materials: no bio-plastic)
    "centrifuge/fluid/plasticoil", "centrifuge/fluid/plasticoilbetter", "centrifuge/fluid/polymerresin",
    # assembler transmutations of other mods' or vanilla's act materials
    "assembler/blazerod", "assembler/book", "assembler/fireball", "assembler/shroomlight", "assembler/slime",
    # drones
    "crafting/droneport", "crafting/droneportalt",
    # wave 2: raw mithril is cut by magic; the assembler had two recipes
    "grinder/compat/ironsspellbooks/rawmithril", "pulverizer/compat/ironsspellbooks/rawmithril", "crafting/assembleralt",
    # wave 2, create-power (R1): Diesel's engine is the one combustion engine; biodiesel is Diesel's
    "crafting/fuelgen", "centrifuge/fluid/biofuel",  # refinery/biodiesel is back (Ian, 29 Nov): reads #c:biodiesel
    *[k.split(":", 1)[1] for k in ORI["recipes"] if k.startswith("oritech:fuelgen/")],
    # wave 3: the steam engine's fuel, the wheat bale's uses, the second biopolymer route from a block
    "steamgen/steameng", "biogen/packedwheat", "centrifuge/fluid/biopolymer", "centrifuge/fluid/biopolymer_bioblock",
    "uranium_dustblock",
]
for k in ORI_OFF_IDS:
    ORI_OFF.add("oritech:" + k)
for k, r in ORI["recipes"].items():
    if r.get("type") == "oritech:augment_data":
        ORI_OFF.add(k)
    if not loads_here(r):
        continue
    rs = results(r)
    main = rs[:1]
    if any(x in CUT_ITEMS for x in rs if x not in ("oritech:fluxite", "oritech:fluxite_block")) or any(x in ("oritech:fluxite", "oritech:fluxite_block") for x in main):
        ORI_OFF.add(k)
# deep drill emerald/platinum nodes
ORI_OFF |= {"oritech:deepdrill/emerald", "oritech:deepdrill/platinum"} | ORI_EXTRA_OFF

SUBS = {"oritech:fluxite": {"tag": "c:gems/fluix"}, "oritech:fluxite_block": {"tag": "c:storage_blocks/fluix"},
        "oritech:item_pipe": {"item": "minecraft:hopper"}, "oritech:fluid_pipe": {"tag": "c:plates/copper"},
        # #407: any of the four energy wire colours (Ender IO conduit stacks differ only by component)
        "oritech:energy_pipe": {"type": "neoforge:compound", "children": [
            {"type": "neoforge:components", "items": "enderio:conduit", "components": {"enderio:conduit": f"exile_core:{c}_wire"}, "strict": False}
            for c in ("red", "blue", "green", "yellow")]},
        "create:zinc_ingot": {"tag": "c:ingots/zinc"},
        # wave 2: vanilla cuts the crafter, gear cuts vanilla tools
        "minecraft:crafter": {"item": "minecraft:crafting_table"}, "minecraft:iron_sword": {"tag": "c:ingots/steel"},
        "minecraft:iron_axe": {"tag": "c:ingots/steel"}, "minecraft:diamond_pickaxe": {"tag": "c:gems/diamond"},
        # wave 3: one steel, one solid biofuel; storage merged AE2's ender dust into Garnished's crushed ender pearl
        "oritech:biosteel_ingot": {"tag": "c:ingots/steel"}, "oritech:solid_biofuel": {"item": "createbiomass:bio_pellet"},
        "ae2:ender_dust": {"tag": "c:dusts/ender_pearl"},
        # wave 3b: Create's tank is the one fluid store
        "oritech:small_tank_block": {"item": "create:fluid_tank"}}
TAG_SUBS = {"c:fuels/bio": {"item": "createbiomass:biomass_powder"}}
FLUID_SUBS = {"oritech:still_sulfuric_acid": "#c:sulfuric_acid",
              # wave 3b (frameworks): #c:oil also holds Petrolpark's sunflower oil; crude is #c:crude_oil
              "#c:oil": "#c:crude_oil"}

def sub_ings(o):
    if isinstance(o, dict):
        if set(o) <= {"item", "count"} and o.get("item") in SUBS:
            n = dict(SUBS[o["item"]])
            if "count" in o:
                n["count"] = o["count"]
            return n, True
        if set(o) <= {"tag", "count"} and o.get("tag") in TAG_SUBS:
            n = dict(TAG_SUBS[o["tag"]])
            if "count" in o:
                n["count"] = o["count"]
            return n, True
        ch = False
        out = {}
        for k, v in o.items():
            if k in ("result", "results", "fluidOutputs"):
                out[k] = v
                continue
            if k == "fluidInput" and isinstance(v, dict) and v.get("fluid") in FLUID_SUBS:
                out[k] = dict(v, fluid=FLUID_SUBS[v["fluid"]])
                ch = True
                continue
            nv, c = sub_ings(v)
            out[k] = nv
            ch = ch or c
        return out, ch
    if isinstance(o, list):
        ch = False
        out = []
        for v in o:
            nv, c = sub_ings(v)
            out.append(nv)
            ch = ch or c
        return out, ch
    return o, False

ori_rewrites = {}
for k, r in ORI["recipes"].items():
    if k in ORI_OFF or not loads_here(r):
        continue
    nr, ch = sub_ings(r)
    res = nr.get("results")
    if isinstance(res, list) and any(isinstance(x, dict) and x.get("id") == "oritech:fluxite" for x in res):
        nr["results"] = [x for x in res if not (isinstance(x, dict) and x.get("id") == "oritech:fluxite")]
        ch = True
    if ch:
        ori_rewrites[k] = nr
# electrum is gold with silver (materials), not gold with redstone
e = copy.deepcopy(ORI["recipes"]["oritech:foundry/alloy/electrum"])
e["ingredients"] = [{"tag": "c:ingots/gold"}, {"tag": "c:ingots/silver"}]
e["results"] = [{"count": 2, "id": "oritech:electrum_ingot"}]
ori_rewrites["oritech:foundry/alloy/electrum"] = e

for k in sorted(ORI_OFF):
    if k in ORI["recipes"]:
        off(k)
for k, r in sorted(ori_rewrites.items()):
    put(k, r)
ORI_REWRITTEN = sorted(ori_rewrites)

# recipe rows
row(O, "recipe:oritech:augment/*", "-", "none", "cut", "Augment definitions", "recipe", mechanism="datapack", replaced_by="celestech implants")
row(O, "recipe:oritech:mixing/compat/create/*", "-", "none", "cut", "Oritech alloys and gems on Create's mixer", "recipe", mechanism="datapack",
    replaced_by="oritech:foundry_block (one recipe per alloy; Create's mixer alloys belong to the materials family)")
row(O, "recipe:oritech:crushing/compat/create/*", "-", "none", "cut", "Ingots to Oritech dust on Create's crushing wheels", "recipe", mechanism="datapack",
    replaced_by="the materials family's Create crushing")
row(O, "recipe:oritech:splashing/compat/create/*", "-", "none", "cut", "Oritech clumps washed by Create fans", "recipe", mechanism="datapack",
    replaced_by="oritech:centrifuge_block (refine step)")
row(O, "recipe:oritech:crafting/alloy/*", "-", "none", "cut", "Alloys by hand in the grid", "recipe", mechanism="datapack",
    replaced_by="oritech:foundry_block, or the materials family's one steel and electrum recipes")
row(O, "recipe:oritech:foundry/alloy/electrum", 7, "Engineering 46", "recipe", "Electrum in the foundry", "recipe", station="oritech:foundry_block",
    skill="engineering", level=46, mechanism="datapack", notes="Now gold with silver, 1:1 to 2 (materials: electrum is Au with Ag).")
row(O, "recipe:oritech:foundry/alloy/compat/create/brass", 7, "Engineering 46", "recipe", "Brass in the foundry", "recipe", station="oritech:foundry_block",
    mechanism="datapack", notes="Takes #c:ingots/zinc instead of Create's zinc item. Same recipe as Create's mixer, faster.")
row(O, "recipe:oritech:foundry/alloy/energite", 7, "Engineering 46", "recipe", "Energite", "recipe", station="oritech:foundry_block",
    mechanism="datapack", notes="Nickel with fluix (#c:gems/fluix), per the Materials tab.")
row(O, "recipe:oritech:particle/*", 8, "Engineering 55", "recipe", "Particle collisions", "recipe", station="oritech:accelerator_controller",
    skill="engineering", level=55, mechanism="datapack",
    notes="Kept: enderic compound and overcharged crystal (now from fluix). Cut: diamond, echo shard, elytra, heavy core, Nether Star, netherite scrap, platinum and plutonium dust, fluxite: each conjured another act's material.")
row(O, "recipe:oritech:assembler/*", 7, "Engineering 46", "gate", "Assembler recipes", "recipe", station="oritech:assembler_block", skill="engineering", level=46,
    mechanism="datapack", notes="Cut: blaze rod, book, fire charge, shroomlight and slime ball from scraps (transmutation). Kept recipes run the grid's recipe faster.")
row(O, "recipe:oritech:centrifuge/clump/*", "-", "none", "cut", "Dry clump refining", "recipe", mechanism="datapack",
    replaced_by="recipe:oritech:centrifuge/fluid/clump/* (wash) and clumpacid (leach)", notes="One refine step; the dry variant was a third route.")
row(O, "recipe:oritech:fuelgen/*", "-", "none", "cut", "Fuel generator fuels", "recipe", mechanism="datapack",
    replaced_by="createdieselgenerators:diesel_engine", notes="Wave 2 (create-power, R1): the fuel generator is cut.")
row(O, "recipe:oritech:refinery/biodiesel", 7, "Engineering 46", "recipe", "Biodiesel refining", "recipe", station="oritech:refinery_block",
    skill="engineering", level=46, mechanism="datapack",
    notes="The farm's feed into the one refinery (Ian, 29 Nov 2026): reads #c:biodiesel; see the ledger row.")
row(O, "recipe:oritech:centrifuge/fluid/biofuel", "-", "none", "cut", "Biomass to biofuel", "recipe", mechanism="datapack",
    replaced_by="createdieselgenerators:biodiesel", notes="Wave 2 (create-power, R1).")
row(O, "recipe:oritech:refinery/rawsheol/*", "-", "none", "cut", "Raw ore to clumps in sheol fire", "recipe", mechanism="datapack",
    replaced_by="oritech:fragment_forge_block (wash step)")
row(O, "recipe:oritech:atomicforge/dust/*", "-", "none", "cut", "Gems to dust in the atomic forge", "recipe", mechanism="datapack",
    replaced_by="oritech:foundry_block (2 gems to 3 ingots)")
row(O, "recipe:oritech:centrifuge/fluid/plasticoil*", "-", "none", "cut", "Bio-plastic", "recipe", mechanism="datapack",
    replaced_by="recipe:oritech:centrifuge/fluid/naptharesin (oil route; materials: no bio-plastic)")
row(O, "recipe:oritech:fluxite-users", 7, "Engineering 46", "recipe", "Every kept recipe that took fluxite", "recipe", mechanism="datapack",
    notes="Rewritten to #c:gems/fluix; recipes that took Oritech pipes now take a hopper (item pipe) or #c:plates/copper (fluid pipe). " + str(len(ORI_REWRITTEN)) + " files.")

# worldgen
wjson("oritech/neoforge/biome_modifier/ore_platinum.json", {"type": "neoforge:none"})
written["worldgen"] += 1
for name in ("resource_node_common", "resource_node_other", "resource_node_rare"):
    cf = copy.deepcopy(ORI["worldgen"][f"worldgen/oritech:configured_feature/{name}"])
    c = cf["config"]
    c["boulderOres"] = ["minecraft:deepslate"]
    c["nodeOres"] = [n for n in c["nodeOres"] if n not in ("oritech:resource_node_emerald", "oritech:resource_node_platinum")]
    if c.get("overlayBlock") == "oritech:still_fuel_block":
        c["overlayBlock"] = "oritech:still_oil_block"
    wjson(f"oritech/worldgen/configured_feature/{name}.json", cf)
    written["worldgen"] += 1
row(O, "config:worldgen/oritech:ore_platinum", "-", "none", "cut", "Overworld platinum", "config", mechanism="datapack",
    replaced_by="config:worldgen/oritech:ore_platinum_end (platinum is End-only, Act 8)")
row(O, "config:worldgen/oritech:resource_node_*", 8, "Deep drill", "worldgen", "Bedrock resource nodes", "config", mechanism="datapack",
    notes="Boulders are plain deepslate (no loose diamond, gold or emerald ore at Act 0); emerald and platinum nodes removed; the rare node's turbofuel overlay is crude oil.")
row(O, "config:worldgen/oritech:oil_spring*", 7, "Oritech pump", "keep", "Oil springs", "config", mechanism="none", notes="Finite oil wells, Act 7 (materials).")

# =====================================================================================================================
# CELESTECH
# =====================================================================================================================
C = "celestech"
cids = sorted(set(CEL["items"]) | set(CEL["blocks"]))
for k in CEL["lang"]:
    p = k.split(".")
    if p[0] in ("item", "block") and len(p) == 3 and p[1] == C:
        cids.append(f"{C}:{p[2]}")
cids = sorted(set(cids))

C_CUT = {
    # one ore chain, one power network, Create for items and fluids
    "copper_cable": "enderio:conduit (an energy wire)", "steel_cable": "enderio:conduit (an energy wire)",  # #407 "solar_alloy_cable": "oritech:superconductor",
    "superconductor_cable": "oritech:superconductor",
    "iron_item_tube": "create:belt, chutes and funnels", "steel_item_tube": "create:belt, chutes and funnels",
    "solar_alloy_item_tube": "create:belt, chutes and funnels", "iridium_item_tube": "create:belt, chutes and funnels",
    "junction_sorter": "create:smart_chute and filters",
    "charger": "oritech:charger_block", "thermoelectric_generator": "oritech:basic_generator_block",
    "solar_panel": "oritech:big_solar_panel_block", "energy_bank": "oritech:large_storage_block",
    "kinetic_transducer": "createaddition alternator and electric motor (the rotation-FE bridge)",
    "advanced_kinetic_transducer": "createaddition alternator and electric motor (the rotation-FE bridge)",
    "water_pump": "create:mechanical_pump", "emerald_dust": "none: emeralds leave the pack (coins)",
    "coal_dust": "#c:dusts/coal", "copper_dust": "#c:dusts/copper (ChemLib)", "iron_dust": "#c:dusts/iron (ChemLib)",
    "gold_dust": "#c:dusts/gold (ChemLib)", "diamond_dust": "#c:dusts/diamond", "lapis_dust": "#c:dusts/lapis",
    "quartz_dust": "#c:dusts/quartz", "netherite_scrap_dust": "#c:dusts/netherite_scrap",
    "steel_ingot": "#c:ingots/steel", "steel_plate": "#c:plates/steel", "nickel_ingot": "#c:ingots/nickel (ChemLib)",
    "nickel_dust": "#c:dusts/nickel (ChemLib)", "nickel_plate": "#c:plates/nickel", "silicon": "#c:silicon (AE2)",
    "pentlandite": "#c:raw_materials/nickel (oritech:raw_nickel)", "pentlandite_ore": "oritech:nickel_ore",
    "deepslate_pentlandite_ore": "oritech:deepslate_nickel_ore",
    # wave 3 folds: crafting-table parts used once, by another crafting-table recipe
    "security_chip": "celestech:chip_bank (folded: its recipe takes the basic circuit directly)",
    "security_core": "celestech:security_console (folded: its recipe takes the basic circuit directly)",
}
C_MERGE = {"steel_ingot", "steel_plate", "nickel_ingot", "nickel_dust", "nickel_plate", "silicon", "pentlandite",
           "coal_dust", "copper_dust", "iron_dust", "gold_dust", "diamond_dust", "lapis_dust", "quartz_dust", "netherite_scrap_dust",
           "titanium_ingot", "titanium_plate", "lithium_ingot", "lithium_dust"}
C_HOOK_PIPES = ["iron_pipe", "steel_pipe", "insulated_pipe", "solar_alloy_pipe", "iridium_pipe", "iron_gas_pipe", "steel_gas_pipe",
                "solar_alloy_gas_pipe", "iridium_gas_pipe"] + [f"fluid_tank_{n}" for n in range(1, 6)] + [f"gas_tank_{n}" for n in range(1, 6)]
STAT_CHIPS = ["cadence", "capacity", "efficiency", "speed", "yield", "stability", "slow_burn", "rapid_repair", "recycling",
              "hold", "fleet", "throughput"]
ACT9_C = ["stellar", "nebula", "materia_estelar", "nucleo_nebulosa", "star_", "dark_matter", "neutronium", "degenerate",
          "exotic", "gravit", "kilonova", "quasar", "quantum", "singularity", "supernova", "penrose", "dwarf_reactor", "giant_crucible",
          "neutron_stabilizer", "matter_", "plasma", "flare", "condensed", "containment_cell", "stardust", "starlight", "presolar",
          "core_iron", "pulsing", "iridium", "solar_alloy", "technetium", "moissanite", "superconductor", "forge_core", "foundry_core",
          "compressed_matter", "tableta_estelar", "machine_structure_3", "machine_structure_4", "machine_structure_5",
          "implant_table_2", "implant_table_3", "implant_table_4", "implant_table_5", "hyperadvanced", "advanced_neural",
          "combat_drone", "drone_hangar", "surveillance", "detection_array", "security", "celda_contencion", "implante_"]

row(C, "celestech:*", 8, "Engineering 55; platinum (Act 8) in the structure assembler and entry machines", "gate", kind="item",
    station="exile:engineering_bench", skill="engineering", level=55, mechanism="datapack",
    notes="CelesTech is the space tier (Acts 8-9). Its entry recipes needed only iron and steel (Act 4); the structure assembler, structure loader, arc furnace, pulverizer, rolling mill, PEM electrolyzer, implant table and neural visor now take #c:ingots/platinum.")
for i in cids:
    p = i.split(":", 1)[1]
    nm = name_of(CEL, i)
    a = 9 if any(t in p for t in ACT9_C) else 8
    if p == "wrench":
        row(C, i, 8, "Act tool", "merge", nm, "item", mechanism="datapack", replaced_by="create:wrench",
            notes="Wave 3 (create-core's request): one wrench. The content index shows no job Create's can't do (no recipe uses it, no tag, no tooltip); its recipe is off. Hook 14: if the fork finds CelesTech code that reads its own wrench, make it accept #c:tools/wrench.")
    elif p == "iridium_plate":
        row(C, i, 9, "Engineering 65; star matter (the stellar tier)", "keep", nm, "item", skill="engineering", level=65, mechanism="none",
            notes="Wave 3, kept: a different job. It is rolled from CelesTech's iridium alloy, not the element; ChemLib's iridium plate is the element. It should leave #c:plates/iridium (request to materials).")
    elif p == "superconductor":
        row(C, i, 9, "Engineering 65; star matter (the stellar tier)", "keep", nm, "item", skill="engineering", level=65, mechanism="none",
            notes="Wave 3, kept: a crafting part of the stellar tier; oritech:superconductor is an energy cable block.")
    elif p == "foundry_core":
        row(C, i, 9, "Engineering 65; star matter (the stellar tier)", "keep", nm, "block", skill="engineering", level=65, mechanism="none",
            notes="Wave 3, kept: the stellar foundry's core (stellar alloys, Act 9); Oritech's foundry reduces ores and alloys Act 7 metals.")
    elif p in C_CUT and p not in C_MERGE:
        row(C, i, "-", "none", "cut", nm, "block" if i in CEL["blocks"] else "item", mechanism="datapack", replaced_by=C_CUT[p],
            notes={"kinetic_transducer": "Crafts and Additions is the one rotation-FE bridge.", "advanced_kinetic_transducer": "Crafts and Additions is the one rotation-FE bridge."}.get(p,
                   "One-mod rule: the job is already done by " + C_CUT[p] + "."))
    elif p in C_MERGE:
        rb = C_CUT.get(p) or {"titanium_ingot": "#c:ingots/titanium (ChemLib)", "titanium_plate": "#c:plates/titanium",
                              "lithium_ingot": "#c:ingots/lithium (ChemLib)", "lithium_dust": "#c:dusts/lithium (ChemLib)"}[p]
        row(C, i, 8 if p not in ("coal_dust",) else 8, "Act material", "merge", nm, "item", mechanism="datapack", replaced_by=rb,
            notes="One item per element or alloy (Almost Unified). CelesTech 0.1.10's own c: tags name stale Spanish ids, so materials must tag these items.")
    elif p in C_HOOK_PIPES:
        rb = "create:fluid_pipe" if "pipe" in p else "create:fluid_tank"
        row(C, i, 8 if p in ("iron_pipe", "steel_pipe", "insulated_pipe", "fluid_tank_1", "gas_tank_1", "iron_gas_pipe", "steel_gas_pipe") else 9,
            "Engineering 55", "hook", nm, "block", skill="engineering", level=55, mechanism="fork", replaced_by=rb,
            notes="Gases are fluids in sealed vessels carried by Create (materials). Stays until the fork checks CelesTech's gases are fluid stacks Create can move, and its recipes stop asking for these pipes; tank tiers II-V are stat tiers (rule 2).")
    elif p.startswith("creative_") or p in ("machine_part", "machine_volume", "celda_contencion_llena", "fantasma"):
        row(C, i, 8, "not obtainable", "hide", nm, "block", mechanism="datapack", notes="Creative or technical.")
    elif p == "holotablet":
        row(C, i, 8, "not offered", "hide", nm, "item", mechanism="config", replaced_by="the Ledger (Exile Core)",
            notes="Guide books are hidden (rule 4); no longer handed out on first join.")
    elif p.endswith("_spawn_egg"):
        row(C, i, 9, "not obtainable", "hide", nm, "item", mechanism="datapack")
    elif any(p.startswith(s) and p.endswith(("_2", "_3")) for s in [c + "_chip" for c in STAT_CHIPS]):
        row(C, i, 9, "Engineering 65", "hook", nm, "item", skill="engineering", level=65, mechanism="fork",
            replaced_by="the tier I chip, upgraded in place (or Oritech-style addon blocks)",
            notes="Machine upgrade tiers II-III add numbers only (rule 2). Playable until the fork merges them.")
    elif p in ("ilmenite_ore", "deepslate_ilmenite_ore", "ilmenite"):
        row(C, i, 8, "Act material", "merge", nm, "block" if p != "ilmenite" else "item", mechanism="datapack",
            replaced_by={"ilmenite_ore": "rocketnautics:titanium_ore", "deepslate_ilmenite_ore": "rocketnautics:deepslate_titanium_ore", "ilmenite": "rocketnautics:raw_titanium"}[p],
            notes="Wave 2: materials' canonical table makes Cosmonautics' titanium ore and raw titanium the survivors (AU). CelesTech's ilmenite placement is off (menas_acto1 none).")
    elif p in ("spodumene_ore", "deepslate_spodumene_ore"):
        row(C, i, 8, "Mining 55", "hook", nm, "block", skill="mining", level=55, mechanism="datapack",
            replaced_by="datapacks/exile-ores (#7)", notes="Lithium (spodumene) for batteries and tritium. Stays until exile-ores places it.")
    elif p in ("ilmenite_dust", "spodumene", "lithium_ingot"):
        row(C, i, 8, "Mining 55", "keep", nm, "item", mechanism="none")
    elif p.startswith("implante_"):
        tier = p.rsplit("_", 1)[-1]
        base = p[len("implante_"):-2]
        if base == "bolsillo_implantado":
            row(C, i, "-", "none", "cut", "Implanted pocket " + tier, "item", mechanism="datapack",
                replaced_by="sophisticatedbackpacks (the inventory-growth path)", notes="Inventory growth is done one way.")
        elif base == "aprendizaje":
            row(C, i, 9, "Engineering 65", "hook", "Learning implant " + tier, "item", skill="engineering", level=65, mechanism="fork",
                replaced_by="Exile Core skill XP (no vanilla XP)", notes="Boosts vanilla XP, which the pack removes; the fork points it at Exile Core skill XP.")
        elif tier == "1":
            row(C, i, 9, "Engineering 65; the implant table and stellar parts", "hook", "Implant: " + base.replace("_", " "), "item",
                station="celestech:implant_table", skill="engineering", level=65, mechanism="fork",
                replaced_by="Exile Core stats and body parts",
                notes="The one implant system. Fork: write Exile Core stats, sit in a body part, weaken with a hurt limb. Tier I needs iridium, stellar diamond and plasma conduit, so implants open at Act 9 (design call).")
        else:
            row(C, i, 9, "Engineering 65", "hook", "Implant: " + base.replace("_", " ") + " " + tier, "item",
                station="celestech:implant_table", skill="engineering", level=65, mechanism="fork",
                replaced_by="the tier I implant, upgraded in place", notes="Tiers II-III are numbers (rule 2); the fork merges them into one upgradable implant.")
    elif p == "stellar_cannon":
        row(C, i, 9, "Engineering 65; the star radar and a star tablet", "hook", nm, "block", station="celestech:structure_assembler",
            skill="engineering", level=65, mechanism="fork", replaced_by="the pack's Stellar Cannon (one cannon)",
            notes="Design call: CelesTech's cannon is the base of the Stellar Cannon; the fork adds firing the four keys (Act 10).")
    elif p in ("rocket_shipyard", "launch_platform", "rocket_part", "avionics_module", "cargo_bay_module", "propulsion_module",
               "tank_module", "bay_module", "mission_tablet", "tableta_mision_cargada", "minor_body_tracking_module",
               "minor_body_tracking_chip", "tracking_antenna", "telemetry_cartridge", "telemetry_chip_1", "prospecting_chip",
               "targeted_prospecting_chip", "carbonaceous_chondrite", "assisted_return_chip"):
        row(C, i, 8, "Engineering 55; titanium plates", "gate", nm, "block" if i in CEL["blocks"] else "item",
            station="celestech:rocket_shipyard", skill="engineering", level=55, mechanism="datapack",
            notes="Uncrewed asteroid-mining rockets (Act 8). Their returns are code-side: hook for asteroid loot tables (only what maps don't drop).")
    else:
        kind = "block" if i in CEL["blocks"] else "item"
        if a == 9:
            row(C, i, 9, "Engineering 65; star matter (the stellar tier)", "gate", nm, kind, skill="engineering", level=65, mechanism="datapack")
for (it, nm, act, ch, gate, rb, notes, sk) in [
    ("mob:celestech:combat_drone", "Combat drone", 9, "keep", "Summoning 65; the drone hangar", "", "A sentry you build and command: Summoning, only while commanded.", "summoning"),
    ("mob:celestech:drone_bolt", "Drone bolt", 9, "keep", "Fired by drones", "", "Projectile.", ""),
    ("mob:celestech:stellar_alien", "Stellar alien", 9, "hook", "Arrives with star matter", "Exile Core level band 75-85", "Where it spawns is code-side; its level band and drops must match Act 9.", ""),
    ("mechanic:celestech:star_power", "Star power", 9, "keep", "Star radar, cannon and star generators", "", "The pack's fusion (materials). Stars wear out (vidaAstros stays true).", "engineering"),
    ("mechanic:celestech:asteroid_mining", "Asteroid mining missions", 8, "hook", "Rocket shipyard and launch platform", "asteroid loot tables in the fork", "Returns only what maps don't drop; the Act 8 source of End and asteroid ores.", "engineering"),
    ("mechanic:celestech:implants", "Implants", 9, "hook", "Implant table, surgery chair", "Exile Core stats, body parts, Curios slots", "The one implant system (audit).", "engineering"),
    ("mechanic:celestech:ore_processing", "CelesTech ore processing", 8, "cut", "none", "the Oritech and Create ore chain", "Pulverizer, foundry, arc furnace and rolling mill recipes that crushed ores, smelted dusts or made steel, nickel, silicon or plates are removed; the machines keep their stellar recipes.", ""),
    ("mechanic:celestech:multiblock_costs", "Hologram multiblocks", 8, "hook", "Structure assembler (now platinum)", "Act-material build costs", "What each multiblock consumes is in code: the fork checks the costs use Act 8-9 materials.", "engineering"),
    ("mechanic:celestech:tags", "CelesTech c: tags", 8, "hook", "none", "materials family tags", "0.1.10's tag files name old Spanish ids (lingote_niquel, mena_ilmenita): every celestech c: tag is empty in game.", ""),
]:
    row(C, it, act, gate, ch, nm, it.split(":")[0], skill=sk, level=LV.get(act, "") if sk else "", mechanism="fork" if ch == "hook" else "datapack" if ch == "cut" else "none",
        replaced_by=rb, notes=notes)

# CelesTech recipes
C_OFF = set()
for k, r in CEL["recipes"].items():
    t = r.get("type", "")
    p = k.split(":", 1)[1]
    res = results(r)
    if any(x.split(":", 1)[-1] in C_CUT and x.split(":", 1)[-1] not in C_MERGE for x in res if x.startswith("celestech:")) or \
       any(x in ("celestech:" + y for y in C_CUT if y not in C_MERGE) for x in res):
        C_OFF.add(k)
    if t == "celestech:resonant_pulverizer" and not p.startswith(("triturador/escoria", "triturador/polvo_estelar")):
        C_OFF.add(k)   # ore crushing: the Oritech and Create chain owns it (ilmenite and spodumene included: hook for the materials family)
    if t in ("minecraft:smelting", "minecraft:blasting") and p.startswith("polvos/"):
        C_OFF.add(k)
    if p in ("fundicion/lingote_acero", "horno_arco/lingote_acero", "fundicion/lingote_niquel", "horno_arco/lingote_niquel",
             "horno_arco/silicio", "fundicion/lingote_invar", "fundicion/vidrio_contencion", "fundicion/lingote_litio",
             "compresor/placa_acero", "compresor/placa_niquel", "compresor/placa_titanio"):
        C_OFF.add(k)
    if any("implante_bolsillo_implantado" in x for x in res):
        C_OFF.add(k)
# wave 3: the structure assembler had two recipes (crafting table and fabricator); the crafting one is the bootstrap
C_OFF.add("celestech:fabricador/ensamblador_estructuras")
C_OFF.add("celestech:mesa/llave_inglesa")   # wave 3: celestech:wrench merges into create:wrench
# keep ilmenite and spodumene to dust: they have no other crusher yet (rule 9)
for keep in ("celestech:triturador/polvo_ilmenita", "celestech:triturador/polvo_ilmenita_de_mena", "celestech:triturador/polvo_litio",
             "celestech:triturador/polvo_litio_de_mena"):
    C_OFF.discard(keep)
for k in sorted(C_OFF):
    off(k)
row(C, "recipe:celestech:triturador/*", 8, "Engineering 55", "recipe", "Resonant pulverizer", "recipe", station="celestech:resonant_pulverizer",
    skill="engineering", level=55, mechanism="datapack",
    notes="Ore and vanilla crushing removed (the one chain); kept: stellar slag, starlight crystal and presolar grain to stardust, and ilmenite and spodumene to dust until the materials family gives them a Create step.")
row(C, "recipe:celestech:polvos/*", "-", "none", "cut", "Dust smelting", "recipe", mechanism="datapack", replaced_by="the materials family's dust smelting")

# gate the entry recipes with platinum (Act 8)
def add_platinum(rid):
    r = copy.deepcopy(CEL["recipes"][rid])
    if r["type"] == "minecraft:crafting_shaped":
        keys = r["key"]
        # swap the iron or steel key for platinum
        for k, v in keys.items():
            if v in ({"tag": "c:ingots/iron"}, {"tag": "c:ingots/steel"}, {"item": "minecraft:iron_block"}, {"item": "minecraft:copper_ingot"},
                     {"tag": "c:ingots/copper"}, {"item": "minecraft:leather"}, {"tag": "c:plates/steel"}):
                keys[k] = {"tag": "c:ingots/platinum"}
                break
        else:
            raise SystemExit("no key to swap in " + rid)
        for k, v in list(keys.items()):
            if v.get("item") in ("celestech:security_chip", "celestech:security_core"):
                keys[k] = {"item": "celestech:basic_circuit"}
    put(rid, r)
for rid in ("celestech:mesa/ensamblador_fabricador", "celestech:mesa/nucleo_cargador_estructuras", "celestech:mesa/horno_arco",
            "celestech:mesa/triturador", "celestech:mesa/compresor", "celestech:mesa/electrolizador", "celestech:mesa/mesa_implantes",
            "celestech:gafas_estelares", "celestech:mesa/clasificador_cruce" if False else "celestech:mesa/antena_rastreo",
            "celestech:mesa/banco_chips"):
    if rid in CEL["recipes"]:
        add_platinum(rid)
# wave 3b (frameworks): CelesTech's hydrogen merges into ChemLib's. The electrolyzer makes it and the condensers burn it,
# all in recipes, so both sides move together; so does its oxygen. Helium, argon and nitrogen come from CelesTech code (hook 6).
GAS_MERGE = {"celestech:hydrogen": "chemlib:hydrogen", "celestech:oxygen": "chemlib:oxygen"}
def _gas(o):
    if isinstance(o, dict):
        return {k: (GAS_MERGE.get(v, v) if k in ("fluid", "id") and isinstance(v, str) else _gas(v)) for k, v in o.items()}
    if isinstance(o, list):
        return [_gas(v) for v in o]
    return o
for k, r in sorted(CEL["recipes"].items()):
    if k in C_OFF:
        continue
    seg = {x: r.get(x) for x in ("fluidos_entrada", "fluidos_salida") if x in r}
    if seg and _gas(seg) != seg:
        nr = copy.deepcopy(r)
        nr.update(_gas(seg))
        put(k, nr)
row(C, "fluid:celestech:hydrogen", 8, "Engineering 55; the PEM electrolyzer", "merge", "Hydrogen", "fluid", mechanism="datapack",
    replaced_by="chemlib:hydrogen", notes="Wave 3b (frameworks): one hydrogen, ChemLib's. The electrolyzer makes ChemLib's and the star-core condensers take it.")
row(C, "fluid:celestech:oxygen", 8, "Engineering 55; the PEM electrolyzer", "merge", "Oxygen", "fluid", mechanism="datapack",
    replaced_by="chemlib:oxygen", notes="Wave 3b: the electrolyzer makes ChemLib's oxygen; no CelesTech recipe takes oxygen.")
for _g, _a in (("helium", 9), ("argon", 8), ("nitrogen", 8)):
    row(C, "fluid:celestech:" + _g, _a, "CelesTech machines (code)", "hook", _g.title(), "fluid", mechanism="fork",
        replaced_by="chemlib:" + _g, notes="Wave 3b: merges into ChemLib's once the fork makes CelesTech's code-made gases ChemLib's and its recipes accept #c:" + _g + " (hook 6). The fluid tag already holds both.")
_sc = copy.deepcopy(CEL["recipes"]["celestech:mesa/consola_seguridad"])
_sc["key"]["N"] = {"item": "celestech:basic_circuit"}
put("celestech:mesa/consola_seguridad", _sc)
row(C, "recipe:celestech:fabricador/ensamblador_estructuras", "-", "none", "cut", "Structure assembler in the fabricator", "recipe",
    mechanism="datapack", replaced_by="recipe:celestech:mesa/ensamblador_fabricador",
    notes="Wave 3: one recipe per item; the crafting-table recipe (with platinum) is the bootstrap.")
row(C, "recipe:celestech:mesa/*", 8, "Engineering 55; platinum", "gate", "CelesTech entry recipes", "recipe", mechanism="datapack",
    notes="Structure assembler, structure loader, arc furnace, resonant pulverizer, rolling mill, PEM electrolyzer, implant table, tracking antenna, chip bank and neural visor each take a platinum ingot in place of one iron, steel or copper input.")

# =====================================================================================================================
# CREATING SPACE (cut: one space spine is Cosmonautics + CelesTech)
# =====================================================================================================================
S = "creatingspace"
sids = sorted(set(CS["items"]) | set(CS["blocks"]))
row(S, "creatingspace:*", "-", "none", "cut", "Creating Space (all content)", "item", mechanism="datapack",
    replaced_by="rocketnautics (crewed rockets, orbit and the Moon) and celestech (space tier)",
    notes="Design call: one space spine. Its rockets are a second vehicle system beside Aeronautics, its Moon duplicates Cosmonautics', Mars and Venus have no act, spacesuits are gear, its alloys (monel, inconel, hastelloy, copronickel, reinforced copper) have no Tinkers rows. Recommend dropping the jar; until then every recipe, loot table and its Overworld nickel ore are off.")
SPEC = {
    "creatingspace:nickel_ore": "oritech:nickel_ore", "creatingspace:deepslate_nickel_ore": "oritech:deepslate_nickel_ore",
    "creatingspace:nickel_ingot": "#c:ingots/nickel", "creatingspace:raw_nickel": "#c:raw_materials/nickel",
    "creatingspace:cobalt_ingot": "#c:ingots/cobalt (Tinkers, Act 5)", "creatingspace:raw_cobalt": "#c:raw_materials/cobalt",
    "creatingspace:aluminum_ingot": "#c:ingots/aluminum (TFMG/ChemLib)", "creatingspace:raw_aluminum": "#c:raw_materials/aluminum",
    "creatingspace:basic_spacesuit_helmet": "celestech:implante_sellado_hermetico_1 (vacuum) and Tinkers armor",
    "creatingspace:advanced_spacesuit_helmet": "celestech:implante_sellado_hermetico_1 (vacuum) and Tinkers armor",
    "creatingspace:copper_oxygen_backtank": "celestech:implante_pulmones_1", "creatingspace:netherite_oxygen_backtank": "celestech:implante_pulmones_1",
    "creatingspace:rocket_engine": "rocketnautics:rocket_thruster", "creatingspace:small_rocket_engine": "rocketnautics:rocket_thruster",
    "creatingspace:big_rocket_engine": "rocketnautics:booster_thruster", "creatingspace:rocket_controls": "aeronautics ship controls",
    "creatingspace:oxygen_sealer": "Exile Core room scanner (sealed rooms)", "creatingspace:room_pressuriser": "Exile Core room scanner (sealed rooms)",
    "creatingspace:air_liquefier": "celestech:cryogenizer", "creatingspace:mechanical_electrolyzer": "celestech:pem_electrolyzer",
    "creatingspace:space_food": "the food family's Act 9 rations",
}
for i, rb in SPEC.items():
    row(S, i, "-", "none", "cut", name_of(CS, i), "item", mechanism="datapack", replaced_by=rb)
for it, nm, kind in [("dimension:creatingspace:moon", "Creating Space Moon", "dimension"), ("dimension:creatingspace:mars", "Mars", "dimension"),
                     ("dimension:creatingspace:venus", "Venus", "dimension"), ("dimension:creatingspace:earth_orbit", "Orbits (space biome)", "dimension"),
                     ("structure:creatingspace:moon/abandoned_outpost", "Abandoned outpost", "structure"),
                     ("structure:creatingspace:moon/crashed_rocket", "Crashed rocket", "structure"),
                     ("structure:creatingspace:moon/crashed_ship", "Crashed ship", "structure"),
                     ("structure:creatingspace:mars/underground_outpost_1", "Underground Mars outpost", "structure"),
                     ("loot:creatingspace:chests/*", "Moon and Mars chests", "loot"),
                     ("mob:creatingspace:rocket_contraption", "Rocket contraption", "mob"),
                     ("mechanic:creatingspace:oxygen_rooms", "Oxygen rooms", "mechanic")]:
    row(S, it, "-", "none", "cut", nm, kind, mechanism="datapack",
        replaced_by={"dimension": "dimension:rocketnautics moon and orbit", "structure": "Act 9 Moon structures from world generation (request)",
                     "loot": "empty (unreachable)", "mob": "rocketnautics thrusters on Aeronautics ships", "mechanic": "Exile Core room scanner, CelesTech hermetic seal"}[kind],
        notes="Unreachable without its rockets (recipes removed); the dimension ids are unverified (not in the content index).")
for k in sorted(CS["recipes"]):
    off(k)
for k in sorted(CS["loot_tables"]):
    if "/chests/" in k or k.split(":", 1)[1].startswith("chests/"):
        wjson(f"creatingspace/loot_table/{k.split(':', 1)[1]}.json", {"type": "minecraft:chest", "pools": []})
        written["loot"] += 1
# CelesTech's pentlandite shares a biome modifier with spodumene (menas_tier1), so its placement is emptied instead:
# a placed feature with count 0 (pointed at a vanilla feature so the data pack checker resolves it).
wjson("celestech/worldgen/placed_feature/mena_pentlandita.json", {"feature": "minecraft:ore_iron", "placement": [{"type": "minecraft:count", "count": 0}]})
written["worldgen"] += 1
wjson("creatingspace/neoforge/biome_modifier/add_nickel_overworld_ore.json", {"type": "neoforge:none"})
written["worldgen"] += 1

# =====================================================================================================================
# COSMONAUTICS (rocketnautics): owns crewed rockets, orbit and the Moon
# =====================================================================================================================
R = "rocketnautics"
rids_ = sorted(set(COS["items"]) | set(COS["blocks"]))
row(R, "rocketnautics:*", 9, "Engineering 65; titanium (CelesTech, Act 8) and titanium alloy", "gate", "Cosmonautics", "item",
    station="create:mechanical_crafter", skill="engineering", level=65, mechanism="datapack",
    notes="Design call: Cosmonautics owns crewed rockets (thrusters on Aeronautics ships, the pack's one vehicle family) and the space it reaches (orbit and the Moon), Act 9.")
row(R, "rocketnautics:lunar_*", 9, "Found on the Moon", "keep", "Lunar blocks", "block", skill="construction", level=65, mechanism="none",
    notes="Moon stone set; stonecutter and Create recipes kept.")
for p, ch, rb, notes in [
    ("jetpack", "cut", "Exile Tinkers wings (flight); create_jetpack is the vehicles family's", "Gear rule."),
    ("copper_leg_thrusters", "cut", "Exile Tinkers wings", "Gear rule."),
    ("copper_anchor_boots", "hook", "a Tinkers boots modifier (magnetic anchor), gear family", "Keeps you on a ship in zero g: stays until the modifier exists (rule 9)."),
    ("space_helmet", "hook", "celestech:implante_sellado_hermetico_1 (hermetic seal), via the fork", "The one way to breathe in vacuum is CelesTech's hermetic seal; stays until Cosmonautics' vacuum check accepts it (rule 9)."),
    ("titanium_ore", "hook", "datapacks/exile-ores (#7)", "The one titanium ore (materials' canonical table); Act 8, Mining 55. Cosmonautics' own Overworld feature stays until exile-ores places it."),
    ("deepslate_titanium_ore", "hook", "datapacks/exile-ores (#7)", "As titanium_ore."),
    ("raw_titanium", "keep", "", "Ilmenite (FeTiO3): crushed to ilmenite dust (Create crushing or CelesTech's pulverizer), reduced under argon in the arc furnace. Not smelted."),
    ("raw_titanium_block", "keep", "", "Storage of raw titanium."),
    ("crushed_raw_titanium", "cut", "celestech:ilmenite_dust", ""),
    ("titanium_ingot", "merge", "#c:ingots/titanium (ChemLib)", "One titanium item."),
    ("titanium_nugget", "merge", "#c:nuggets/titanium (ChemLib)", ""), ("titanium_block", "merge", "#c:storage_blocks/titanium (ChemLib)", ""),
    ("titanium_sheet", "merge", "#c:plates/titanium (ChemLib)", "Create's press makes it from #c:ingots/titanium."),
    ("creative_thruster", "hide", "", "Creative."),
]:
    i = f"{R}:{p}"
    _a = 8 if p in ("titanium_ore", "deepslate_titanium_ore", "raw_titanium", "raw_titanium_block") else 9
    row(R, i, "-" if ch == "cut" else _a, "none" if ch == "cut" else ("Mining 55; Act 8 tool tier" if _a == 8 else "Engineering 65"), ch, name_of(COS, i), "item",
        mechanism="fork" if ch == "hook" else "datapack", replaced_by=rb, notes=notes)
for p in ("titanium_alloy", "titanium_alloy_nugget", "titanium_alloy_block", "titanium_alloy_sheet", "titanium_casing"):
    row(R, f"{R}:{p}", 9, "Create mixer, heated: 3 titanium with netherite scrap", "keep", name_of(COS, f"{R}:{p}"), "item",
        station="create:mechanical_mixer", skill="engineering", level=65, mechanism="none",
        notes="Rocket hull alloy, Act 9 space metal. Needs a Tinkers row from the gear family (materials rule 4) or stays parts-only.")
row(R, "rocketnautics:music_disc_space", 9, "Not yet placed", "hook", "Music disc (space)", "item", mechanism="datapack",
    replaced_by="Act 9 Moon loot (world generation)", notes="Has no source; belongs in Moon structure loot.")
for it, nm, kind, ch, rb, notes in [
    ("dimension:rocketnautics:space", "Orbit", "dimension", "keep", "", "Reached by flying a Cosmonautics rocket up; dimensional_sable carries the ship. Id unverified."),
    ("dimension:rocketnautics:moon", "The Moon", "dimension", "hook", "Act 9 ores and structures from world generation",
     "Seven lunar biomes but no ores, structures or loot: world generation must add the Act 9 space metals and the second-wave hangars' Moon pieces. Id unverified."),
    ("mechanic:rocketnautics:rockets", "Crewed rockets", "mechanic", "gate", "", "Thrusters, separators and RCS on an Aeronautics ship; rocket fuel and oxidizer are fluids in Create tanks."),
    ("mechanic:rocketnautics:vacuum", "Breathing in vacuum", "mechanic", "hook", "celestech hermetic seal implant", "One way to breathe in space (design call)."),
    ("config:worldgen/rocketnautics:titanium_ore", "Overworld titanium ore", "config", "hook", "datapacks/exile-ores (#7)", "Kept on (wave 2: Cosmonautics' ore is the titanium ore) until exile-ores places it; CelesTech's ilmenite placement is off instead."),
]:
    row(R, it, 9 if ch != "cut" else "-", "Engineering 65" if ch != "cut" else "none", ch, nm, kind, mechanism="fork" if ch == "hook" else "datapack" if ch == "cut" else "none",
        replaced_by=rb, notes=notes)
R_OFF = {"rocketnautics:" + p for p in [
    "blasting/titanium_ingot_from_crushed", "blasting/titanium_ingot_from_ore", "blasting/titanium_ingot_from_raw_ore",
    "smelting/titanium_ingot_from_crushed", "smelting/titanium_ingot_from_ore", "smelting/titanium_ingot_from_raw_ore",
    "crushing/deepslate_titanium_ore", "crushing/titanium_ore", "crushing/raw_titanium", "crushing/raw_titanium_block",
    "splashing/crushed_raw_titanium", "crafting/equipment/jetpack", "crafting/equipment/copper_leg_thrusters"]}
for k in sorted(R_OFF):
    if k in COS["recipes"]:
        off(k)
# wave 2: Cosmonautics' titanium ore generates; CelesTech's ilmenite does not
wjson("celestech/neoforge/biome_modifier/menas_acto1.json", {"type": "neoforge:none"})
written["worldgen"] += 1
# Create crush steps for titanium and lithium ore (materials request): the Create tier of the one chain lands on the dust
put("celestech:crushing/raw_titanium", {"type": "create:crushing", "ingredients": [{"tag": "c:raw_materials/titanium"}],
    "processing_time": 250, "results": [{"id": "celestech:ilmenite_dust"}, {"id": "celestech:ilmenite_dust", "chance": 0.5}]})
put("celestech:crushing/spodumene", {"type": "create:crushing", "ingredients": [{"item": "celestech:spodumene"}],
    "processing_time": 250, "results": [{"id": "celestech:lithium_dust"}, {"id": "celestech:lithium_dust", "chance": 0.5}]})
row(C, "recipe:celestech:crushing/*", 8, "Create crushing wheels", "recipe", "Titanium and spodumene crushing", "recipe",
    station="create:crushing_wheel", skill="engineering", level=55, mechanism="datapack",
    notes="Wave 2 (materials): Create's tier of the crush step, 1.5 dust per raw; CelesTech's pulverizer is the faster tier (2). Dust is reduced in the arc furnace.")
# Bee combs on the Oritech centrifuge (nature): the same recipes as complicated_bees:pressing/*, a little more yield
_bees = os.path.join(REPO, "datapacks/exile-progression/data/complicated_bees/recipe/pressing")
_nb = 0
for fn in sorted(os.listdir(_bees)) if os.path.isdir(_bees) else []:
    src = json.load(open(os.path.join(_bees, fn)))
    if src.get("type") != "create:pressing":
        continue
    res = [{"count": 1, "id": x["id"]} for x in src.get("results", []) if x.get("chance", 1) >= 0.25]
    if not res:
        continue
    put("oritech:centrifuge/bees/" + fn[:-5], {"type": "oritech:centrifuge", "ingredients": src["ingredients"], "results": res, "time": 100})
    _nb += 1
row(O, "recipe:oritech:centrifuge/bees/*", 7, "Engineering 46", "recipe", "Combs in the centrifuge", "recipe", station="oritech:centrifuge_block",
    skill="engineering", level=46, mechanism="datapack",
    notes=f"Wave 2 (nature): {_nb} recipes mirroring complicated_bees:pressing/*; each output that had a 25 percent or better chance comes out whole. Same recipe, faster machine.")

# =====================================================================================================================
# write the ledger
# =====================================================================================================================
cols = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
# globs first, specific rows after (later rows win in build.py)
def order(r):
    return (0 if ("*" in r["item"]) else 1)
ROWS.sort(key=order)
os.makedirs(os.path.join(REPO, "docs/progression/ledger"), exist_ok=True)
with open(os.path.join(REPO, "docs/progression/ledger/late-tech.csv"), "w", newline="") as f:
    w = csv.DictWriter(f, fieldnames=cols)
    w.writeheader()
    for r in ROWS:
        w.writerow(r)
print(len(ROWS), "rows;", written, "oritech rewrites:", len(ORI_REWRITTEN))
json.dump({"ori_off": sorted(ORI_OFF), "ori_rewrites": ORI_REWRITTEN, "cel_off": sorted(C_OFF)},
          open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "summary.json"), "w"), indent=1)
