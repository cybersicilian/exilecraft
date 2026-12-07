#!/usr/bin/env python3
"""Generate the materials family: ledger rows, data pack files, configs, Core data.
Run with -I from the scratchpad. Writes into the repo partition only."""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/materials.csv is kept by hand now. It fails (NameError: oe) before writing; the record is incomplete.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/materials.csv"), "generators/materials/gen.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO, index_json as _index_json  # noqa: E402  (#1042)
import csv, fnmatch, json, os, re, sys
from collections import OrderedDict

REPO = _REPO
IDX = _IDX
DP = REPO + "/datapacks/exile-progression/data"
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75, 11: 85}
FALSE = {"neoforge:conditions": [{"type": "neoforge:false"}]}
COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan",
          "purple", "blue", "brown", "green", "red", "black"]

ROWS = []
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism",
        "replaced_by", "notes"]


def R(mod, item, name, kind, act, gate, change, station="", skill="", mech="datapack", repl="", notes="", level=None):
    if change == "cut":
        act_s = "-"
    else:
        act_s = str(act)
    lv = ""
    if skill and change != "cut":
        lv = str(level if level is not None else LV[int(act)])
    if change in ("keep",) and mech == "datapack":
        mech = "none"
    ROWS.append(dict(mod=mod, item=item, name=name, kind=kind, act=act_s, gate=gate, station=station, skill=skill,
                     level=lv, change=change, mechanism=mech, replaced_by=repl, notes=notes))


def load(jar):
    return _index_json(jar, IDX)


J = {
    "tfmg": load("tfmg-1.21.1-1.3.3a-community.json"),
    "createmetallurgy": load("createmetallurgy-1.0.3-1.21.1.json"),
    "alloyed": load("alloyed-3.0.7+1.21.1-neoforge.json"),
    "chemlib": load("chemlib-1.21.1-2.1.5.json"),
    "createbb": load("createbb-4.1.0.json"),
    "createbb_old": load("createbb-1.1.3.json"),
    "createmadlab": load("createmadlab-3.2-1.21.1.json"),
    "createchromaticreturn": load("createchromaticreturn-1.0.1-neoforge-1.21.1.json"),
    "better_material": load("better_material-1.0.0-neoforge-1.21.1.json"),
    # cut (#1043): read while its jar is still indexed, so the rule can name every recipe
    "createoreexcavation": load("createoreexcavation-1.21-1.6.8.json")
    if os.path.exists(os.path.join(IDX, "createoreexcavation-1.21-1.6.8.json")) else {},
    "create_diamond_factory": load("create_diamond_factory-1.0.2-1.21.1-neoforge.json"),
    "create_mechanical_extruder": load("create_mechanical_extruder-1.21.1-2.2.2-6.0.10.json"),
}
CREATE = load("create-1.21.1-6.0.10.json")

FILES = OrderedDict()  # path relative to DP -> obj


def put(path, obj):
    FILES[path] = obj


def disable(rid):
    ns, p = rid.split(":", 1)
    put(f"{ns}/recipe/{p}.json", FALSE)


def results_of(r):
    out = []
    if not isinstance(r, dict):
        return out
    for k in ("result", "results", "output", "outputs"):
        v = r.get(k)
        if isinstance(v, dict):
            v = [v]
        if isinstance(v, str):
            out.append(v)
        elif isinstance(v, list):
            for e in v:
                if isinstance(e, dict):
                    i = e.get("id") or e.get("item")
                    if i:
                        out.append(i)
                elif isinstance(e, str):
                    out.append(e)
    return out


# ---------------------------------------------------------------- ChemLib
# The Chemist's Chart set: elements the world uses (act = first act a player can isolate it) and compounds the
# materials and alchemy tables name. Everything else in ChemLib is hidden and its recipes removed.
ELEMENTS = OrderedDict([
    ("hydrogen", (3, "H, from electrolysis of water (first electricity)")),
    ("helium", (9, "He, fusion product (CelesTech star power)")),
    ("lithium", (5, "Li, from brine (superheated mixer), then spodumene (Act 8)")),
    ("carbon", (0, "C, coal and charcoal")),
    ("nitrogen", (7, "N, the Haber line")),
    ("oxygen", (3, "O, from electrolysis of water")),
    ("sodium", (3, "Na, brine electrolysis")),
    ("aluminum", (9, "Al, space ores and engine bronze")),
    ("silicon", (7, "Si, reduced from quartz")),
    ("phosphorus", (3, "P, bone ash refined")),
    ("sulfur", (1, "S, roasting sulfide ores; sulfur deposits")),
    ("chlorine", (3, "Cl, brine electrolysis")),
    ("potassium", (1, "K, potash from wood ash")),
    ("calcium", (1, "Ca, lime and bone ash")),
    ("titanium", (9, "Ti, space metals")),
    ("iron", (1, "Fe")),
    ("cobalt", (5, "Co, cobaltite in the Nether")),
    ("nickel", (7, "Ni, pentlandite")),
    ("copper", (0, "Cu")),
    ("zinc", (1, "Zn, sphalerite")),
    ("arsenic", (5, "As, roasting cobaltite and sperrylite (toxic)")),
    ("silver", (2, "Ag, refining galena and gold")),
    ("tin", (1, "Sn, cassiterite")),
    ("tungsten", (9, "W, drill carbide (second-wave hangars)")),
    ("iridium", (9, "Ir, CelesTech plates")),
    ("platinum", (8, "Pt, sperrylite in the End")),
    ("osmium", (8, "Os, washed out of crushed sperrylite with the platinum (Ian, 2026-12-01, #1494)")),
    ("gold", (2, "Au")),
    ("mercury", (2, "Hg, roasting cinnabar (toxic)")),
    ("lead", (2, "Pb, galena")),
    ("uranium", (8, "U, Oritech's reactor")),
    ("plutonium", (8, "Pu, spent fuel")),
    ("promethium", (9, "Pm, Oritech's prometheum (atomic forge)")),
])
COMPOUNDS = OrderedDict([
    ("water", (0, "H2O, solvent and quench")),
    ("sodium_chloride", (0, "NaCl, salt")),
    ("hydroxylapatite", (0, "bone ash, Ca5(PO4)3OH: fertilizer, cupels")),
    ("calcium_carbonate", (0, "CaCO3, limestone and calcite")),
    ("silicon_dioxide", (0, "SiO2, sand, quartz, Starglass")),
    ("kaolinite", (0, "clay")),
    ("cellulose", (0, "wood pulp, paper")),
    ("starch", (0, "carbohydrate (nutrition)")),
    ("sucrose", (0, "sugar, fermentation feed")),
    ("protein", (0, "nutrition")),
    ("triglyceride", (0, "fat (nutrition)")),
    ("beta_carotene", (0, "vitamin (nutrition)")),
    ("carbon_dioxide", (0, "CO2, burning; pollution")),
    ("carbon_monoxide", (1, "CO, reducing iron with coke")),
    ("potassium_carbonate", (1, "potash")),
    ("potassium_hydroxide", (1, "lye")),
    ("potassium_nitrate", (0, "saltpeter, leached from night soil and potash (#1651)")),
    ("calcium_oxide", (1, "quicklime, flux")),
    ("calcium_hydroxide", (1, "slaked lime, mortar")),
    ("sulfur_dioxide", (1, "SO2, roasting sulfides; pollution")),
    ("mercury_sulfide", (1, "cinnabar, the redstone mineral")),
    ("iron_oxide", (1, "hematite")),
    ("iron_disulfide", (1, "pyrite, stands in for chalcopyrite")),
    ("zinc_sulfide", (1, "sphalerite")),
    ("tin_oxide", (1, "cassiterite")),
    ("lead_sulfide", (2, "galena")),
    ("ethanol", (2, "fermentation; solvent and fuel")),
    ("copper_carbonate", (3, "verdigris")),
    ("sulfuric_acid", (3, "H2SO4, from scrubbed SO2")),
    ("sodium_hydroxide", (3, "NaOH, brine electrolysis")),
    ("arsenic_sulfide", (5, "stands in for cobaltite")),
    ("nickel_sulfide", (7, "pentlandite")),
    ("hydrochloric_acid", (7, "HCl, ore leaching")),
    ("ammonia", (7, "NH3, the Haber line")),
    ("ethylene", (7, "C2H4, cracking crude oil")),
])
FORMS = ["", "_dust", "_ingot", "_nugget", "_plate", "_metal_block", "_bucket"]
# forms another mod's item wins under Almost Unified (merge rows)
CHEM_MERGE = {
    "chemlib:iron_plate": "create:iron_sheet", "chemlib:copper_plate": "create:copper_sheet",
    "chemlib:gold_plate": "create:golden_sheet", "chemlib:zinc_ingot": "create:zinc_ingot",
    "chemlib:zinc_nugget": "create:zinc_nugget", "chemlib:zinc_metal_block": "create:zinc_block",
    # Wave 3: one cobalt (Tinkers' smeltery metal, its ore and its tool material), so nothing opens early on a second one
    "chemlib:cobalt_ingot": "tconstruct:cobalt_ingot", "chemlib:cobalt_nugget": "tconstruct:cobalt_nugget",
    "chemlib:cobalt_metal_block": "tconstruct:cobalt_block",
    # Wave 3: one fluid each, from the mod whose machine makes it
    "chemlib:ethanol_bucket": "createdieselgenerators:ethanol_bucket",
    "chemlib:sulfuric_acid_bucket": "oritech:still_sulfuric_acid_bucket",
    # Wave 3: one silicon (AE2's, the #c:silicon survivor)
    "chemlib:silicon": "ae2:silicon",
}
# Wave 3: ChemLib is a library; its element and compound items have no recipe in this pack. A form is kept only when
# something in the pack makes it (directly, or a sibling Almost Unified folds into it): chem_sources.py writes the list.
SOURCED = {i for i, (src, _) in json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "chem_sources.json"))).items() if src}
SOURCED |= {"chemlib:sulfur_dust"}  # made by the rewritten tfmg:crushing/sulfur below
CANON = {"water": "minecraft:water_bucket", "carbon": "minecraft:coal", "copper": "minecraft:copper_ingot",
         "iron": "minecraft:iron_ingot", "gold": "minecraft:gold_ingot", "zinc": "create:zinc_ingot",
         "cobalt": "tconstruct:cobalt_ingot", "sulfur": "chemlib:sulfur_dust", "silicon_dioxide": "minecraft:quartz",
         "calcium_carbonate": "create:limestone", "kaolinite": "minecraft:clay_ball", "sucrose": "minecraft:sugar",
         "ethanol": "createdieselgenerators:ethanol_bucket", "sulfuric_acid": "oritech:still_sulfuric_acid_bucket"}

