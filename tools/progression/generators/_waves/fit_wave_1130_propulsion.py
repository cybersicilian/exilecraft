#!/usr/bin/env python3
"""Fit Create Propulsion: Simulated (Ian, 30 Nov 2026) into the vehicles family. Safe to re-run.

    python3 -I tools/progression/generators/_waves/fit_wave_1130_propulsion.py --index DIR

DIR is a content index holding createpropulsion-*.json (tools/progression/index_jars.py). Writes the recipe rules, two
replacement recipes, Oritech diesel as a thruster fuel, the platinum ore features off, the vehicles ledger rows, the
matrix entry, and fit_wave_1130_propulsion.json beside this file (every file written, for staging by path).

The calls are in docs/progression/design-calls-mod-wave-1130.md. In short, Propulsion is thrust without rotation on
Sable ships, one verb per thruster:
  - Solid fuel thruster (Act 4): burns the fuel table's solid fuels, on or off. Liquid thruster and its oxidizer
    multiblock (Act 5): pumped liquid fuel, throttled by an analog signal. Liquid vector thruster (Act 5): the nozzle
    yaws and pitches. Ion thruster (Act 7): thrust from electricity, no fuel. Vector thruster and the vector core
    (Act 8): ion vectoring, and thrust through the centre of mass. RCS thrusters and hydrazine (Act 9, with
    Cosmonautics): fuel-free attitude jets, so they wait for space (rule 5, free power).
  - Copycat wings (Act 4): lift from forward speed, any block's look. Hush kit, redstone converter and lidar (Act 4)
    are the cockpit's small parts.
  - Platinum is ChemLib's (Act 8): Propulsion's ore, raw and crushed metal, ingot, nugget, sheet and blocks merge, its
    ore features are off, and its two early platinum sources (gold washing, scorchia crushing) are gone.
  - Cut, each for the pack's own way: turpentine and pine resin (biodiesel), the stirling engine and its two burners
    (steam and diesel engines), the coral generator (the pack's generators), the hydropump (mechanical pump), cables
    (the pack's wiring), the redstone transmission (rotation speed controller), platinum pipes, tanks and vessels
    (Create's, at twice the number). Creative thrusters and the contraption tools (toolgun, super bucket, cloner,
    mover, remover, auto glue, assembler stick, gauge) are creative-only and hidden; so are the items with no recipe.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger is kept by hand now. A run on 30 Nov changed 2 files (4+/8- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger"), "generators/_waves/fit_wave_1130_propulsion.py")
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import fit_wave_1129d as w  # noqa: E402  (write, write_ledger, write_matrix, write_rules, row, cut_row, sub, take)

DP, LEVEL = w.DP, w.LEVEL
REPORT = os.path.join(HERE, "fit_wave_1130_propulsion.json")
NS = "createpropulsion"
BENCH = "exile:engineering_bench"
FAMILY = "vehicles"

# id suffix -> (act, gate text, notes). Engineering at the act's level, at the engineering bench.
KEEP = {
    "solid_fuel_thruster": (4, "Engineering 22; Create sheets and a chute", "Keep. Verb: thrust from burnt solid fuel, "
                            "on or off. Burns the fuel table's solids; wrench the hatch to pull fuel from containers "
                            "behind it"),
    "copycat_wing": (4, "Engineering 22; zinc at the stonecutter", "Keep. Verb: lift from forward speed (fixed-wing "
                     "flight), in any block's look. Wider and symmetric wings are its shapes"),
    "symmetric_copycat_wing": (4, "Engineering 22; from a copycat wing", "Keep: the copycat wing's symmetric shape"),
    "copycat_wing_8": (4, "Engineering 22; from copycat wings", "Keep: the 8 m copycat wing. No recipe: sneak-use a "
                       "copycat wing on a placed one and it widens 4 to 8 to 12 m, using up the wing in hand"),
    "copycat_wing_12": (4, "Engineering 22; from copycat wings", "Keep: the 12 m copycat wing (widened, as the 8 m)"),
    "symmetric_copycat_wing_8": (4, "Engineering 22; from copycat wings", "Keep: symmetric 8 m shape (widened, as the "
                                 "8 m)"),
    "symmetric_copycat_wing_12": (4, "Engineering 22; from copycat wings", "Keep: symmetric 12 m shape (widened)"),
    "hush_kit": (4, "Engineering 22; iron sheet and wool", "Keep: muffles one thruster by 70%"),
    "redstone_converter": (4, "Engineering 22", "Keep. Verb: maps a signal's strength onto another (a throttle curve "
                           "for thrusters). No other block in the pack remaps analog strength"),
    "lidar": (4, "Engineering 22; tinted glass, optical sensors, a precision mechanism, brass sheets, a redstone link",
              "Keep. Verb: a 64-block rangefinder that gives a signal on a hit (landing, docking, collision). Recipe "
              "rewritten: brass sheets for platinum (brass is the precision metal) and a redstone link for the cut "
              "cable relay"),
    "thruster": (5, "Engineering 30; a fluid tank and a portable fluid interface", "Keep. Verb: throttled thrust "
                 "(analog signal) from piped liquid fuel: Diesel Generators' biodiesel, ethanol and plant oil, "
                 "Oritech's diesel (thruster_fuels)"),
    "liquid_vector_thruster": (5, "Engineering 30; a thruster and a gyroscopic mechanism", "Keep. Verb: the nozzle "
                               "yaws and pitches (thrust vectoring) on liquid fuel"),
    "oxidizer": (5, "Engineering 30; mixed from nether wart, iron and water", "Keep: stabilizes and feeds the large "
                 "multiblock thrusters, the oxidizer's one job"),
    "oxidizer_bucket": (5, "Engineering 30", "Keep: oxidizer's bucket"),
    "ion_thruster": (7, "Engineering 46; brass, sturdy sheets, a redstone magnet", "Keep. Verb: thrust from "
                     "electricity (J), no fuel. Act 7 with Oritech's power"),
    "vector_thruster": (8, "Engineering 55; platinum sheets, an ion thruster, a gyroscopic mechanism", "Keep. Verb: "
                        "ion thrust vectoring. Platinum is the electrode metal (material-roles)"),
    "vector_core": (8, "Engineering 55; levitite blend in sequenced assembly", "Keep. Verb: a thruster pushes from the "
                    "ship's centre of mass, so its thrust never twists the ship. Wears with thrust; mended with a "
                    "gyroscopic mechanism"),
    "unfinished_vector_core": (8, "Sequenced assembly step", "Keep: the vector core's assembly step"),
    "rcs_thruster": (9, "Engineering 65; with Cosmonautics", "Keep. Verb: four fixed attitude jets that need no fuel or "
                     "power. Free thrust waits for space (rule 5)"),
    "single_rcs_thruster": (9, "Engineering 65; with Cosmonautics", "Keep: one RCS nozzle"),
    "hydrazine": (9, "Engineering 65; mixed from water, redstone and blaze powder", "Keep: pumped into an RCS "
                  "thruster's base, it boosts the jets. Toxic. The pack's only hydrazine: ChemLib has none (rule 7)"),
    "hydrazine_bucket": (9, "Engineering 65", "Keep: hydrazine's bucket"),
    "platinum_casing": (8, "Engineering 55; a platinum sheet on a log", "Keep: the casing of Act 8 propulsion builds"),
    "striped_platinum_casing": (8, "Stonecut from platinum casing", "Keep: platinum casing look"),
    "barred_platinum_casing": (8, "Stonecut from platinum casing", "Keep: platinum casing look"),
    "reinforced_platinum_casing": (8, "Stonecut from platinum casing", "Keep: platinum casing look"),
}
MERGE = {"platinum_ingot": "#c:ingots/platinum (ChemLib)", "platinum_nugget": "#c:nuggets/platinum (ChemLib)",
         "platinum_sheet": "#c:plates/platinum", "platinum_block": "#c:storage_blocks/platinum",
         "raw_platinum": "#c:raw_materials/platinum", "raw_platinum_block": "#c:storage_blocks/raw_platinum",
         "crushed_raw_platinum": "create:crushed_raw_platinum"}
CUT = {
    "platinum_ore": ("exile_ores platinum", "Ore generation is exile-ores' (#937); its features are off"),
    "deepslate_platinum_ore": ("exile_ores platinum", "As platinum ore"),
    "turpentine": ("createdieselgenerators:biodiesel", "A third liquid biofuel (as Create Biomass's): thrusters burn "
                   "biodiesel"),
    "turpentine_bucket": ("createdieselgenerators:biodiesel", "As turpentine"),
    "pine_resin": ("createdieselgenerators:biodiesel", "Only turpentine used it"),
    "stirling_engine": ("create:steam_engine; createdieselgenerators:diesel_engine", "Rotation from heat is the steam "
                        "engine's; from fuel, the diesel engine's"),
    "solid_burner": ("create:blaze_burner; createdieselgenerators:burner", "Only the stirling engine used it"),
    "liquid_burner": ("createdieselgenerators:burner", "Only the stirling engine used it"),
    "coral_generator": ("the pack's generators (create-power family)", "A generator from a new fuel; fuels are the one "
                        "fuel table's"),
    "coral": ("the pack's generators", "The coral generator's fuel"),
    "coral_bucket": ("the pack's generators", "As coral"),
    "hydropump": ("create:mechanical_pump", "A pump on FE instead of rotation: the same job by another system"),
    "cable": ("the pack's wiring (docs/wiring-conduits.md)", "Power and signal cables are the wiring family's"),
    "cable_hub": ("the pack's wiring", "As cable"),
    "cable_relay": ("the pack's wiring", "As cable"),
    "cable_spool": ("the pack's wiring", "As cable"),
    "redstone_transmission": ("create:rotation_speed_controller", "Slows a shaft by signal: the speed controller's "
                              "job, set by hand or by a computer"),
    "platinum_pipe": ("create:fluid_pipe", "A pipe with a bigger number (rule 2)"),
    "glass_platinum_pipe": ("create:fluid_pipe", "As platinum pipe"),
    "platinum_fluid_tank": ("create:fluid_tank", "Twice a tank's capacity is a number (rule 2)"),
    "platinum_fluid_vessel": ("create:fluid_tank", "As platinum fluid tank"),
}
HIDE_CREATIVE = ["creative_thruster", "creative_vector_thruster", "toolgun", "super_bucket", "assembler_stick",
                 "auto_glue", "glued_contraption_mover", "glued_contraption_cloner", "contraption_remover",
                 "assembly_gauge"]
# Registered in 2.0 with no recipe and no other way in (legacy wings, tilt adapters).
HIDE_NO_RECIPE = ["wing", "symmetric_wing", "tempered_wing", "tilt_adapter", "advanced_tilt_adapter"]
# Item models that ship with no item behind them in 2.0 (checked in the jar's registries, #1050).
NOT_REGISTERED = ["reaction_wheel", "optical_lens", "focus_lens", "fluid_lens", "invisibility_lens",
                  "unfinished_lens", "propulsion_core/depleted_core", "propulsion_core/depleted_ring1",
                  "propulsion_core/depleted_ring2", "propulsion_core/ring1", "propulsion_core/ring2"]
# Early platinum sources and the cut items' recipes. Outputs of cut items are removed by remove_outputs.
REMOVE = ["createpropulsion:crushing/scorchia", "createpropulsion:crushing/spruce_log",
          "createpropulsion:mixing/turpentine", "createpropulsion:mixing/coral",
          "createpropulsion:crushing/platinum_ore", "createpropulsion:crushing/deepslate_platinum_ore",
          "createpropulsion:smelting/platinum_ingot_from_platinum_ore",
          "createpropulsion:smelting/platinum_ingot_from_deepslate_platinum_ore",
          "createpropulsion:blasting/platinum_ingot_from_platinum_ore",
          "createpropulsion:blasting/platinum_ingot_from_deepslate_platinum_ore",
          "create:crushing/platinum_ore"]
ORE_FEATURES = ["add_ore_platinum", "add_ore_platinum_buried", "add_ore_platinum_large", "add_ore_platinum_medium"]
CREATE_IF = [{"type": "neoforge:mod_loaded", "modid": NS}, {"type": "neoforge:mod_loaded", "modid": "create"}]


def jar(idx):
    for f in sorted(os.listdir(idx)):
        if f.startswith(NS) and f.endswith(".json"):
            return json.load(open(os.path.join(idx, f), encoding="utf-8"))
    sys.exit(f"no {NS}*.json in {idx}")


def rows_for(d):
    known, rows = set(w.ids(d)), []
    rid = lambda p: f"{NS}:{p}"  # noqa: E731

    def name(p):
        return w.name_of(d, NS, rid(p)) or p.replace("_", " ").replace("/", " ").capitalize()

    def kind(p):
        return "fluid" if p in ("oxidizer", "hydrazine", "turpentine", "coral") else w.kind_of(d, rid(p))

    for p, (act, gate, notes) in KEEP.items():
        rows.append(w.row(NS, rid(p), name(p), kind(p), act, gate, BENCH, "engineering", LEVEL[act],
                          change="gate" if act > 4 else "keep", mech="datapack", notes=notes))
    for p, rb in MERGE.items():
        rows.append(w.row(NS, rid(p), name(p), w.kind_of(d, rid(p)), 8, "Act material", change="merge",
                          mech="datapack", rb=rb, notes="One item per element (Almost Unified; ChemLib's survives)"))
    for p, (rb, why) in CUT.items():
        rows.append(w.cut_row(NS, rid(p), name(p), kind(p), rb, why))
    for p in HIDE_CREATIVE:
        rows.append(w.row(NS, rid(p), name(p), w.kind_of(d, rid(p)), 0, "Creative only", change="hide",
                          mech="datapack", notes="No survival recipe; the super bucket copies fluids and the cloner "
                          "copies ships, so neither may ever get one (rule 5)"))
    for p in HIDE_NO_RECIPE:
        rows.append(w.row(NS, rid(p), name(p), w.kind_of(d, rid(p)), 0, "No recipe ships", change="hide",
                          mech="datapack", notes="Unobtainable upstream: registered, but no recipe, loot or other "
                          "way in ships"))
    for p in NOT_REGISTERED:
        rows.append(w.row(NS, rid(p), name(p), w.kind_of(d, rid(p)), 0, "Not in the game", change="hide",
                          mech="datapack", notes="Only a model ships: 2.0 registers no such item, so there is "
                          "nothing to obtain or gate"))
    rows.append(w.row(NS, "mechanic:createpropulsion:atmospheres", "Air density by dimension", "mechanic", 4,
                      "Data: sable/dimension_physics", notes="Keep. Air pressure is Sable's (dimension_physics; the "
                      "pack ships none, so Sable's defaults hold). Propulsion's minecraft/atmospheres files are read "
                      "by nothing in 2.0. Thrusters ignore pressure (useAtmosphericPressure is off by default)"))
    covered = {r["item"] for r in rows}
    missing = sorted(known - covered)
    if missing:
        sys.exit(f"ids with no row: {missing}")
    return rows


def write_data():
    w.write_rules(NS, remove=REMOVE, outputs_=[f"{NS}:{p}" for p in list(CUT) + HIDE_CREATIVE])
    for f in ORE_FEATURES:
        w.write(os.path.join(DP, NS, "neoforge/biome_modifier", f + ".json"), {"type": "neoforge:none"})
    # Create's gold washing, as Create ships it: Propulsion's copy adds a 5% platinum nugget (Act 8 metal at Act 1).
    w.write(os.path.join(DP, "create/recipe/splashing/crushed_raw_gold.json"), {
        "type": "create:splashing", "ingredients": [{"item": "create:crushed_raw_gold"}],
        "results": [{"count": 9, "id": "minecraft:gold_nugget"}, {"chance": 0.5, "id": "minecraft:quartz"},
                    {"chance": 0.25, "id": "chemlib:silver_nugget"}]})  # silver: #1078
    w.write(os.path.join(DP, NS, "recipe/crafting/lidar.json"), {
        "type": "exile_core:shaped", "category": "redstone",
        "key": {"G": {"item": "minecraft:tinted_glass"}, "S": {"item": "simulated:optical_sensor"},
                "M": {"item": "create:precision_mechanism"}, "P": {"tag": "c:plates/brass"},
                "R": {"item": "create:redstone_link"}},
        "pattern": ["GSG", "SMS", "PRP"], "result": {"count": 1, "id": f"{NS}:lidar"},
        "neoforge:conditions": CREATE_IF + [{"type": "neoforge:mod_loaded", "modid": "simulated"}]})
    # Diesel Generators' fuels are built in; Oritech's diesel (the one diesel, ruling R1) is not.
    w.write(os.path.join(DP, NS, "thruster_fuels/oritech_diesel.json"),
            {"fluid": "oritech:still_diesel", "thrust_multiplier": 1.25, "consumption_multiplier": 0.8})


def write_matrix():
    w.write_matrix(FAMILY, NS, {"name": "Create Propulsion: Simulated", "subsystems": {
        "thrusters": w.sub("Thrusters", "move", 4,
                           "Thrust without rotation on Sable ships: solid fuel (4), throttled liquid fuel and "
                           "vectoring (5), electric (7), ion vectoring and the vector core (8), fuel-free RCS (9).",
                           [w.take("aeronautics:airships", "host", "the assembled ship it pushes"),
                            w.take("createdieselgenerators:fuels", "fluid", "biodiesel, ethanol and plant oil"),
                            w.take("oritech:oil", "fluid", "diesel, a richer fuel", optional=True),
                            w.take("oritech:power", "power", "J for the ion thrusters", optional=True),
                            w.take("rocketnautics:space", "host", "RCS attitude jets in vacuum", optional=True),
                            w.take("exile_core:skills", "gate", "Engineering 22 to 65")],
                           leaf="motion: nothing is made from it"),
        "wings": w.sub("Copycat wings", "move", 4, "Lift from forward speed, in any block's look.",
                       [w.take("aeronautics:airships", "host", "the ship they lift")],
                       leaf="motion: nothing is made from it"),
        "cockpit": w.sub("Lidar, converter, hush kit", "move", 4,
                         "A rangefinder signal, a throttle curve, a quieter thruster.",
                         [w.take("create:signals", "hook", "redstone links and analog signals")],
                         leaf="control: nothing is made from it")}})


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[2].strip()); return 2
    d = jar(argv[argv.index("--index") + 1])
    w.WRITTEN.clear()
    rows = rows_for(d)
    w.write_ledger(FAMILY, rows, {NS})
    write_data()
    write_matrix()
    json.dump({"written": sorted(set(w.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(json.dumps({"rows": len(rows)}), "report", os.path.relpath(REPORT, w.ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