chem_ids = set(i for i in J["chemlib"]["items"] + J["chemlib"]["blocks"])
R("chemlib", "chemlib:*", "ChemLib elements and compounds outside the Chemist's Chart set", "item", 0,
  "not obtainable: hidden so the chart never shows a dead square", "hide",
  repl="", notes="About 750 of 814 ids; the chart keeps 32 elements and 35 compounds (families/materials.md)")
keep_chem = []
for name, (act, why) in list(ELEMENTS.items()) + list(COMPOUNDS.items()):
    for f in FORMS:
        i = f"chemlib:{name}{f}"
        if i in chem_ids:
            keep_chem.append(i)
            if i in CHEM_MERGE:
                keep_chem.remove(i)
                R("chemlib", i, "", "item", act, f"one item: {CHEM_MERGE[i]}", "merge",
                  mech="config", repl=CHEM_MERGE[i], notes="the other mod's item does this job (wave 3)")
            elif f == "" or i not in SOURCED:
                keep_chem.remove(i)
                rep = CANON.get(name, "") if f == "" else ""
                if not rep:
                    for g in ("_ingot", "_dust"):
                        if f"chemlib:{name}{g}" in SOURCED:
                            rep = f"chemlib:{name}{g}"; break
                R("chemlib", i, "", "item", act, "no recipe makes it in this pack", "hide", mech="datapack",
                  repl=rep or "exile_core Chemist's Chart entry (#34)",
                  notes="Chemist's Chart entry (#34) shows it by formula" if f == "" else "no source: hidden (wave 3)")
            else:
                kind = "block" if f == "_metal_block" else "fluid" if f == "_bucket" else "item"
                gate = f"isolated at Act {act}: {why}" if f == "" else f"made from {name} (Act {act})"
                R("chemlib", i, "", kind, act, gate, "keep", skill="arcana" if f == "" else "",
                  notes="Chemist's Chart element" if name in ELEMENTS and f == "" else
                  ("Chemist's Chart compound" if f == "" else "canonical form (Almost Unified)"))
R("chemlib", "chemlib:periodic_table", "Periodic Table of the Elements", "item", 0,
  "the Chemist's Chart (Core reskin)", "hook", mech="core-hook", repl="exile_core Chemist's Chart (#34)",
  notes="stays usable until the wall chart lands; then hidden")
R("chemlib", "mechanic:element_abbreviations", "Element symbols on items", "mechanic", 0, "none", "keep",
  mech="none", notes="chemlib-common.toml default kept: symbols on element items only")
for rid, r in J["chemlib"]["recipes"].items():
    outs = results_of(r)
    if outs and all(o.startswith("chemlib:") and o not in keep_chem for o in outs):
        disable(rid)

# ---------------------------------------------------------------- TFMG
T = "tfmg"
CUT_TFMG = "createaddition (Act 3 electricity) and the FE network (Act 7)"
R(T, "tfmg:*", "TFMG electrical network and remaining machine parts", "item", 3,
  "cut: a third electricity system beside Crafts and Additions and the Oritech FE network", "cut",
  repl=CUT_TFMG, notes="rule 1; recipes removed; covers cables, motors, generators, circuits, lamps, meters")
# electricity glob rows (documentary; the * row above catches anything missed)
for g, n in [("tfmg:*cable*", "cables and hubs"), ("tfmg:*multimeter", "multimeters"), ("tfmg:*electr*", "electric parts"),
             ("tfmg:*circuit_board", "circuit boards"), ("tfmg:*spool", "wire spools"), ("tfmg:*_wire", "wires"),
             ("tfmg:*semiconductor", "semiconductors"), ("tfmg:unfinished_*", "assembly intermediates")]:
    R(T, g, n, "item", 3, "electric content", "cut", repl=CUT_TFMG, notes="TFMG electricity, rule 1")
for i in ["accumulator", "capacitor", "diagonal_cable_block", "copycat_cable_base", "copycat_cable_block", "generator",
          "large_coil", "large_switch", "large_transformer", "transformer", "light_bulb", "modern_light",
          "circular_light", "neon_tube", "aluminum_lamp", "voltmeter", "voltage_observer", "potentiometer",
          "encased_potentiometer", "resistor", "segmented_display", "traffic_light", "transistor", "electric_diode",
          "encased_diode", "magnet", "magnetic_alloy_ingot", "magnetic_alloy_sheet", "laminated_magnetic_alloy_block",
          "polarizer", "winding_machine", "rotor", "stator", "electrode_holder", "copper_electrode", "zinc_electrode",
          "graphite_electrode", "glass_insulator_segment", "glass_cable_insulator", "unfired_insulator",
          "creative_generator", "electricians_wrench", "screwdriver", "screw", "electric_measurement_block"]:
    R(T, f"tfmg:{i}", "", "block", 3, "electric content", "cut", repl=CUT_TFMG, notes="TFMG electricity, rule 1")
# engines and drivetrain
ENG = "createdieselgenerators engines (create-power family)"
for g in ["tfmg:*engine*", "tfmg:*flywheel", "tfmg:crankshaft*", "tfmg:turbo", "tfmg:golden_turbo", "tfmg:spark_plug",
          "tfmg:turbine_blade", "tfmg:exhaust", "tfmg:air_intake", "tfmg:transmission_model", "tfmg:mixer_blade"]:
    R(T, g, "engines and parts", "block", 3, "fuel engines", "cut", repl=ENG,
      notes="one fuel-engine family; TFMG engines duplicate Diesel Generators (rule 1)")
# stat-tier drivetrain and fluid handling
for g in ["tfmg:*cogwheel", "tfmg:*encased_shaft", "tfmg:steel_gearbox", "tfmg:steel_vertical_gearbox",
          "tfmg:heavy_machinery_casing", "tfmg:industrial_aluminum_casing", "tfmg:heavy_plate",
          "tfmg:unprocessed_heavy_plate", "tfmg:steel_mechanism", "tfmg:machine_input"]:
    R(T, g, "metal cogwheels, casings and mechanisms", "block", 4, "stat tier", "cut",
      repl="create:cogwheel, create:gearbox and alloyed:steel_casing",
      notes="rule 2: material tiers of Create's drivetrain with no new verb")
for g in ["tfmg:*_pipe", "tfmg:*fluid_tank", "tfmg:*fluid_valve", "tfmg:*mechanical_pump", "tfmg:*smart_fluid_pipe"]:
    R(T, g, "material pipes, tanks, pumps and valves", "block", 1, "stat tier", "cut",
      repl="create:fluid_pipe, create:fluid_tank, create:mechanical_pump",
      notes="rule 2: Create's pipes carry every fluid; the hot-fluid machines they served are cut")
R(T, "tfmg:industrial_pipe", "Industrial Pipe", "item", 1, "cast iron (Act 1)", "keep", station="exile:workbench",
  skill="engineering", notes="kept as the smokestack component")
# heavy industry machines
for i, why, repl in [
    ("blast_furnace_*", "TFMG blast furnace (steel from crushed iron and flux)", "IE's blast furnace steel (iron and coke); Tinkers foundry alloying (gear family)"),
    ("rusted_blast_furnace_*", "blast furnace decor", "IE's blast furnace steel (iron and coke)"),
    ("blast_stove", "blast furnace hot air", "IE's blast furnace steel (iron and coke)"),
    ("firebox", "vat and furnace heater", "create:blaze_burner (the heat ladder)"),
    ("casting_basin", "TFMG casting", "Tinkers casting table and basin"),
    ("*chemical_vat", "chemical vat multiblock", "create:basin with create:mechanical_mixer (reagents are mixed in basins)"),
    ("industrial_mixer", "vat mixer", "create:mechanical_mixer"),
    ("steel_distillation_*", "oil distillation tower", "oritech refinery (oil is Act 7, the Oritech fork)"),
    ("*pumpjack*", "pumpjack", "oritech pump on finite oil springs (Act 7)"),
    ("surface_scanner", "oil scanner", "oritech oil springs are visible on the surface"),
    ("oil_deposit", "oil deposit block", "oritech oil springs"),
    ("oil_hammer", "pumpjack part", "oritech pump"),
    ("centrifuge", "TFMG centrifuge", "oritech centrifuge (the Refine step, Act 7)"),
    ("compressor", "gas compressor", "Create pumps and sealed tanks (gases are fluids)"),
    ("freezer", "vat freezer", "Create pumps and sealed tanks"),
    ("flarestack", "gas flare", "pollution model (Exile Core)"),
    ("concrete_hose", "concrete pump", "pour liquid concrete with a bucket or create:spout"),
    ("oil_can", "lubrication can", "nothing needs lubrication once engines are cut"),
    ("fire_extinguisher", "CO2 extinguisher", "water bucket"),
]:
    R(T, f"tfmg:{i}", why, "block", 4, why, "cut", repl=repl, notes="rule 1")
# weapons and gear (rule 6)
for g in ["tfmg:*_axe", "tfmg:*_hoe", "tfmg:*_pickaxe", "tfmg:*_shovel", "tfmg:*_sword", "tfmg:*potato_cannon*",
          "tfmg:flamethrower*", "tfmg:*grenade", "tfmg:napalm_bomb", "tfmg:napalm_potato", "tfmg:pipe_bomb",
          "tfmg:lithium_blade*", "tfmg:lithium_charge", "tfmg:thermite_powder", "tfmg:lithium_torch"]:
    R(T, g, "TFMG tools, weapons and explosives", "item", 4, "gear", "cut",
      repl="Tinkers tools and weapons; createbigcannons for artillery", notes="rule 6 (gear family owns the Tinkers side)")
for e in ["copper_grenade", "zinc_grenade", "thermite_grenade", "napalm_bomb_entity", "napalm_potato", "pipe_bomb",
          "spark", "blue_spark", "green_spark", "lithium_spark", "dry_ice_flake"]:
    R(T, f"mob:tfmg:{e}", "", "mob", 4, "projectile of a cut item", "cut", mech="none",
      repl="Tinkers weapons", notes="only spawned by cut items")
# fluids: oil products, gases (Oritech owns oil, Diesel Generators owns fuels)
for g in ["tfmg:crude_oil*", "tfmg:heavy_oil*", "tfmg:diesel*", "tfmg:gasoline*", "tfmg:kerosene*", "tfmg:naphtha*",
          "tfmg:lubrication_oil*", "tfmg:lpg_bucket", "tfmg:butane_bucket", "tfmg:propane_bucket",
          "tfmg:propylene_bucket", "tfmg:ethylene_bucket", "tfmg:napalm*", "tfmg:bitumen", "tfmg:cooling_fluid*",
          "tfmg:molten_*", "tfmg:liquid_silicon*", "tfmg:liquid_asphalt*", "tfmg:air_bucket", "tfmg:hot_air_bucket",
          "tfmg:furnace_gas_bucket", "tfmg:hydrogen_bucket", "tfmg:neon_bucket", "tfmg:sulfuric_acid*",
          "tfmg:carbon_dioxide_bucket", "tfmg:copper_sulfate", "tfmg:blue_fire", "tfmg:green_fire", "tfmg:lithium_fire"]:
    R(T, g, "TFMG fluids and their tanks", "fluid", 7, "oil and gas chemistry", "cut",
      repl="oritech refinery fluids (Act 7), createdieselgenerators fuels, chemlib fluids (sulfuric acid, hydrogen, ethylene)",
      notes="one chemistry: ChemLib compounds, Oritech's cracking column")
for i in ["tfmg:asphalt", "tfmg:asphalt_mixture", "tfmg:asphalt_slab", "tfmg:asphalt_stairs", "tfmg:asphalt_wall"]:
    R(T, i, "Asphalt", "block", 7, "bitumen from oil", "cut", repl="createdieselgenerators:asphalt_block",
      notes="one asphalt: Diesel Generators'; TFMG's needs the cut distillation tower")
for i in ["synthetic_leather", "synthetic_string"]:
    R(T, f"tfmg:{i}", "", "item", 7, "plastic chemistry", "cut", repl="minecraft:leather and minecraft:string (fauna, plants)",
      notes="no synthetic substitutes: leather is tanned, string is spun")
R(T, "tfmg:rubber_sheet", "Rubber Sheet", "item", 1, "raw rubber from latex with sulfur, heated", "hook",
  mech="core-hook", repl="vulcanized rubber from latex (#54)",
  notes="kept as the vulcanized-rubber item; its oil recipe is removed; the latex recipe waits on raw rubber (#54)")
# ores, minerals and stones
R(T, "tfmg:lead_ore", "Lead Ore", "block", 2, "Act 2 pick; galena PbS", "keep", skill="mining",
  mech="config", notes="canonical c:ores/lead; TFMG places it until the ore pack adds a lead row (request)")
R(T, "tfmg:deepslate_lead_ore", "Deepslate Lead Ore", "block", 2, "Act 2 pick", "keep", skill="mining", mech="config")
R(T, "tfmg:raw_lead", "Raw Lead", "item", 2, "mined lead ore", "keep", notes="canonical c:raw_materials/lead")
R(T, "tfmg:raw_lead_block", "Block of Raw Lead", "block", 2, "raw lead", "keep")
for i in ["nickel_ore", "deepslate_nickel_ore", "raw_nickel", "raw_nickel_block"]:
    R(T, f"tfmg:{i}", "", "block", 7, "Act 7 nickel", "merge", mech="config",
      repl=f"oritech:{i}", notes="nickel ore is Oritech's (ore pack); TFMG nickel worldgen off")
for i in ["lithium_ore", "deepslate_lithium_ore", "raw_lithium", "raw_lithium_block", "crushed_raw_lithium"]:
    R(T, f"tfmg:{i}", "", "block", 3, "lithium ore", "cut", mech="config",
      repl="celestech:spodumene (crushed to chemlib:lithium_dust)",
      notes="lithium comes from spodumene (Act 8, exile-ores); TFMG lithium worldgen off. Brine is #946")
R(T, "tfmg:sulfur", "Sulfur", "block", 1, "sulfur deposit, Act 1 pick", "keep", skill="mining", mech="config",
  notes="The Act 1 sulfur source (fumaroles add sulphur from Act 5). Roasting sulfide ores frees sulfur once the "
        "Oritech roast line exists (#795, which also catches its SO2 for acid); world gen may absorb the deposit then (#947)")
for g in ["tfmg:bauxite*", "tfmg:*_bauxite*", "tfmg:small_bauxite*", "tfmg:layered_bauxite"]:
    R(T, g, "Bauxite stone family", "block", 9, "aluminium", "cut", mech="config",
      repl="chemlib:aluminum from space ores (Act 9)", notes="no aluminium before Act 9; bauxite worldgen off")
for g in ["tfmg:galena*", "tfmg:*_galena*", "tfmg:small_galena*", "tfmg:layered_galena"]:
    R(T, g, "Galena stone family", "block", 2, "galena stone (decor)", "cut", mech="config",
      repl="tfmg:lead_ore (the one lead mineral)", notes="a second lead source; galena worldgen off")
R(T, "tfmg:lignite", "Lignite", "block", 0, "low-grade coal rock", "cut", mech="config", repl="minecraft:coal_ore",
  notes="second coal source; lignite worldgen off")
R(T, "tfmg:fireclay", "Fireclay", "block", 1, "fireclay deposits (TFMG worldgen kept)", "keep", mech="none",
  notes="refractory clay; kept placed by TFMG (not an ore)")
R(T, "tfmg:fireclay_ball", "Fireclay Ball", "item", 1, "dug fireclay", "keep")
R(T, "tfmg:fossilstone", "Fossilstone", "block", 0, "decor stone", "keep")
# coke and creosote
R(T, "tfmg:coal_coke", "Coal Coke", "item", 1, "coal roasted in a furnace (hand) or the coke oven", "recipe",
  station="minecraft:furnace", skill="smithing", notes="canonical coke (c:coal_coke); 6 MJ, Hot heat; hand tier smelting recipe added")
R(T, "tfmg:coal_coke_block", "Block of Coal Coke", "block", 1, "coke", "keep")
R(T, "tfmg:coal_coke_dust", "Coal Coke Dust", "item", 1, "crushed coke", "keep")
R(T, "tfmg:coal_coke_fools", "", "item", 1, "unused", "hide", notes="no recipe, no name")
R(T, "tfmg:coke_oven", "Coke Oven", "block", 1, "cast iron and industrial iron", "gate", station="exile:engineering_bench",
  skill="engineering", notes="the Create-tier coke maker: same coal-to-coke recipe, recovers creosote and CO2")
R(T, "tfmg:creosote", "Creosote", "fluid", 1, "coke oven byproduct (coal tar)", "keep")
R(T, "tfmg:creosote_bucket", "Creosote Bucket", "item", 1, "coke oven", "keep")
R(T, "tfmg:hardened_planks", "Hardened Planks", "block", 1, "planks filled with creosote", "keep", station="create:spout")
# refractory
for i in ["fireproof_brick", "fireproof_bricks", "fireproof_brick_reinforcement", "reinforced_fireproof_bricks"]:
    R(T, f"tfmg:{i}", "", "block", 1, "fired fireclay", "keep", station="minecraft:furnace",
      notes="the pack's refractory brick (kiln and foundry linings)")
for i in ["brick_smokestack", "concrete_smokestack", "metal_smokestack"]:
    R(T, f"tfmg:{i}", "", "block", 1, "industrial pipe", "keep", station="exile:masonry_table", skill="construction")
# concrete (Act 1: lime, sand and water mixed in a basin)
R(T, "tfmg:limesand", "Limesand", "item", 1, "crushed limestone", "keep", station="create:crushing_wheel")
R(T, "tfmg:cement", "Cement", "item", 1, "clay with limesand, mixed", "keep", station="create:mechanical_mixer",
  skill="construction")
R(T, "tfmg:concrete_mixture", "Concrete Mixture", "item", 1, "sand, cement and gravel", "keep",
  station="create:mechanical_mixer", skill="construction")
R(T, "tfmg:liquid_concrete*", "Liquid Concrete", "fluid", 1, "concrete mixture with water", "keep",
  station="create:mechanical_mixer", notes="poured, it sets into concrete")
R(T, "tfmg:*concrete*", "Concrete blocks (16 colours, slabs, stairs, walls)", "block", 1, "set liquid concrete",
  "keep", skill="construction",
  notes="structural concrete, poured and reinforced; vanilla keeps its powder concrete as decor (different job)")
# Wave 3: one dyeing route. TFMG's own 8-concrete-plus-dye crafting stays; the dyed liquid concretes (their vat recipe
# was cut) go, so there is no second route to the same block at the same act.
for c in COLORS:
    R(T, f"tfmg:liquid_{c}_concrete*", f"Liquid {c} Concrete", "fluid", 1, "second dyeing route", "cut",
      repl=f"tfmg:{c}_concrete (dye 8 set concrete)", notes="wave 3: second dyeing route")
R(T, "tfmg:*rebar_concrete*", "Rebar concrete", "block", 4, "concrete with steel rebar", "keep", skill="construction")
for i in ["rebar", "rebar_block", "rebar_floor", "rebar_pile", "rebar_pillar", "rebar_stairs", "rebar_wall"]:
    R(T, f"tfmg:{i}", "", "block", 4, "steel (Act 4)", "keep", skill="construction")
for i in ["cinderblock", "cinder_block", "cinderflourblock", "cinderflour_block"]:
    R(T, f"tfmg:{i}", "", "block", 4, "concrete or cinder flour with rebar", "keep", skill="construction")
R(T, "tfmg:debug_cinderblock", "", "block", 0, "debug", "hide")
R(T, "tfmg:*caution_block", "Caution blocks", "block", 1, "decor", "keep", skill="construction")
R(T, "tfmg:factory_floor", "Factory Floor", "block", 1, "decor", "keep", skill="construction")
R(T, "tfmg:concrete_encased_*", "Concrete-encased pipe and cable", "block", 3, "electric content", "cut", repl=CUT_TFMG)
R(T, "tfmg:gas_lamp", "Gas Lamp", "block", 7, "burns LPG", "cut", repl="minecraft:lantern and Supplementaries lamps",
  notes="its fuel comes from the cut distillation tower")
# metals
R(T, "tfmg:cast_iron_ingot", "Cast Iron Ingot", "item", 1, "iron with coal in a heated basin (Create), or the smeltery", "keep",
  station="create:mechanical_press", skill="smithing", notes="canonical cast iron; replaces Tinkers pig iron")
for i in ["cast_iron_nugget", "cast_iron_block", "cast_iron_sheet"]:
    R(T, f"tfmg:{i}", "", "item", 1, "cast iron", "keep", notes="canonical")
for m, act in [("cast_iron", 1), ("lead", 2), ("copper", 0), ("zinc", 1), ("brass", 1), ("steel", 4), ("nickel", 7), ("aluminum", 9)]:
    for p in ["frame", "truss", "ladder", "bars"]:
        R(T, f"tfmg:{m}_{p}", f"{m} {p}", "block", act, f"{m} (Act {act})", "keep", skill="construction",
          notes="metal decor family")
for i, repl in [("steel_bars", "alloyed:steel_bars"), ("steel_ladder", "alloyed:steel_ladder"),
                ("steel_scaffolding", "alloyed:steel_scaffolding"), ("steel_door", "alloyed:steel_door"),
                ("steel_trapdoor", "alloyed:steel_trapdoor"), ("steel_casing", "alloyed:steel_casing")]:
    R(T, f"tfmg:{i}", "", "block", 4, "steel", "cut", repl=repl, notes="one steel decor set: Alloyed's")
R(T, "tfmg:aluminum_scaffolding", "Aluminum Scaffolding", "block", 9, "aluminium (Act 9)", "keep", skill="construction")
R(T, "tfmg:aluminum_door", "Aluminum Door", "block", 9, "aluminium (Act 9)", "keep", skill="construction")
R(T, "tfmg:heavy_plated_door", "Heavy Plated Door", "block", 4, "steel", "keep", skill="construction")
R(T, "tfmg:heavy_casing_door", "Heavy Casing Door", "block", 4, "heavy machinery casing (cut)", "cut",
  repl="tfmg:heavy_plated_door")
R(T, "tfmg:bars", "", "block", 1, "unused", "hide")
for m, act, repl in [("lead", 2, "chemlib:lead"), ("nickel", 7, "chemlib:nickel"), ("aluminum", 9, "chemlib:aluminum"),
                     ("lithium", 3, "chemlib:lithium"), ("steel", 4, "alloyed:steel")]:
    for f, cf in [("ingot", "ingot"), ("nugget", "nugget"), ("block", "metal_block" if m != "steel" else "block"),
                  ("sheet", "plate" if m != "steel" else "sheet")]:
        if f"tfmg:{m}_{f}" in J["tfmg"]["items"] + J["tfmg"]["blocks"]:
            R(T, f"tfmg:{m}_{f}", "", "item", act, f"Almost Unified picks {repl}_{cf}", "merge", mech="config",
              repl=f"{repl}_{cf}", notes="one item per element/alloy")
R(T, "tfmg:steel_nugget", "", "item", 4, "Almost Unified", "merge", mech="config", repl="alloyed:steel_nugget")
for i in ["constantan_ingot", "constantan_nugget", "constantan_block", "constantan_frame", "constantan_truss",
          "constantan_ladder"]:
    R(T, f"tfmg:{i}", "Constantan", "item", 7, "Cu-Ni resistance alloy", "cut",
      repl="createaddition electrum and copper wire", notes="only fed TFMG's cut resistors and spools")
R(T, "tfmg:sulfur_dust", "Sulfur Dust", "item", 1, "Almost Unified", "merge", mech="config", repl="chemlib:sulfur_dust")
R(T, "tfmg:nitrate_dust", "Nitrate Dust", "item", 1, "Almost Unified (c:dusts/saltpeter)", "merge", mech="config",
  repl="chemlib:potassium_nitrate_dust", notes="its dirt-crushing recipe stays as the Create-tier saltpeter source")
R(T, "tfmg:plastic_sheet", "Plastic Sheet", "item", 7, "Almost Unified (c:plates/plastic)", "merge", mech="config",
  repl="oritech:plastic_sheet")
R(T, "tfmg:plastic_block", "Block of Plastic", "block", 7, "Almost Unified", "merge", mech="config",
  repl="oritech:plastic_block")
R(T, "tfmg:silicon_ingot", "Silicon Ingot", "item", 7, "Almost Unified (c:silicon)", "merge", mech="config",
  repl="ae2:silicon")
for i in ["slag", "slag_block", "slag_bricks"]:
    R(T, f"tfmg:{i}", "Slag", "block", 4, "reduction byproduct", "hook", mech="core-hook",
      repl="Exile Core reduction step and slag processing (#86)",
      notes="the pack's slag item; its blast-furnace source is cut, Core's Reduce step should emit it")
R(T, "mechanic:tfmg_worldgen", "TFMG ore and oil generation", "config", 0,
  "tfmg-common.toml toggles", "worldgen", mech="config",
  notes="off: oil deposits and wells, nickel, lithium, bauxite, galena, lignite; on: lead ore, sulfur, fireclay, nether fireclay")
R(T, "mechanic:tfmg_electricity", "TFMG voltage and current network", "mechanic", 3, "cut", "cut", mech="datapack",
  repl=CUT_TFMG, notes="rule 1: one electricity ladder")
R(T, "mechanic:tfmg_oil", "TFMG oil deposits, pumpjack and distillation", "mechanic", 7, "cut", "cut", mech="config",
  repl="oritech oil springs, pump and refinery (Act 7)", notes="design: crude oil is Oritech's at Act 7 (DESIGN CALL 2)")
R(T, "recipe:tfmg:coking/*", "Coke oven recipes", "recipe", 1, "coke oven", "keep", station="tfmg:coke_oven",
  notes="coal to coke and logs to charcoal, both with creosote: a faster, cleaner tier of the furnace recipe")
R(T, "recipe:tfmg:compacting/cast_iron", "Cast iron", "recipe", 1, "iron with coal, heated basin", "keep",
  station="create:mechanical_press", skill="smithing", notes="the one cast iron recipe (Fe + C); Tinkers alloys the same ratio")
R(T, "recipe:tfmg:mixing/gunpowder", "Black powder", "recipe", 1, "saltpeter, sulfur, charcoal", "keep",
  station="create:mechanical_mixer", skill="alchemy", notes="KNO3 + S + C, the design's black powder")

# ---------------------------------------------------------------- Create Metallurgy
M = "createmetallurgy"
R(M, "createmetallurgy:*", "Create Metallurgy foundry, casting, ladles and parts", "block", 1,
  "cut: a third melting, alloying and casting system", "cut",
  repl="Tinkers smeltery and foundry (melt, alloy, cast) with the Create mixer as the Create tier of each alloy",
  notes="DESIGN CALL 1; every recipe removed, wolframite worldgen off")
for i, repl in [("steel_ingot", "alloyed:steel_ingot"), ("steel_block", "alloyed:steel_block"),
                ("coke", "tfmg:coal_coke"), ("coke_block", "tfmg:coal_coke_block"),
                ("copper_dust", "chemlib:copper_dust"), ("iron_dust", "chemlib:iron_dust"),
                ("gold_dust", "chemlib:gold_dust"), ("zinc_dust", "chemlib:zinc_dust"),
                ("tungsten_ingot", "chemlib:tungsten_ingot"), ("tungsten_nugget", "chemlib:tungsten_nugget"),
                ("tungsten_block", "chemlib:tungsten_metal_block"), ("tungsten_sheet", "chemlib:tungsten_plate"),
                ("tungsten_dust", "chemlib:tungsten_dust"), ("slag", "tfmg:slag"), ("slag_block", "tfmg:slag_block"),
                ("refractory_mortar", "tfmg:fireproof_bricks"), ("refractory_mortar_ball", "tfmg:fireclay_ball"),
                ("graphite", "pantographsandwires:graphite")]:
    R(M, f"createmetallurgy:{i}", "", "item", 1, "duplicate", "merge" if "dust" in i or "ingot" in i or "block" in i and "slag" not in i else "cut",
      mech="config" if ("dust" in i or "ingot" in i) else "datapack", repl=repl, notes="one item per material")
R(M, "createmetallurgy:*light_bulb", "Light bulbs", "block", 3, "tungsten filament", "cut",
  repl="light_bulb_addon_create_crafts_and__addions bulbs (create-power)", notes="one electric bulb")
R(M, "createmetallurgy:wolframite_ore", "Wolframite Ore", "block", 9, "tungsten ore", "cut", mech="datapack",
  repl="tungsten as second-wave hangar loot (Act 9)", notes="biome modifier set to none")
R(M, "mob:createmetallurgy:ladle", "Ladle", "mob", 1, "cut item", "cut", mech="none", repl="Tinkers faucet and casting")
R(M, "mechanic:createmetallurgy_entity_melting", "Melting mobs in the foundry", "mechanic", 1, "cut", "cut",
  repl="none: mob farms in a box wait for Act 7 and are not rebuilt here", notes="rule 5")
for rid in J["createmetallurgy"]["recipes"]:
    disable(rid)
put("createmetallurgy/neoforge/biome_modifier/wolframite_ore.json", {"type": "neoforge:none"})

# ---------------------------------------------------------------- Alloyed
A = "alloyed"
R(A, "alloyed:*bronze*", "Bronze decor (cut, pillars, weathering, waxed)", "block", 3, "bronze (Act 3)", "keep",
  skill="construction", notes="metal decor family; bronze weathers like copper")
R(A, "alloyed:bronze_ingot", "Bronze Ingot", "item", 3, "3 copper + 1 tin in a heated mixer (Cu3Sn)", "recipe",
  station="create:mechanical_mixer", skill="smithing", notes="canonical bronze; Alloyed's zinc recipe was brass chemistry")
for i in ["bronze_nugget", "bronze_block", "bronze_sheet"]:
    R(A, f"alloyed:{i}", "", "item", 3, "bronze", "keep", notes="canonical")
R(A, "alloyed:bronze_casing", "Bronze Casing", "block", 3, "bronze on stripped wood", "keep", station="create:deployer",
  skill="engineering")
R(A, "alloyed:bronze_encased_*", "Bronze encased shafts and cogwheels", "block", 3, "bronze casing", "keep",
  skill="engineering", notes="casing look, same Create parts")
R(A, "alloyed:bronze_bell", "Bronze Bell", "block", 3, "bronze", "keep", skill="construction")
R(A, "alloyed:*steel*", "Steel decor (bars, catwalks, sheet metal, doors, fence, scaffolding, ladder)", "block", 4,
  "steel (Act 4)", "keep", skill="construction", notes="the one steel decor set")
R(A, "alloyed:steel_ingot", "Steel Ingot", "item", 4, "iron with coke in IE's blast furnace (Fe + C), or the Tinkers foundry", "recipe",
  station="immersiveengineering:blast_furnace", skill="smithing", notes="canonical steel; the superheated-mixer recipe is cut (#797, #998)")
for i in ["steel_nugget", "steel_block", "steel_sheet"]:
    R(A, f"alloyed:{i}", "", "item", 4, "steel", "keep", notes="canonical")
R(A, "alloyed:steel_casing", "Steel Casing", "block", 4, "steel on stripped wood", "keep", station="create:deployer",
  skill="engineering")
for g in ["alloyed:steel_axe", "alloyed:steel_hoe", "alloyed:steel_pickaxe", "alloyed:steel_shovel", "alloyed:steel_sword",
          "alloyed:steel_knife", "alloyed:steel_spear*", "alloyed:steel_shears", "alloyed:steel_fishing_rod*",
          "alloyed:steel_helmet*", "alloyed:steel_chestplate*", "alloyed:steel_leggings*", "alloyed:steel_boots*",
          "alloyed:steel_horse_armor", "alloyed:steel_nautilus_armor", "alloyed:*smithing_template"]:
    R(A, g, "Steel tools, weapons and armor", "item", 4, "gear", "cut", repl="Tinkers steel parts (gear family)",
      notes="rule 6")
R(A, "alloyed:forge", "Alloy Forge", "block", 1, "a second alloying station", "cut", repl="create:mechanical_mixer (heated)",
  notes="rule 1")
R(A, "mechanic:alloyed_integrated_forges", "Alloyed forge datapack", "config", 1, "alloyed.toml", "keep", mech="none",
  notes="integratedForges stays false (default)")

# ---------------------------------------------------------------- Broken Bad and Mad Lab
for ns, jar in [("createbb", "createbb"), ("createmadlab", "createmadlab")]:
    R(ns, f"{ns}:*", "Drug synthesis and its reagents", "item", 3, "cut", "cut",
      repl="chemlib compounds for the reagents; Exile Core flasks (#34) for effects",
      notes="DESIGN CALL 3: no place on the ladder; reagents duplicate ChemLib; drop the jars")
    for rid in J[jar]["recipes"]:
        disable(rid)
for rid in J["createbb_old"]["recipes"]:
    disable(rid)
R("createbb", "createbb:brass_call_bell", "Brass Call Bell", "block", 1, "brass", "cut", repl="minecraft:bell",
  notes="goes with the jar")
R("createbb", "createbb:ephedra*", "Ephedra crop", "block", 3, "drug crop", "cut", repl="none: alchemy plants are Exile Core's")
R("createmadlab", "createmadlab:*ergot*", "Ergot", "item", 3, "drug chain", "cut", repl="none")
R("createbb", "mechanic:createbb_two_jars", "Broken Bad 1.1.3 and 4.1.0 both installed", "config", 0,
  "duplicate mod id", "cut", mech="none", repl="createbb-4.1.0 (newer, the one Mad Lab is built for)",
  notes="two jars with one mod id stop NeoForge; remove createbb-1.1.3 (and both, with Mad Lab, per DESIGN CALL 3)")

# ---------------------------------------------------------------- Chromatic Return
C = "createchromaticreturn"
R(C, "createchromaticreturn:*", "Chromatic Return ingots, charms, casts, tools and creative recipes", "item", 7, "cut",
  "cut", repl="create:refined_radiance and create:shadow_steel (decor casings); Tinkers gear",
  notes="ore doubling, infinite zinc from water, bedrock shards, creative items and Mekanism recipes break rules 1, 2 and 5")
for i, repl in [("refined_radiance", "create:refined_radiance"), ("shadow_steel", "create:shadow_steel"),
                ("chromatic_compound", "create:chromatic_compound")]:
    R(C, f"createchromaticreturn:{i}", "", "item", 7, "Almost Unified / rewritten recipe", "merge", mech="datapack",
      repl=repl, notes="Create's own item is the one")
R(C, "recipe:createchromaticreturn:chromatic_compound_recipe", "Chromatic Compound", "recipe", 4,
  "powdered obsidian, polished rose quartz and glowstone, superheated", "recipe", station="create:mechanical_mixer",
  skill="alchemy", notes="outputs create:chromatic_compound")
R(C, "recipe:createchromaticreturn:refined_radiance_recipe", "Refined Radiance", "recipe", 7,
  "chromatic compound with certus quartz and glowstone, superheated", "recipe", station="create:mechanical_mixer",
  skill="arcana", notes="light: certus is the Act 7 gate; outputs create:refined_radiance")
R(C, "recipe:createchromaticreturn:shadow_steel_recipe", "Shadow Steel", "recipe", 8,
  "chromatic compound with popped chorus fruit, superheated", "recipe", station="create:mechanical_mixer",
  skill="arcana", notes="void: chorus is the End (Act 8) gate; outputs create:shadow_steel")
keep_cr = {"createchromaticreturn:chromatic_compound_recipe", "createchromaticreturn:refined_radiance_recipe",
           "createchromaticreturn:shadow_steel_recipe"}
for rid in J["createchromaticreturn"]["recipes"]:
    if rid not in keep_cr:
        disable(rid)
put("createchromaticreturn/recipe/chromatic_compound_recipe.json", {
    "type": "create:mixing", "heat_requirement": "superheated",
    "ingredients": [{"tag": "c:dusts/obsidian"}, {"tag": "c:dusts/obsidian"}, {"item": "create:polished_rose_quartz"},
                    {"item": "create:polished_rose_quartz"}, {"tag": "c:dusts/glowstone"}],
    "results": [{"id": "create:chromatic_compound", "count": 1}]})
put("createchromaticreturn/recipe/refined_radiance_recipe.json", {
    "type": "create:mixing", "heat_requirement": "superheated",
    "ingredients": [{"item": "create:chromatic_compound"}, {"tag": "c:gems/certus_quartz"}, {"tag": "c:dusts/glowstone"},
                    {"tag": "c:dusts/glowstone"}],
    "results": [{"id": "create:refined_radiance", "count": 1}]})
put("createchromaticreturn/recipe/shadow_steel_recipe.json", {
    "type": "create:mixing", "heat_requirement": "superheated",
    "ingredients": [{"item": "create:chromatic_compound"}, {"item": "minecraft:popped_chorus_fruit"},
                    {"item": "minecraft:popped_chorus_fruit"}],
    "results": [{"id": "create:shadow_steel", "count": 1}]})

# ---------------------------------------------------------------- Better Material
R("better_material", "better_material:material_scrab", "Material Scrap", "item", 0, "crushing tuff", "cut",
  repl="create:crushing/tuff (Create's own nugget recovery from tuff)",
  notes="a second stone-to-nuggets route; auto_tuff turned lava and cobblestone into ore")
R("better_material", "recipe:better_material:auto_tuff", "Tuff from flint, cobblestone and lava", "recipe", 0, "cut",
  "cut", repl="tuff from the world (finite)", notes="rule 5: with the cobblestone generator it was an ore generator")
for rid in J["better_material"]["recipes"]:
    if rid.startswith("better_material:"):
        disable(rid)
for rid in ["create:crushing/tuff", "create:crushing/tuff_recycling"]:
    ns, p = rid.split(":", 1)
    put(f"create/recipe/{p}.json", CREATE["recipes"][rid])  # restore Create's original over Better Material's

# ---------------------------------------------------------------- Diamond & Factory (Act 7)
D = "create_diamond_factory"
R(D, "create_diamond_factory:*", "Freeze chain (synthetic diamond)", "item", 7,
  "freeze ingot base needs nickel (Act 7); superheated mixing", "gate", station="create:mechanical_mixer",
  skill="alchemy", notes="synthetic diamond is an Act 7 infinite-source verb: ice and nickel into diamond")
put("create_diamond_factory/recipe/freezeingotbaserecipe.json", {
    "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["a a", "aaa"],
    "key": {"a": {"tag": "c:ingots/nickel"}}, "result": {"id": "create_diamond_factory:freezeingotbase", "count": 4}})

# ---------------------------------------------------------------- Mechanical Extruder (Act 7)
E = "create_mechanical_extruder"
R(E, "create_mechanical_extruder:mechanical_extruder", "Mechanical Extruder", "block", 7,
  "nickel (Act 7): infinite stone waits for Act 7", "gate", station="exile:engineering_bench", skill="engineering")
R(E, "create_mechanical_extruder:mechanical_brass_extruder", "Mechanical Brass Extruder", "block", 7,
  "nickel (Act 7)", "gate", station="create:mechanical_crafter", skill="engineering",
  notes="kept: its verb is bulk output for the same recipes")
R(E, "recipe:create_mechanical_extruder:extruding/cobblestone", "Extruded cobblestone", "recipe", 0, "cut", "cut",
  repl="createcobblestone:mechanical_generator (the one early infinite)", notes="rule 1")
R(E, "recipe:create_mechanical_extruder:extruding/*", "Extruded stones, obsidian, end stone", "recipe", 7,
  "the extruder (Act 7); end stone needs the End (Act 8)", "gate", station="create_mechanical_extruder:mechanical_extruder")
disable("create_mechanical_extruder:extruding/cobblestone")
put("create_mechanical_extruder/recipe/crafting/mechanical_extruder.json", {
    "type": "minecraft:crafting_shaped", "category": "misc", "pattern": [" S ", "GAG", " N "],
    "key": {"A": {"item": "create:andesite_casing"}, "G": {"tag": "c:glass_blocks"}, "S": {"item": "create:shaft"},
            "N": {"tag": "c:ingots/nickel"}},
    "result": {"id": "create_mechanical_extruder:mechanical_extruder", "count": 1}})
mb = json.loads(json.dumps(J["create_mechanical_extruder"]["recipes"]["create_mechanical_extruder:mechanical_brass_extruder"]))
mb["key"]["G"] = {"tag": "c:ingots/nickel"}
put("create_mechanical_extruder/recipe/mechanical_brass_extruder.json", mb)

# ---------------------------------------------------------------- Ore Excavation: cut (#1043, IE call 3)
O = "createoreexcavation"
R(O, "createoreexcavation:*", "Create: Ore Excavation (all content)", "item", "-", "Cut", "cut",
  repl="immersiveengineering:excavator (finite mineral veins, Act 6); exile-ores for zinc and lead",
  notes="#1043 (IE call 3): endless veins broke finite early and repeated IE's excavator, the one vein system. "
        "Every recipe removed by rule; the mod leaves the pack")
for rid in sorted(J.get("createoreexcavation", {}).get("recipes", {})):
    disable(rid)
disable("minecraft:netherite_drill_smithing")  # Ore Excavation shipped it in the minecraft namespace
for rid in ["createoreexcavation:drilling_machine", "createoreexcavation:extractor"]:
    r = json.loads(json.dumps(oe[rid]))
    r["key"]["B"] = {"tag": "c:storage_blocks/platinum"}
    put(f"createoreexcavation/recipe/{rid.split(':')[1]}.json", r)
dr = json.loads(json.dumps(oe["createoreexcavation:drill"]))
dr["key"]["b"] = {"tag": "c:storage_blocks/steel"}
dr["key"]["i"] = {"tag": "c:ingots/steel"}
put("createoreexcavation/recipe/drill.json", dr)

# ---------------------------------------------------------------- Almost Unified
R("almostunified", "mechanic:almost_unified", "Almost Unified: one item per element and alloy", "config", 0,
  "pack/config/almostunified", "config", mech="config",
  notes="priorities and overrides in families/materials.md (canonical table); recipe viewer hiding and loot unification on")

# ---------------------------------------------------------------- TFMG recipe disables
def expand_rows(ns_ids):
    per = {}
    for r in ROWS:
        it = r["item"]
        if it.startswith(("mob:", "recipe:", "mechanic:", "structure:", "loot:")):
            continue
        for i in ns_ids:
            if fnmatch.fnmatchcase(i, it):
                per[i] = r
    return per

tf_ids = sorted(set(J["tfmg"]["items"] + J["tfmg"]["blocks"]))
per_tf = expand_rows(tf_ids)
gone = {i for i, r in per_tf.items() if r["change"] in ("cut", "hide")}
for rid, r in J["tfmg"]["recipes"].items():
    if not isinstance(r, dict) or any(isinstance(c, dict) and c.get("type") == "neoforge:false" for c in r.get("neoforge:conditions", [])):
        continue
    if not rid.startswith("tfmg:"):
        continue
    outs = results_of(r)
    t = r.get("type", "")
    fluid_out = [o for o in outs if o.startswith("tfmg:") and o not in tf_ids]
    kill = False
    if any(o in gone for o in outs):
        kill = True
    if t in ("tfmg:vat", "tfmg:distillation", "tfmg:industrial_blasting", "tfmg:hot_blast", "tfmg:casting",
             "tfmg:polarizing", "tfmg:winding", "createbigcannons:melting"):
        kill = True
    if rid in ("tfmg:crushing/galena", "tfmg:crushing/bauxite", "tfmg:crushing/lignite", "tfmg:crushing/copper_sulfate",
               "tfmg:compacting/bitumen", "tfmg:mixing/cooling_fluid", "tfmg:mixing/constantan",
               "tfmg:mixing/magnetic_alloy", "tfmg:mixing/n_semiconductor", "tfmg:mixing/p_semiconductor",
               "tfmg:mixing/napalm", "tfmg:mixing/thermite", "tfmg:mixing/copper_sulfate",
               "tfmg:mixing/asphalt_mixture", "tfmg:mixing/asphalt_mixture_from_slag", "tfmg:mixing/liquid_asphalt",
               "tfmg:crushing/sulfur"):
        kill = True
    if t.startswith("minecraft:") and "lithium" in json.dumps(r):
        kill = True
    if kill:
        disable(rid)
disable("tfmg:crafting/materials/concrete_hose")
# Wave 3: the sulfur deposit crushes to the one sulfur dust (gunpowder needs it); was 20% + 10% of TFMG's merged dust
put("tfmg/recipe/crushing/sulfur.json", {"type": "create:crushing", "ingredients": [{"item": "tfmg:sulfur"}],
    "results": [{"id": "chemlib:sulfur_dust", "count": 1}, {"id": "chemlib:sulfur_dust", "chance": 0.5}]})
# Wave 3 folds: the cinderblock and cinderflourblock items were one-use steps with no verb of their own
disable("tfmg:cinderblock_from_concrete_stonecutting")
disable("tfmg:compacting/cinderflourblock")
put("tfmg/recipe/crafting/materials/cinder_block.json", {"type": "minecraft:crafting_shaped", "category": "building",
    "pattern": ["BBB", "RCR", "BBB"], "key": {"B": {"item": "tfmg:concrete"}, "R": {"item": "tfmg:rebar"},
    "C": {"item": "tfmg:liquid_concrete_bucket"}}, "result": {"id": "tfmg:cinder_block", "count": 8}})
put("tfmg/recipe/crafting/materials/cinderflour_block.json", {"type": "minecraft:crafting_shaped", "category": "building",
    "pattern": ["BBB", "RCR", "BBB"], "key": {"B": {"item": "create:cinder_flour"}, "R": {"item": "tfmg:rebar"},
    "C": {"item": "minecraft:nether_wart_block"}}, "result": {"id": "tfmg:cinderflour_block", "count": 8}})
R("tfmg", "tfmg:cinderblock", "Cinderblock (item)", "item", 4, "folded", "cut", repl="tfmg:cinder_block",
  notes="wave 3 fold: concrete goes straight into the cinder block recipe")
R("tfmg", "tfmg:cinderflourblock", "Cinderflourblock (item)", "item", 4, "folded", "cut", repl="tfmg:cinderflour_block",
  notes="wave 3 fold: cinder flour goes straight into the cinderflour block recipe")  # hose cut: pour liquid concrete by bucket or spout
# R7: Create's experience nugget is cut; ore crushing keeps its ore and stone outputs only
for rid in ["tfmg:crushing/lead_ore", "tfmg:crushing/deepslate_lead_ore", "tfmg:crushing/nickel_ore", "tfmg:crushing/deepslate_nickel_ore"]:
    r = json.loads(json.dumps(J["tfmg"]["recipes"][rid]))
    r["results"] = [x for x in r["results"] if x.get("id") != "create:experience_nugget"]
    put("tfmg/recipe/" + rid.split(":")[1] + ".json", r)
# keep: coking, cast iron compacting, gunpowder, cement, concrete mixture, liquid concrete, limesand, dirt saltpeter,
# hardened planks, fireproof brick smelting, lead/nickel smelting and pressing (outputs unify)
put("tfmg/recipe/smelting/coal_coke_from_coal.json", {
    "type": "minecraft:smelting", "category": "misc", "cookingtime": 200, "experience": 0.0,
    "ingredient": {"item": "minecraft:coal"}, "result": {"id": "tfmg:coal_coke", "count": 1}})
# (wave 3: the dyed liquid concrete mixer recipes are gone; dye set concrete by hand)

# ---------------------------------------------------------------- Alloyed recipes
for rid in J["alloyed"]["recipes"]:
    if rid.startswith(("alloyed:forging/", "alloyed:mechanical_crafting/")):
        disable(rid)
for rid in ["alloyed:crafting/forge", "alloyed:mixing/bronze_ingot_x3", "alloyed:crafting/bronze_bell_from_vanilla_resources"]:
    disable(rid)
# The material table owns these recipes; do not maintain a second set of ratios here.
import importlib.util
_spec = importlib.util.spec_from_file_location("exile_materials", os.path.join(REPO, "tools/materials/materials.py"))
_materials = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(_materials)
_material_rows = json.loads(_materials.TABLE.read_text())["alloys"]
for _row in _material_rows:
    if _row["id"] in {"bronze"}:  # steel is IE's blast furnace (#797), no mixer recipe
        _ns, _path = _row["recipe_id"].split(":", 1)
        put(f"{_ns}/recipe/{_path}.json", _materials.recipe(_row))

# ---------------------------------------------------------------- Wave 2 (R9 and requests)
# R9 interim tin (sand milled to cassiterite) is cut: tin stone is placed by the ore pack now (#7).
R("chemlib", "recipe:chemlib:milling/cassiterite_from_sand", "Cassiterite from sand (interim tin)", "recipe", 1,
  "cut: tin stone is placed now (#7)", "cut", repl="exile_wilderness:cassiterite_ore", notes="R9 interim removed: the recipe file is deleted")
put("chemlib/recipe/smelting/tin_ingot_from_cassiterite.json", {
    "type": "minecraft:smelting", "category": "misc", "cookingtime": 200, "experience": 0.2,
    "ingredient": {"item": "chemlib:tin_oxide_dust"}, "result": {"id": "chemlib:tin_ingot", "count": 1}})
R("chemlib", "recipe:chemlib:smelting/tin_ingot_from_cassiterite", "Tin from cassiterite", "recipe", 1,
  "minecraft:furnace", "recipe", station="minecraft:furnace", skill="smithing")
R("chemlib", "mechanic:tin_ore", "Tin ore", "mechanic", 1, "exile-ores row tin: tin stone in stone, -16 to 80", "worldgen",
  notes="the real tin source (#7); the sand milling interim is cut")
# salt before Act 3: evaporate water in a heated basin
put("chemlib/recipe/mixing/salt_from_water.json", {
    "type": "create:mixing", "heat_requirement": "heated",
    "ingredients": [{"type": "neoforge:single", "fluid": "minecraft:water", "amount": 1000}],
    "results": [{"id": "chemlib:sodium_chloride_dust", "count": 1}]})
R("chemlib", "recipe:chemlib:mixing/salt_from_water", "Salt by evaporation", "recipe", 1, "create:mixer (heated)",
  "recipe", station="create:mechanical_mixer", skill="alchemy", notes="the one salt (c:dusts/salt) before Garnished's Act 3 chain")
# lithium from brine (#946, Ian 30 Nov): salt dissolved in water and boiled down hard; most salt comes back, a trace of
# lithium is left in the bitter liquor. The slow source before spodumene's bulk (Act 8, behind the tier-8 tool).
put("chemlib/recipe/mixing/lithium_from_brine.json", {
    "type": "create:mixing", "heat_requirement": "superheated",
    "ingredients": [{"type": "neoforge:single", "fluid": "minecraft:water", "amount": 1000}] + [{"tag": "c:dusts/salt"}] * 4,
    "results": [{"id": "chemlib:lithium_dust", "chance": 0.25}, {"id": "chemlib:sodium_chloride_dust", "count": 2}]})
R("chemlib", "recipe:chemlib:mixing/lithium_from_brine", "Lithium from brine", "recipe", 5, "create:mixer (superheated)",
  "recipe", station="create:mechanical_mixer", skill="alchemy",
  notes="#946: a bucket of water and four salt boiled down at a superheated mixer give two salt back and a 1 in 4 lithium dust; the slow lithium before spodumene (Act 8)")
# lye from wood ash (quark request), one way
put("chemlib/recipe/mixing/lye_from_ash.json", {
    "type": "create:mixing",
    "ingredients": [{"tag": "c:dusts/ash"}, {"tag": "c:dusts/ash"},
                    {"type": "neoforge:single", "fluid": "minecraft:water", "amount": 250}],
    "results": [{"id": "chemlib:potassium_hydroxide_dust", "count": 1}]})
R("chemlib", "recipe:chemlib:mixing/lye_from_ash", "Lye from wood ash", "recipe", 1, "create:mixer", "recipe",
  station="create:mechanical_mixer", skill="alchemy", notes="leach ash with water: the one lye recipe")
# late-tech request: Create crush steps for Celestech's ilmenite and spodumene (Act 8)
put("chemlib/recipe/crushing/ilmenite.json", {"type": "create:crushing", "processing_time": 250,
    "ingredients": [{"item": "celestech:ilmenite"}],
    "results": [{"id": "celestech:ilmenite_dust", "count": 1}, {"id": "celestech:ilmenite_dust", "chance": 0.5}]})
put("chemlib/recipe/crushing/spodumene.json", {"type": "create:crushing", "processing_time": 250,
    "ingredients": [{"item": "celestech:spodumene"}],
    "results": [{"id": "chemlib:lithium_dust", "count": 1}, {"id": "chemlib:lithium_dust", "chance": 0.5}]})
R("chemlib", "recipe:chemlib:crushing/ilmenite", "Crushed ilmenite", "recipe", 8, "create:crushing_wheel", "recipe",
  station="create:crushing_wheel", skill="smithing")
R("chemlib", "recipe:chemlib:crushing/spodumene", "Crushed spodumene", "recipe", 8, "create:crushing_wheel", "recipe",
  station="create:crushing_wheel", skill="smithing")
# R9 stand-ins for materials no mod registers yet
for key, name, act, std in [("resonium", "Resonium salts", 3, "minecraft:amethyst_shard"),
                            ("starglass", "Starglass", 1, "minecraft:glass"),
                            ("shardglass", "Shardglass", 2, "minecraft:tinted_glass")]:
    R("chemlib", f"mechanic:{key}_standin", f"{name} stand-in", "hook", act, f"exile_core:{key if key != 'resonium' else 'resonium_salts'}",
      "hook", mech="core-hook", notes=f"tags hold the planned Core id plus {std}; remove {std} from the tags when Core registers it")

# ---------------------------------------------------------------- Wave 3b: fan dyeing and splashing (frameworks)
# One colour framework: grid, cauldron, and in bulk the encased fan through dye fluid (Garnished's dye_blowing).
# Fan splashing clears the colour back to the base block.
TAGS = {}
for shape, base in [("concrete", True), ("concrete_slab", True), ("concrete_stairs", True), ("concrete_wall", True),
                    ("rebar_concrete", True), ("rebar_concrete_slab", True), ("rebar_concrete_stairs", True),
                    ("rebar_concrete_wall", True), ("caution_block", False)]:
    dyed = [f"tfmg:{c}_{shape}" for c in COLORS]
    TAGS[f"tfmg/tags/item/dyed/{shape}.json"] = {"replace": False, "values": [{"id": i, "required": False} for i in dyed]}
    TAGS[f"tfmg/tags/item/dyeable/{shape}.json"] = {"replace": False, "values":
        [{"id": i, "required": False} for i in dyed + ([f"tfmg:{shape}"] if base else [])]}
    for c in COLORS:
        put(f"tfmg/recipe/dye_blowing/{c}/{shape}.json", {"type": f"garnished:{c}_dye_blowing",
            "ingredients": [{"tag": f"tfmg:dyeable/{shape}"}], "results": [{"count": 1, "item": {"id": f"tfmg:{c}_{shape}"}}]})
    if base:
        put(f"tfmg/recipe/splashing/undye/{shape}.json", {"type": "create:splashing",
            "ingredients": [{"tag": f"tfmg:dyed/{shape}"}], "results": [{"id": f"tfmg:{shape}"}]})
FILES.update(TAGS)
R(T, "recipe:tfmg:dye_blowing/*", "Fan dyeing of TFMG concrete, rebar concrete and caution blocks", "recipe", 1,
  "encased fan through dye fluid", "recipe", station="create:encased_fan", skill="construction",
  notes="frameworks' one colour framework: 9 sets x 16 colours; any colour of a set to any other")
R(T, "recipe:tfmg:splashing/undye/*", "Fan splashing clears TFMG concrete colour", "recipe", 1,
  "encased fan through water", "recipe", station="create:encased_fan", notes="8 sets with an undyed base")

if __name__ == "__main__":
    # cut globs that later rows override are expanded to the ids they still win, so no checker reads a kept id as cut
    sys.path.insert(0, REPO + "/tools/progression")
    import build
    bidx = build.load_index(IDX)
    # an exact-id row must not be overridden by a later glob (tfmg:concrete_hose under tfmg:*concrete*): move it after
    isglob = lambda r: any(c in r["item"] for c in "*?[")
    moved, kept_rows = [], []
    for n, r in enumerate(ROWS):
        if not isglob(r) and ":" in r["item"] and not r["item"].startswith(build.PREFIXES) and any(
                isglob(q) and fnmatch.fnmatchcase(r["item"], q["item"]) for q in ROWS[n + 1:]):
            moved.append(r)
        else:
            kept_rows.append(r)
    ROWS[:] = kept_rows + moved
    exp = [set(build.expand(r["item"], bidx)) if ":" in r["item"] and not r["item"].startswith(("mob:", "recipe:", "mechanic:", "structure:", "loot:", "fluid:", "config:")) else None for r in ROWS]
    win = {}
    for n, e in enumerate(exp):
        for i in e or ():
            win[i] = n
    out = []
    for n, r in enumerate(ROWS):
        e = exp[n]
        if r["change"] == "cut" and e and any(c in r["item"] for c in "*?[") and any(win[i] != n for i in e):
            for i in sorted(i for i in e if win[i] == n):
                rr = dict(r); rr["item"] = i; out.append(rr)
        else:
            out.append(r)
    ROWS[:] = out
    last = {}
    for n, r in enumerate(ROWS):
        if not any(c in r["item"] for c in "*?["):
            last[r["item"]] = n
    ROWS[:] = [r for n, r in enumerate(ROWS) if any(c in r["item"] for c in "*?[") or last[r["item"]] == n]
    # a merge must point at a visible survivor: follow replaced_by through this family's own hidden ids
    final = {}
    for r in ROWS:
        if ":" in r["item"] and not r["item"].startswith(build.PREFIXES):
            for i in build.expand(r["item"], bidx):
                final[i] = r
    def visible(t, seen=()):
        r = final.get(t)
        if r is None or r["change"] not in ("hide", "merge", "cut") or t in seen:
            return t
        nxt = r.get("replaced_by", "")
        if not re.fullmatch(r"[a-z0-9_]+:[a-z0-9_/]+", nxt):
            return t
        return visible(nxt, seen + (t,))
    for r in ROWS:
        if r["change"] == "merge" and re.fullmatch(r"[a-z0-9_]+:[a-z0-9_/]+", r.get("replaced_by", "")):
            r["replaced_by"] = visible(r["replaced_by"])
    # write ledger
    with open(REPO + "/docs/progression/ledger/materials.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=COLS)
        w.writeheader()
        for r in ROWS:
            w.writerow(r)
    MINE = ("chemlib", "tfmg", "createmetallurgy", "alloyed", "create_mechanical_extruder", "create_diamond_factory",
            "createbb", "createmadlab", "createchromaticreturn", "better_material", "createoreexcavation", "c")
    other = {p: o for p, o in FILES.items() if p.split("/")[0] not in MINE}
    for p in sorted(other):
        print("other family's namespace, not written (see materials.md requests):", p)
    for p, o in FILES.items():
        if p in other:
            continue
        full = os.path.join(DP, p)
        os.makedirs(os.path.dirname(full), exist_ok=True)
        with open(full, "w", encoding="utf-8") as fh:
            json.dump(o, fh, indent=2)
            fh.write("\n")
    print(len(ROWS), "rows;", len(FILES), "files")
