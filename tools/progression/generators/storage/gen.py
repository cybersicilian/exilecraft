#!/usr/bin/env python3
"""Storage family generator: ledger rows, data pack files, configs and Core data for the storage mods.
Run: python3 tools/progression/generators/storage/gen.py  (writes the ledger, data pack and Core data; idempotent).
Configs in pack/config are hand-written, not generated."""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/storage.csv is kept by hand now. A run on 30 Nov changed 600 files (424+/1489- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/storage.csv"), "generators/storage/gen.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import CONTENT_INDEX as _IDX, REPO as _REPO  # noqa: E402  (#1042)
import csv, json, os, re, fnmatch

IDX = _IDX
ROOT = _REPO
DP = ROOT + "/datapacks/exile-progression/data"
CORE = ROOT + "/mods/exile-core/src/main/resources/data/exile_core/exile"
JARS = ["appliedenergistics2-19.2.20", "ExtendedAE-1.21-2.2.43-neoforge", "megacells-4.11.0", "ae2wtlib-19.5.1",
        "StorageDrawers-neoforge-1.21.1-13.11.4", "sophisticatedbackpacks-1.21.1-3.26.23.2263",
        "sophisticatedcore-1.21.1-1.5.43.2504", "toms_storage-1.21-2.4.2"]
MINE = {"ae2", "ae2wtlib", "megacells", "extendedae", "storagedrawers", "sophisticatedbackpacks", "sophisticatedcore",
        "toms_storage", "createcontraptionterminals", "curios", "polymorph"}
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75, 11: 85}

R, LANG, IDS, LOOT = {}, {}, set(), {}
def walk(d):
    yield d
    for s in d.get("jarjar", {}).values():
        yield from walk(s)
for j in JARS:
    for d in walk(json.load(open(f"{IDX}/{j}.json"))):
        R.update(d.get("recipes", {}))
        LANG.update(d.get("lang", {}))
        LOOT.update(d.get("loot_tables", {}))
        IDS.update(d.get("items", []) + d.get("blocks", []))
        for k in d.get("lang", {}):
            p = k.split(".")
            if p[0] in ("item", "block") and len(p) == 3:
                IDS.add(p[1] + ":" + p[2])

def name(i):
    ns, p = i.split(":", 1)
    return LANG.get(f"item.{ns}.{p}") or LANG.get(f"block.{ns}.{p}") or ""

FALSE = {"neoforge:conditions": [{"type": "neoforge:false"}]}
WRITTEN = {}
def write(path, obj):
    full = os.path.join(DP, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    WRITTEN[path] = obj

def rpath(rid):
    ns, p = rid.split(":", 1)
    return f"{ns}/recipe/{p}.json"

REPLACED, REMOVED = set(), set()
def put(rid, obj, new=False):
    assert new or rid in R, rid
    assert rid.split(":")[0] in MINE, rid
    write(rpath(rid), obj)
    REPLACED.add(rid)
def remove(rid):
    assert rid in R, rid
    if rid in REPLACED:
        return
    write(rpath(rid), FALSE)
    REMOVED.add(rid)

def T(t): return {"tag": t}
def I(i): return {"item": i}

# ------------------------------------------------------------------ rows
ROWS = []
DEFACT = {"ae2": 7, "extendedae": 8, "megacells": 8, "ae2wtlib": 9, "storagedrawers": 3, "sophisticatedbackpacks": 1,
          "sophisticatedcore": 1, "toms_storage": 0}
INTERNAL = []
def row(mod, item, act, gate, change, station="", skill="", level=None, mechanism="", replaced_by="", notes="", kind="", nm=None):
    if change in ("hide", "merge") and str(act) == "-":
        act = DEFACT[mod]
    if gate == "-" or gate in ("cut", "merge", "hide", "config", "loot"):
        gate = {"cut": "Cut", "merge": "Merged into its replacement", "hide": "Hidden: not offered", "config": "Switched off in config",
                "loot": "Loot table emptied"}.get(gate, gate)
    if level is None and skill and str(act).isdigit():
        level = LV[int(act)]
    if nm is None:
        nm = name(item) if ":" in item and "*" not in item and not item.startswith(("mob:", "structure:", "loot:", "recipe:", "mechanic:", "biome:", "dimension:")) else ""
    if not mechanism:
        mechanism = {"keep": "none", "gate": "datapack", "recipe": "datapack", "cut": "datapack", "merge": "datapack",
                     "hide": "datapack", "loot": "datapack", "retag": "datapack", "config": "config", "hook": "core-hook",
                     "worldgen": "datapack"}[change]
    ROWS.append(dict(mod=mod, item=item, name=nm, kind=kind, act=str(act), gate=gate, station=station, skill=skill,
                     level=str(level or ""), change=change, mechanism=mechanism, replaced_by=replaced_by, notes=notes))

CUT = set()  # ids whose recipes all go (cut, merge, hide)
def gone(ids):
    for i in ids:
        CUT.add(i)

def ids(glob_):
    return sorted(i for i in IDS if fnmatch.fnmatchcase(i, glob_))

# ================================================================== AE2
EB, ENG = "exile:engineering_bench", "engineering"
A7 = "AE2 parts: certus and fluix (Act 7 growth) and processors from the Act 7 inscriber"
row("ae2", "ae2:*", 7, A7, "keep", EB, ENG, kind="item", notes="Default for AE2; rows below override")
# decor
for g in ["ae2:quartz_block", "ae2:quartz_slab", "ae2:quartz_stairs", "ae2:quartz_wall", "ae2:quartz_bricks", "ae2:quartz_brick_*",
          "ae2:quartz_pillar*", "ae2:cut_quartz_*", "ae2:smooth_quartz_*", "ae2:chiseled_quartz_*", "ae2:fluix_block",
          "ae2:fluix_slab", "ae2:fluix_stairs", "ae2:fluix_wall", "ae2:quartz_glass", "ae2:quartz_vibrant_glass"]:
    row("ae2", g, 7, "Certus or fluix (Act 7) at the masonry table", "keep", "exile:masonry_table", "construction", kind="block",
        notes="Decor family of certus and fluix")
row("ae2", "ae2:*sky_stone*", 1, "Sky stone from the Starfall craters (AE2 meteorites until the craters land)", "keep",
    "exile:masonry_table", "construction", kind="block", notes="Decor; sky stone chests hold non-placeables only (chest rule)")
row("ae2", "ae2:sky_dust", 7, "Sky stone ground in the Act 7 inscriber", "keep", EB, ENG)
row("ae2", "ae2:sky_stone_tank", "-", "cut", "cut", replaced_by="create:fluid_tank", notes="Fluid storage is Create tanks (one fluid system)")
row("ae2", "ae2:mysterious_cube", 1, "Found in Starfall craters (AE2 meteorites until then); drops the four inscriber presses",
    "hook", mechanism="core-hook", notes="Presses are found at Act 1, used from Act 7. Frontier's Starfall crater must place it")
for p in ["calculation", "engineering", "logic"]:
    row("ae2", f"ae2:{p}_processor_press", 1, "Found in a Starfall crater cube; copied in the Act 7 inscriber", "keep", EB, ENG, level=46)
row("ae2", "ae2:silicon_press", 1, "Found in a Starfall crater cube; copied in the Act 7 inscriber", "keep", EB, ENG, level=46)
row("ae2", "structure:ae2:meteorite", 0, "World generation: AE2 meteorites spawn in every ring", "hook", kind="structure",
    mechanism="core-hook", replaced_by="Exile Frontier Starfall craters",
    notes="Keep until Frontier's crater places sky stone, the press cube and no budding certus; then empty #ae2:has_meteorites")
# certus line
row("ae2", "ae2:*budding_quartz", 7, "Seeded by a Nether Star in Liquid Resonance; meteorites still carry one until the Starfall craters replace them",
    "recipe", EB, ENG, notes="New ae2:transform/budding_certus_from_nether_star; budding steps now need Liquid Resonance (#c:experience) instead of water")
row("ae2", "ae2:*quartz_bud", 7, "Grows on budding certus (Act 7)", "keep", kind="block")
row("ae2", "ae2:quartz_cluster", 7, "Grows on budding certus (Act 7); mined for Mining XP", "keep", "", "mining")
row("ae2", "ae2:certus_quartz_crystal", 7, "Budding certus clusters, or charged certus with certus dust in Liquid Resonance", "recipe", EB, ENG,
    notes="Certus grown in Resonance-charged water (materials.md)")
row("ae2", "ae2:charged_certus_quartz_crystal", 7, "The Act 7 charger (steel and nickel), powered by FE", "gate", "ae2:charger", ENG)
row("ae2", "ae2:certus_quartz_dust", 7, "Act 7 inscriber", "keep", EB, ENG)
row("ae2", "ae2:silicon", 7, "Quartz blend (quartz, carbon, sand) reduced in a furnace (ExtendedAE recipe)", "recipe", EB, ENG,
    notes="AE2's certus-dust smelting removed: one silicon recipe, SiO2 + C (materials family may move it)")
row("ae2", "mechanic:certus_growth_in_liquid_resonance", 7, "Item transforms in a Liquid Resonance pool", "recipe", kind="mechanic",
    notes="ae2:transform circumstance changed from water to the fluid tag #c:experience (Liquid Resonance); fluix stays in water")
# key machines
row("ae2", "ae2:inscriber", 7, "Steel (Act 4) and nickel (Act 7) at the engineering bench", "gate", EB, ENG,
    notes="The AE2 gate: every processor goes through it")
row("ae2", "ae2:charger", 7, "Steel and nickel (Act 7); FE from the Oritech network", "gate", EB, ENG)
row("ae2", "ae2:controller", 7, "A Nether Star (the Wither, Act 7)", "gate", EB, ENG, notes="Boss core gates the controller (whats-in-the-pack)")
row("ae2", "ae2:condenser", 8, "Platinum (Act 8, Hardmode)", "gate", EB, ENG, notes="Matter condensing is Hardmode")
row("ae2", "ae2:matter_ball", 8, "Matter condenser (Act 8)", "keep", EB, ENG)
row("ae2", "ae2:singularity", 8, "Matter condenser (Act 8)", "keep", EB, ENG)
row("ae2", "ae2:quantum_entangled_singularity", 9, "Singularity and ender dust in an explosion", "keep", EB, ENG)
row("ae2", "ae2:quantum_ring", 9, "Prometheum (Act 9, Second Starfall)", "gate", EB, ENG)
row("ae2", "ae2:quantum_link", 9, "Fluix pearls and quartz glass; useless without the Act 9 rings", "keep", EB, ENG)
row("ae2", "ae2:wireless_receiver", 9, "Prometheum (Act 9)", "gate", EB, ENG, notes="Gates every wireless terminal, access point and ExtendedAE connector")
for i in ["ae2:wireless_access_point", "ae2:wireless_booster", "ae2:wireless_terminal", "ae2:wireless_crafting_terminal"]:
    row("ae2", i, 9, "Wireless receiver (Act 9)", "keep", EB, ENG)
row("ae2", "ae2:spatial_*", 9, "Spatial IO port needs prometheum (Act 9): dimensional storage of real blocks", "keep", EB, ENG)
row("ae2", "ae2:spatial_io_port", 9, "Prometheum (Act 9)", "gate", EB, ENG)
row("ae2", "ae2:spatial_anchor", "-", "cut", "cut", replaced_by="exile_commons:outpost_deed", notes="Chunk loading is towns and Outpost Deeds only")
row("ae2", "dimension:ae2:spatial_storage", 9, "Spatial IO (Act 9)", "keep", kind="dimension")
# power
row("ae2", "ae2:crank", "-", "cut", "cut", replaced_by="ae2:energy_acceptor", notes="AE2 runs on the one FE network")
row("ae2", "ae2:vibration_chamber", "-", "cut", "cut", replaced_by="ae2:energy_acceptor", notes="Fuel generators are Oritech's (one FE network, one fuel table)")
row("ae2", "ae2:crystal_resonance_generator", "-", "cut", "cut", replaced_by="ae2:energy_acceptor", notes="Free power; FE comes from Oritech")
row("ae2", "ae2:creative_energy_cell", "-", "cut", "cut", replaced_by="ae2:energy_cell", notes="Creative only")
row("ae2", "ae2:creative_storage_cell", "-", "cut", "cut", replaced_by="ae2:item_storage_cell_4k", notes="Creative only")
row("ae2", "ae2:energy_acceptor", 7, A7, "keep", EB, ENG, notes="Takes FE from the Oritech cable network")
row("ae2", "ae2:fe_p2p_tunnel", "-", "cut", "cut", replaced_by="oritech energy cables", notes="FE transport is Oritech cables; attunement tag emptied")
row("ae2", "ae2:fluid_p2p_tunnel", "-", "cut", "cut", replaced_by="create:fluid_pipe", notes="Fluids move in Create pipes; attunement tag emptied")
row("ae2", "recipe:ae2:p2p_attunements", 7, "Attuning an ME P2P tunnel", "retag", kind="recipe",
    notes="#ae2:p2p_attunements/fe_p2p_tunnel and fluid_p2p_tunnel replaced with empty lists; capability attunement still needs a hook")
# cells
row("ae2", "ae2:item_storage_cell_1k", 7, A7, "keep", EB, ENG, notes="Verb: networked storage. Holds non-placeables only (hook)")
row("ae2", "ae2:portable_item_cell_1k", 7, A7, "keep", EB, ENG, notes="Verb: a network in your pocket; non-placeables only")
row("ae2", "ae2:cell_component_4k", 7, "Resonium salts (Act 3) replace the redstone", "recipe", EB, ENG, notes="The Resonium component")
row("ae2", "ae2:item_storage_cell_4k", 7, "Resonium component", "hook", EB, ENG, mechanism="core-hook",
    notes="The Resonium cell: verb = holds placeable blocks (Core: every other cell refuses blocks)")
row("ae2", "ae2:portable_item_cell_4k", 7, "Resonium component", "keep", EB, ENG, notes="Portable Resonium cell, holds blocks")
row("ae2", "ae2:fluid_storage_cell_1k", 7, A7, "keep", EB, ENG, notes="Verb: fluids (mB)")
row("ae2", "ae2:portable_fluid_cell_1k", 7, A7, "keep", EB, ENG)
for kind_ in ["item_storage_cell", "portable_item_cell"]:
    for t in ["16k", "64k", "256k"]:
        row("ae2", f"ae2:{kind_}_{t}", "-", "merge", "merge", replaced_by=f"ae2:{kind_}_4k", notes="Bytes only (verbs rule)")
for kind_ in ["fluid_storage_cell", "portable_fluid_cell"]:
    for t in ["4k", "16k", "64k", "256k"]:
        row("ae2", f"ae2:{kind_}_{t}", "-", "merge", "merge", replaced_by=f"ae2:{kind_}_1k", notes="Bytes only (verbs rule)")
for t in ["16k", "64k", "256k"]:
    row("ae2", f"ae2:cell_component_{t}", "-", "merge", "merge", replaced_by="ae2:cell_component_4k", notes="Bytes only")
for t in ["4k", "16k", "64k", "256k"]:
    row("ae2", f"ae2:{t}_crafting_storage", "-", "merge", "merge", replaced_by="ae2:1k_crafting_storage",
        notes="CPU size grows by building more 1k blocks (space is the cost)")
row("ae2", "mechanic:ae2_blocks_only_in_resonium_cells", 7, "Resonium cell (4k)", "hook", kind="mechanic",
    notes="Core: cells other than the Resonium cell refuse placeable blocks; storage buses on stockpiles and storehouses (design 'Storage')")
row("ae2", "ae2:annihilation_plane", 7, A7, "hook", EB, ENG, mechanism="core-hook", notes="Broken blocks only into Resonium cells or onto a stockpile bus")
row("ae2", "ae2:crafting_terminal", 7, A7, "hook", EB, ENG, mechanism="core-hook",
    notes="Its grid should follow exile-rules CraftGrid like the backpack (#96); menu allowed (AE2)")
row("ae2", "ae2:molecular_assembler", 7, A7, "hook", EB, ENG, mechanism="core-hook",
    notes="One pattern system with mechanical crafters and Oritech assemblers (audit row 'Automation')")
# gear and toys
for t in ["certus_quartz", "nether_quartz", "fluix"]:
    for k in ["axe", "hoe", "pickaxe", "shovel", "sword"]:
        row("ae2", f"ae2:{t}_{k}", "-", "cut", "cut", replaced_by="Tinkers' tools (tconstruct)", notes="Gear rule 6", kind="item")
row("ae2", "ae2:fluix_upgrade_smithing_template", "-", "cut", "cut", replaced_by="Tinkers' tools (tconstruct)", notes="Gear rule 6")
row("ae2", "ae2:*_wrench", "-", "cut", "cut", replaced_by="create:wrench", notes="AE2 accepts any #c:tools/wrench")
row("ae2", "ae2:nether_quartz_cutting_knife", "-", "merge", "merge", replaced_by="ae2:certus_quartz_cutting_knife", notes="One knife")
row("ae2", "ae2:certus_quartz_cutting_knife", 7, A7, "keep", EB, ENG, notes="A crafting tool (cable anchors, name press), not gear")
row("ae2", "ae2:charged_staff", "-", "cut", "cut", replaced_by="Tinkers' weapons", notes="Gear rule 6")
row("ae2", "ae2:matter_cannon", "-", "cut", "cut", replaced_by="Tinkers' weapons; createbigcannons", notes="Gear rule 6; ammo recipes removed")
row("ae2", "recipe:ae2:matter_cannon/*", "-", "cut", "cut", kind="recipe", replaced_by="none needed (cannon cut)")
row("ae2", "ae2:entropy_manipulator", "-", "cut", "cut", replaced_by="create:encased_fan",
    notes="Heating and cooling blocks a second way; Create fans and the furnace do it")
row("ae2", "recipe:ae2:entropy/*", "-", "cut", "cut", kind="recipe", replaced_by="create:encased_fan")
row("ae2", "ae2:guide", "-", "hide", "hide", replaced_by="The Ledger", notes="Guide books are hidden; charger recipe removed")
row("ae2", "ae2:debug_*", "-", "hide", "hide", notes="Developer items")
row("ae2", "ae2:meteorite_compass", 7, "Act 7 charger", "keep", "ae2:charger", ENG, notes="Points at Starfall craters")
for i in ["ae2:missing_content", "ae2:wrapped_generic_stack", "ae2:*_base", "ae2:color_applicator_colored", "ae2:meteorite_compass_pointer",
          "ae2:cable_bus", "ae2:security_station", "ae2:paint"]:
    row("ae2", i, 7, "Internal id (block form, model or placeholder)", "hide", notes="Not an item a player gets"); INTERNAL.append(i)
row("ae2", "loot:ae2:gameplay/hero_of_the_village/fluix_researcher_gifts", 1, "Hero of the Village gift", "loot", kind="loot",
    notes="Certus and fluix (Act 7) removed from an early gift; sky stone only")
row("ae2", "mechanic:fluix_researcher_villager", 0, "AE2's villager profession (emerald trades for certus and fluix)", "hook", kind="mechanic",
    replaced_by="Exile Commons market", notes="Needs ae2:fluix_researcher out of #minecraft:acquirable_job_site (vanilla family) or a Commons rule")

# ================================================================== ExtendedAE
A8 = "Extended machine frame needs platinum (Act 8)"
row("extendedae", "extendedae:*", 8, A8, "keep", EB, ENG, notes="Default: ExtendedAE's faster machines are the Hardmode tier (a second machine may run the same recipe faster)")
for i in ["precise_export_bus", "precise_storage_bus", "tag_export_bus", "tag_storage_bus", "mod_export_bus", "mod_storage_bus",
          "threshold_export_bus", "threshold_level_emitter", "pattern_modifier", "config_modifier", "ingredient_buffer",
          "me_packing_tape", "package", "quartz_blend", "silicon_block"]:
    row("extendedae", f"extendedae:{i}", 7, A7, "keep", EB, ENG, notes="Filter and tool verbs (tags, mods, thresholds)")
row("extendedae", "extendedae:machine_frame", 8, "Platinum (Act 8) replaces the copper", "gate", EB, ENG,
    notes="Gates the crystal assembler, circuit cutter, crystal fixer and the Assembler Matrix")
row("extendedae", "extendedae:assembler_matrix_*", 8, A8, "keep", EB, ENG, notes="Multiblock autocrafter (fits the multiblock rule)")
row("extendedae", "extendedae:ex_drive", "-", "merge", "merge", replaced_by="ae2:drive", notes="Twice the cells per block undercuts floor space; numbers only")
row("extendedae", "extendedae:drive_upgrade", "-", "merge", "merge", replaced_by="ae2:drive")
row("extendedae", "extendedae:ex_molecular_assembler", "-", "merge", "merge", replaced_by="extendedae:assembler_matrix_crafter",
    notes="One faster assembler: the Assembler Matrix")
row("extendedae", "extendedae:infinity_*_cell", "-", "cut", "cut", replaced_by="create:mechanical_pump on finite wells; createcobblestone",
    notes="Infinite water and cobblestone break the finite world (whats-in-the-pack)")
row("extendedae", "extendedae:void_cell", "-", "cut", "cut", replaced_by="ae2:void_card", notes="The garbage rule (whats-in-the-pack)")
row("extendedae", "extendedae:*emc*", "-", "hide", "hide", notes="ProjectE is not in the pack")
row("extendedae", "extendedae:fishbig", "-", "hide", "hide", notes="Joke plush")
row("extendedae", "extendedae:mddyue", "-", "hide", "hide", notes="Joke plush")
for i in ["wireless_connect", "wireless_hub", "wireless_tool", "wireless_ex_pat", "wireless_connector_upgrade"]:
    row("extendedae", f"extendedae:{i}", 9, "Wireless receiver (Act 9)", "keep", EB, ENG)
row("extendedae", "mechanic:crystal_assembler_inscribes_processors", "-", "config", "cut", mechanism="config", kind="mechanic",
    replaced_by="ae2:inscriber", notes="enable_crystal_assembler_inscribe_processors=false: one recipe per processor")

# ================================================================== MEGA Cells
row("megacells", "megacells:*", 8, "Accumulation processor (singularity, Act 8)", "keep", EB, ENG, notes="Default; rows below override")
row("megacells", "megacells:sky_steel_*", 8, "Charged certus, iron and sky stone in water", "keep", EB, ENG, notes="MEGA's own alloy (Materials tab row)")
row("megacells", "megacells:sky_osmium_*", "-", "hide", "hide", notes="Only for chemical cells (Mekanism is not in the pack)")
row("megacells", "megacells:bulk_cell_component", 8, "Resonium component replaces the 1M component", "recipe", EB, ENG)
row("megacells", "megacells:bulk_item_cell", 8, "Netherite ingot by tag", "recipe", EB, ENG, notes="Verb: one item type, no count limit, with compression")
row("megacells", "megacells:compression_card", 8, "Matter ball (Act 8)", "keep", EB, ENG, notes="Verb: compression (ingot <-> block)")
row("megacells", "megacells:decompression_module", 8, "Accumulation processor", "keep", EB, ENG)
for g in ["megacells:item_storage_cell_*m", "megacells:portable_item_cell_*m", "megacells:cell_component_*m"]:
    row("megacells", g, "-", "merge", "merge", replaced_by="ae2:item_storage_cell_4k; megacells:bulk_item_cell", notes="Bytes only (verbs rule)")
for g in ["megacells:fluid_storage_cell_*m", "megacells:portable_fluid_cell_*m", "megacells:mega_fluid_cell_housing"]:
    row("megacells", g, "-", "merge", "merge", replaced_by="ae2:fluid_storage_cell_1k", notes="Bytes only (verbs rule)")
row("megacells", "megacells:*m_crafting_storage", "-", "merge", "merge", replaced_by="ae2:1k_crafting_storage", notes="Bytes only")
row("megacells", "megacells:mega_crafting_*", "-", "merge", "merge", replaced_by="ae2:crafting_unit", notes="Bigger CPU blocks: numbers only")
row("megacells", "megacells:mega_energy_cell", "-", "merge", "merge", replaced_by="ae2:energy_cell", notes="Bigger battery: numbers only")
row("megacells", "megacells:greater_energy_card", "-", "merge", "merge", replaced_by="ae2:energy_card", notes="Numbers only")
for g in ["megacells:mega_interface", "megacells:cable_mega_interface"]:
    row("megacells", g, "-", "merge", "merge", replaced_by="extendedae:ex_interface", notes="Bigger interfaces done twice; ExtendedAE keeps them")
for g in ["megacells:mega_pattern_provider", "megacells:cable_mega_pattern_provider"]:
    row("megacells", g, "-", "merge", "merge", replaced_by="extendedae:ex_pattern_provider", notes="Bigger pattern providers done twice; ExtendedAE keeps them")
for g in ["megacells:*chemical*", "megacells:*mana*", "megacells:*source*", "megacells:*soul*", "megacells:*experience*",
          "megacells:radioactive_*", "megacells:*emc*"]:
    row("megacells", g, "-", "hide", "hide", notes="Needs a mod the pack doesn't have (Mekanism, Botania, Ars, ProjectE) or vanilla XP (removed)")

# ================================================================== ae2wtlib
row("ae2wtlib", "ae2wtlib:*", 9, "Wireless receiver (prometheum, Act 9)", "keep", EB, ENG, notes="Wireless terminals; also worn in a Curios slot")
row("ae2wtlib", "ae2wtlib:quantum_bridge_card", 9, "Quantum ring and link (Act 9)", "keep", EB, ENG, notes="Anywhere, across dimensions")
row("ae2wtlib", "ae2wtlib:magnet_card", 9, "Wireless terminal upgrade (Act 9)", "keep", EB, ENG)

# ================================================================== Storage Drawers
CB, CON = "exile:carpentry_bench", "construction"
SD3 = "Resonium salts (Act 3) at the carpentry bench"
row("storagedrawers", "storagedrawers:*", 3, SD3, "keep", CB, CON, notes="Default: drawers are stockpiles made with Resonium (#76)")
row("storagedrawers", "storagedrawers:*_full_drawers_*", 3, SD3, "hook", CB, CON, mechanism="core-hook",
    notes="Recipe needs #c:dusts/resonium (data pack); Core counts a drawer as a stockpile (blocks allowed), #76")
row("storagedrawers", "storagedrawers:*_half_drawers_*", 3, SD3, "hook", CB, CON, mechanism="core-hook", notes="As full drawers")
row("storagedrawers", "storagedrawers:*_trim", 3, "Planks and sticks", "keep", CB, CON, notes="Connects drawers to a controller; decor")
row("storagedrawers", "storagedrawers:compacting*drawers_*", 3, "Resonium salts and bronze (Act 3)", "recipe", CB, CON, notes="Ian: compacting stays")
row("storagedrawers", "storagedrawers:framed_*", 3, "A drawer plus look blocks at the framing table", "keep", "storagedrawers:framing_table", CON)
row("storagedrawers", "storagedrawers:controller", 3, "Brass and Resonium salts (Act 3)", "recipe", CB, CON,
    notes="One controller = one stockpile for Exile Core's StockpileAccess (#76)")
row("storagedrawers", "storagedrawers:controller_io", 3, "Brass sheet and Resonium salts (Act 3)", "recipe", CB, CON)
row("storagedrawers", "storagedrawers:obsidian_storage_upgrade", 3, "Resonium salts and bronze (Act 3)", "recipe", CB, CON,
    notes="Density tier I (x2): Resonium salts")
row("storagedrawers", "storagedrawers:copper_storage_upgrade", 6, "Echo shards (Act 6) and steel", "recipe", CB, CON,
    notes="Density tier II (x4): the echo-bearing Resonium")
row("storagedrawers", "storagedrawers:iron_storage_upgrade", 7, "Certus (Act 7, the Resonium-charged crystal) and nickel", "recipe", CB, CON,
    notes="Density tier III (x8): certus")
for t in ["gold", "emerald", "diamond", "netherite"]:
    row("storagedrawers", f"storagedrawers:{t}_storage_upgrade", "-", "merge", "merge", replaced_by="storagedrawers:iron_storage_upgrade",
        notes="Seven multiplier tiers become three Resonium tiers (verbs rule); disabled in config")
row("storagedrawers", "storagedrawers:creative_*_upgrade", "-", "cut", "cut", replaced_by="storagedrawers:iron_storage_upgrade",
    notes="Creative storage and vending cut (#76); disabled in config")
row("storagedrawers", "storagedrawers:conversion_upgrade", 3, "Lapis (Act 3)", "keep", CB, CON, notes="Ian: conversion stays")
row("storagedrawers", "storagedrawers:void_upgrade", 4, "Obsidian (Act 4)", "keep", CB, CON, notes="Ian: void stays")
row("storagedrawers", "storagedrawers:illumination_upgrade", 4, "Glowstone (Act 4)", "keep", CB, CON)
row("storagedrawers", "storagedrawers:hopper_upgrade", "-", "cut", "cut", replaced_by="create:andesite_funnel",
    notes="Create funnels and belts on stockpiles move items (design 'Storage', Act 3)")
row("storagedrawers", "storagedrawers:magnet_upgrade*", "-", "cut", "cut", replaced_by="create:andesite_funnel",
    notes="Item pickup into a block is Create's job; disabled in config")
row("storagedrawers", "storagedrawers:*redstone_upgrade", "-", "cut", "cut", replaced_by="create:stockpile_switch",
    notes="Fill-level signals come from Create's threshold switch onto the wiring")
row("storagedrawers", "storagedrawers:portability_upgrade", "-", "cut", "cut", replaced_by="config heavyDrawers=false (no penalty to lift)",
    notes="Does nothing with heavy drawers off")
for i in ["personal_key_cofh", "personal_key_ftb", "personal_key_unlock", "keyring_personal_cofh", "keyring_personal_ftb",
          "keyring_personal_unlock"]:
    row("storagedrawers", f"storagedrawers:{i}", "-", "hide", "hide", notes="CoFH, FTB Teams or admin key")
for g in ["storagedrawers:meta_*", "storagedrawers:upgrade_conversion", "storagedrawers:upgrade_one_stack", "storagedrawers:upgrade_status_*",
          "storagedrawers:tape", "storagedrawers:keybutton_personel", "storagedrawers:detached_drawer_full", "storagedrawers:remote_*upgrade_bound"]:
    row("storagedrawers", g, 3, "Internal id (model, state or bound form)", "hide", notes="Not offered"); INTERNAL.append(g)

# ================================================================== Sophisticated Backpacks and Core
LOOM, TAI = "exile:loom", "tailoring"
row("sophisticatedbackpacks", "sophisticatedbackpacks:*", 1, "Upgrade base (Dry Leather, string, iron) at the loom", "keep", LOOM, TAI,
    notes="Default for upgrades; rows below override")
row("sophisticatedbackpacks", "sophisticatedbackpacks:backpack", 1, "2 Dry Leather, 2 string, 2 iron ingots and the Tuned Core (Act 1)", "hook", LOOM, TAI,
    mechanism="core-hook", notes="Worn in the Curios back slot; 9 slots (18 -> 27). Core clamps the player inventory to 18 (#95, #16)")
row("sophisticatedbackpacks", "sophisticatedbackpacks:iron_backpack", 4, "Steel and the Keeper's Crucible (Act 4)", "recipe", LOOM, TAI,
    notes="18 slots (-> 36), 2 upgrade slots")
row("sophisticatedbackpacks", "sophisticatedbackpacks:diamond_backpack", 7, "Nickel and a Nether Star (Act 7)", "recipe", LOOM, TAI,
    notes="27 slots (-> 45), 4 upgrade slots")
row("sophisticatedbackpacks", "sophisticatedbackpacks:netherite_backpack", 9, "Prometheum and ender pearls (Act 9, dimensional pockets)", "recipe", LOOM, TAI,
    notes="36 slots (-> 54), 6 upgrade slots; netherite smithing template gone")
row("sophisticatedbackpacks", "sophisticatedbackpacks:copper_backpack", "-", "merge", "merge", replaced_by="sophisticatedbackpacks:iron_backpack",
    notes="Four tiers on the four inventory steps (design 'Inventory')")
row("sophisticatedbackpacks", "sophisticatedbackpacks:gold_backpack", "-", "merge", "merge", replaced_by="sophisticatedbackpacks:diamond_backpack",
    notes="Four tiers on the four inventory steps")
SB = "sophisticatedbackpacks:"
for i, a, g in [("upgrade_base", 1, "Dry Leather, string, iron"), ("pickup_upgrade", 1, "Sticky piston, string"),
                ("filter_upgrade", 1, "String, redstone"), ("deposit_upgrade", 1, "Piston, crate, iron"),
                ("restock_upgrade", 1, "Sticky piston, crate"), ("refill_upgrade", 1, "Ender pearl, crate"),
                ("advanced_filter_upgrade", 2, "Gold (Act 2)"), ("magnet_upgrade", 3, "Lapis (Act 3)"),
                ("tank_upgrade", 1, "Glass; fluids in mB"), ("pump_upgrade", 1, "Pistons and a bucket; finite fluids"),
                ("jukebox_upgrade", 6, "A jukebox (diamond, Act 6)"), ("advanced_jukebox_upgrade", 6, "Diamond (Act 6)"),
                ("void_upgrade", 4, "Obsidian (Act 4)"), ("tool_swapper_upgrade", 1, "Brass sheets replace the wooden tools")]:
    row("sophisticatedbackpacks", SB + i, a, g, "recipe" if i == "tool_swapper_upgrade" else "keep", LOOM, TAI)
for i in ["advanced_pickup_upgrade", "advanced_magnet_upgrade", "advanced_deposit_upgrade", "advanced_restock_upgrade",
          "advanced_refill_upgrade", "advanced_void_upgrade", "advanced_compacting_upgrade", "advanced_tool_swapper_upgrade",
          "advanced_pump_upgrade", "advanced_feeding_upgrade", "auto_smoking_upgrade"]:
    row("sophisticatedbackpacks", SB + i, 6, "Diamond (Act 6)", "keep", LOOM, TAI, notes="Advanced: more filter slots and automatic use")
row("sophisticatedbackpacks", SB + "compacting_upgrade", 3, "Resonium salts (Act 3), as drawers", "recipe", LOOM, TAI,
    notes="Packing items is paid for with Resonium (#76)")
row("sophisticatedbackpacks", SB + "crafting_upgrade", 1, "Crafting table, iron", "hook", LOOM, TAI, mechanism="core-hook",
    notes="2x2 grid, upgradable to 4x4, sized by exile-rules CraftGrid (#96)")
row("sophisticatedbackpacks", SB + "feeding_upgrade", 2, "Golden food (Act 2)", "hook", LOOM, TAI, mechanism="core-hook",
    notes="Must pick varied meals and respect calories (#21, #95)")
for i in ["smoking_upgrade"]:
    row("sophisticatedbackpacks", SB + i, 1, "A furnace or smoker", "hook", LOOM, TAI, mechanism="core-hook",
        notes="Burns fuel by the one fuel table in MJ and the heat ladder (#35, #52)")
row("sophisticatedbackpacks", SB + "*blasting_upgrade", "-", "cut", "cut", replaced_by="exile_core:blast_furnace",
    notes="A second portable furnace; the hearth is the one smelter (#440)")
for i in ["smelting_upgrade", "auto_smelting_upgrade"]:
    row("sophisticatedbackpacks", SB + i, "-", "cut", "cut", replaced_by="exile_core:blast_furnace",
        notes="A portable furnace smelts ore past the hearth and the kiln (#440): one smelter, the Blast Furnace hearth; pottery fires in the kiln")
row("sophisticatedbackpacks", SB + "*alchemy_upgrade", "-", "cut", "cut", replaced_by="Exile Core flasks", notes="Potion automation; flasks are Core's")
row("sophisticatedbackpacks", SB + "anvil_upgrade", "-", "cut", "cut", replaced_by="exile:forge", notes="One anvil; combining is the Tinkers worktable")
row("sophisticatedbackpacks", SB + "smithing_upgrade", "-", "cut", "cut", replaced_by="exile:forge", notes="Smithing happens at the forge")
row("sophisticatedbackpacks", SB + "stonecutter_upgrade", "-", "cut", "cut", replaced_by="exile:masonry_table", notes="Stations stay physical")
row("sophisticatedbackpacks", SB + "chipped/*", "-", "cut", "cut", replaced_by="Chipped workbenches", notes="Stations stay physical (skeuomorphic first)")
row("sophisticatedbackpacks", SB + "sawmill/*", "-", "hide", "hide", notes="Sawmill mod not in the pack")
row("sophisticatedbackpacks", SB + "battery_upgrade", "-", "cut", "cut", replaced_by="Oritech energy storage", notes="FE storage beside Oritech batteries")
row("sophisticatedbackpacks", SB + "xp_pump_upgrade", "-", "cut", "cut", replaced_by="Exile Core skill XP (vanilla XP removed)")
row("sophisticatedbackpacks", SB + "*mob_catcher_upgrade", "-", "cut", "cut", replaced_by="minecraft:lead", notes="Mobs in a box; fauna move on leads and in vehicles")
row("sophisticatedbackpacks", SB + "everlasting_upgrade", "-", "cut", "cut", replaced_by="gravestone:gravestone", notes="Ian: everlasting cut (#95)")
row("sophisticatedbackpacks", SB + "inception_upgrade", "-", "cut", "cut", replaced_by="sophisticatedbackpacks:netherite_backpack", notes="Backpacks in backpacks multiply storage")
row("sophisticatedbackpacks", SB + "*infinity_upgrade", "-", "cut", "cut", replaced_by="none: creative-only upgrade", notes="Infinite items")
row("sophisticatedbackpacks", SB + "stack_*", "-", "cut", "cut", replaced_by="sophisticatedbackpacks:iron_backpack (backpack tiers)",
    notes="Stack multipliers are numbers only (verbs rule); downgrades go with them")
row("sophisticatedbackpacks", "loot:sophisticatedbackpacks:inject/chests/*", "-", "loot", "cut", kind="loot", replaced_by="crafted backpacks only",
    notes="Chest loot off (config) and inject tables emptied: backpacks are the act-gated inventory growth")
row("sophisticatedbackpacks", "mechanic:mobs_wear_backpacks", "-", "config", "cut", mechanism="config", kind="mechanic",
    replaced_by="crafted backpacks only", notes="entityBackpackAdditions.chance=0 (mobs spawned with vanilla armor and backpacks)")
row("sophisticatedbackpacks", "mechanic:one_worn_backpack", 1, "Curios back slot", "config", kind="mechanic",
    notes="Only the worn backpack runs upgrades; a second carried backpack slows you (maxNumberOfBackpacks=1)")
row("sophisticatedbackpacks", "mechanic:placed_backpack_blocks", 1, "Placed backpack", "hook", kind="mechanic",
    notes="A placed backpack must refuse placeable blocks like a chest (#95); carrying blocks is fine")
row("sophisticatedcore", "sophisticatedcore:ender_linker*", "-", "cut", "cut", replaced_by="ae2wtlib:wireless_universal_terminal",
    notes="Remote storage access is AE2 wireless (Act 9)")
row("sophisticatedcore", "sophisticatedcore:xp_bucket", "-", "cut", "cut", replaced_by="Liquid Resonance (magic family)", notes="Vanilla XP removed")

# ================================================================== Tom's Simple Storage, Contraption Terminals, Curios, Polymorph
row("toms_storage", "toms_storage:*", "-", "hide", "hide", replaced_by="AE2 (Act 7); stockpiles and drawers before it",
    notes="Only a dependency of Contraption Terminals; must not be a second storage network (#73). Every recipe removed")
row("createcontraptionterminals", "mechanic:contraption_terminal", 4, "Retooled onto Exile stockpiles and AE2 terminals", "hook", kind="mechanic",
    replaced_by="Exile Core StockpileAccess / AE2 terminal", notes="#73. Inert until retooled: Tom's terminals are hidden")
row("curios", "mechanic:curios_slots", 0, "Accessory slots: 3 generic, growing to 6 (Keeper's Crucible, Ender Dragon, implant)", "hook", kind="mechanic",
    notes="Data pack sets curio=3 and back=1 for players; Frontier grows curio to 6 by modifier")
row("curios", "mechanic:curios_back_slot", 1, "The worn backpack", "keep", kind="mechanic", notes="Sophisticated Backpacks' Curios integration")
row("polymorph", "mechanic:polymorph_recipe_picker", 0, "Always on", "keep", kind="mechanic", notes="Settles recipe conflicts unification leaves")

# ================================================================== Wave 3: consolidation (Ian, 2026-11-29)
W3 = "Wave 3 consolidation: one item per job"
row("ae2", "ae2:ender_dust", 7, "merge", "merge", replaced_by="garnished:crushed_ender_pearl",
    notes=W3 + ". Both are #c:dusts/ender_pearl; Garnished mills it on a Create millstone. AE2 recipes use the tag")
row("ae2", "ae2:dense_energy_cell", 7, "merge", "merge", replaced_by="ae2:energy_cell",
    notes=W3 + ". A bigger battery is numbers only; the network buffer grows by placing more energy cells")
row("ae2", "ae2:smooth_sky_stone_chest", 1, "merge", "merge", replaced_by="ae2:sky_stone_chest", notes=W3 + ". One sky stone chest")
row("ae2", "ae2:name_press", "-", "cut", "cut", replaced_by="minecraft:anvil", notes=W3 + ". Renaming is the anvil's job")
row("megacells", "megacells:cell_dock", 7, "merge", "merge", replaced_by="ae2:drive", notes=W3 + ". Holding cells on the network is the drive's job")
row("megacells", "megacells:portable_cell_workbench", 8, "merge", "merge", replaced_by="ae2:cell_workbench",
    notes=W3 + ". The cell workbench is the one place to configure a cell")
row("megacells", "megacells:mega_item_cell_housing", 8, "merge", "merge", replaced_by="ae2:item_cell_housing",
    notes=W3 + ". Its only use left was the portable workbench")
row("megacells", "megacells:sky_bronze_*", "-", "cut", "cut", replaced_by="megacells:sky_steel_ingot",
    notes=W3 + ". Dead end: only MEGA fluid cells and housings used it, and those are merged")

# ------------------------------------------------------------------ resolve per-id decision (later rows win)
PER = {}
for r in ROWS:
    it = r["item"]
    if it.startswith(("mob:", "structure:", "loot:", "recipe:", "mechanic:", "dimension:", "biome:")):
        continue
    for i in (ids(it) if "*" in it else [it]):
        PER[i] = r
GONE = {i for i, r in PER.items() if r["change"] in ("cut", "merge", "hide") and not any(fnmatch.fnmatchcase(i, g) for g in INTERNAL)}
missing = [r["item"] for r in ROWS if "*" in r["item"] and not ids(r["item"]) and ":" in r["item"] and not r["item"].startswith(("recipe:", "loot:", "mechanic:"))]
assert not missing, missing
for r in ROWS:
    it = r["item"]
    if ":" in it and "*" not in it and not it.startswith(("mob:", "structure:", "loot:", "recipe:", "mechanic:", "dimension:", "biome:")):
        assert it in IDS, it

# ------------------------------------------------------------------ recipe replacements
def shaped(key, pattern, rid_out, count=1, typ="minecraft:crafting_shaped", extra=None):
    o = {"type": typ, "category": "misc", "key": key, "pattern": pattern, "result": {"count": count, "id": rid_out}}
    if extra: o.update(extra)
    return o

def edit_key(rid, changes, pattern=None):
    o = json.loads(json.dumps(R[rid]))
    for k, v in changes.items():
        o["key"][k] = v
    if pattern: o["pattern"] = pattern
    put(rid, o)

RES = T("c:dusts/resonium")
# AE2 gates
edit_key("ae2:network/blocks/inscribers", {"a": T("c:ingots/steel"), "c": T("c:ingots/nickel")})
edit_key("ae2:network/blocks/crystal_processing_charger", {"a": T("c:ingots/steel"), "b": T("c:ingots/nickel")})
edit_key("ae2:network/blocks/controller", {"d": T("c:nether_stars")}, ["aba", "bcb", "ada"])
edit_key("ae2:network/blocks/io_condenser", {"a": T("c:ingots/platinum")})
edit_key("ae2:network/blocks/quantum_ring", {"a": T("c:ingots/prometheum")})
edit_key("ae2:network/blocks/spatial_io_port", {"d": T("c:ingots/prometheum")})
edit_key("ae2:network/wireless_part", {"b": T("c:ingots/prometheum")})
edit_key("ae2:network/cells/item_storage_components_cell_4k_part", {"a": RES})
LR = {"type": "fluid", "tag": "c:experience"}
for p in ["certus_quartz_crystals", "damaged_budding_quartz", "chipped_budding_quartz", "flawed_budding_quartz"]:
    o = json.loads(json.dumps(R["ae2:transform/" + p])); o["circumstance"] = LR; put("ae2:transform/" + p, o)
put("ae2:transform/budding_certus_from_nether_star", {"type": "ae2:transform", "circumstance": LR,
    "ingredients": [T("c:nether_stars"), I("minecraft:quartz_block"), RES],
    "result": {"count": 1, "id": "ae2:flawed_budding_quartz"}}, new=True)
for rid in ["ae2:smelting/silicon_from_certus_quartz_dust", "ae2:blasting/silicon_from_certus_quartz_dust", "ae2:charger/guide"]:
    remove(rid)
o = json.loads(json.dumps(LOOT["ae2:gameplay/hero_of_the_village/fluix_researcher_gifts"]))
o["pools"][0]["entries"] = [{"type": "minecraft:item", "name": "ae2:sky_stone_block"}]
write("ae2/loot_table/gameplay/hero_of_the_village/fluix_researcher_gifts.json", o)
write("ae2/tags/item/p2p_attunements/fe_p2p_tunnel.json", {"replace": True, "values": []})
write("ae2/tags/item/p2p_attunements/fluid_p2p_tunnel.json", {"replace": True, "values": []})
# Wave 3: the dense energy cell is merged into the energy cell
for rid in ["ae2:materials/cardenergy", "ae2:network/wireless_crafting_terminal", "ae2:network/wireless_terminal",
            "ae2wtlib:pattern_access/wireless_pattern_access_terminal", "ae2wtlib:pattern_encoding/wireless_pattern_encoding_terminal",
            "extendedae:wireless_ex_pat"]:
    o = json.loads(json.dumps(R[rid]).replace('"ae2:dense_energy_cell"', '"ae2:energy_cell"'))
    put(rid, o)
# ExtendedAE
for rid in ["extendedae:machine_frame", "extendedae:machine_frame_mirror"]:
    edit_key(rid, {"C": T("c:ingots/platinum")})
o = json.loads(json.dumps(R["extendedae:assembler/assembler_matrix_crafter"]))
o["input_items"] = [{"amount": 4, "ingredient": I("ae2:molecular_assembler")} if x["ingredient"] == I("extendedae:ex_molecular_assembler") else x for x in o["input_items"]]
put("extendedae:assembler/assembler_matrix_crafter", o)
edit_key("extendedae:crystal_assembler", {"K": I("ae2:quartz_vibrant_glass")})
# MEGA
edit_key("megacells:crafting/bulk_cell_component", {"e": I("ae2:cell_component_4k")})
edit_key("megacells:cells/standard/bulk_item_cell", {"d": T("c:ingots/netherite")})
# Storage Drawers
WOODS = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped"]
for w in WOODS:
    for kind_ in ["full", "half"]:
        for n, pat in [(1, ["/R/", "/X/", "///"]), (2, ["/X/", "/R/", "/X/"]), (4, ["X/X", "/R/", "X/X"])]:
            rid = f"storagedrawers:{w}_{kind_}_drawers_{n}"
            o = json.loads(json.dumps(R[rid])); o["key"]["R"] = RES; o["pattern"] = pat; put(rid, o)
for rid in ["storagedrawers:compacting_drawers_2", "storagedrawers:compacting_drawers_3", "storagedrawers:compacting_half_drawers_2",
            "storagedrawers:compacting_half_drawers_3"]:
    edit_key(rid, {"T": RES, "I": T("c:ingots/bronze")})
edit_key("storagedrawers:controller", {"C": T("c:ingots/brass"), "D": RES})
edit_key("storagedrawers:controller_io", {"C": T("c:plates/brass"), "G": RES})
edit_key("storagedrawers:obsidian_storage_upgrade", {"#": RES, "/": T("c:ingots/bronze")})
edit_key("storagedrawers:copper_storage_upgrade", {"#": I("minecraft:echo_shard"), "/": T("c:ingots/steel"), "R": RES}, ["/R/", "#X#", "///"])
edit_key("storagedrawers:iron_storage_upgrade", {"#": T("c:gems/certus_quartz"), "/": T("c:ingots/nickel"), "R": RES}, ["/R/", "#X#", "///"])
# Sophisticated Backpacks
o = json.loads(json.dumps(R[SB + "backpack"]))
o["key"] = {"S": T("c:strings"), "L": I("exile_core:dry_leather"), "B": T("c:ingots/iron"), "C": I("exile_frontier:tuned_core")}
o["pattern"] = ["SLS", "BCB", " L "]; put(SB + "backpack", o)
edit_key(SB + "upgrade_base", {"L": I("exile_core:dry_leather")})
o = json.loads(json.dumps(R[SB + "iron_backpack"]))
o["key"] = {"B": I(SB + "backpack"), "S": T("c:ingots/steel"), "K": I("exile_frontier:keepers_crucible")}
o["pattern"] = ["SKS", "SBS", "SSS"]; put(SB + "iron_backpack", o)
o = json.loads(json.dumps(R[SB + "diamond_backpack"]))
o["key"] = {"B": I(SB + "iron_backpack"), "N": T("c:ingots/nickel"), "X": T("c:nether_stars")}
o["pattern"] = ["NXN", "NBN", "NNN"]; put(SB + "diamond_backpack", o)
put(SB + "netherite_backpack", {"type": "sophisticatedbackpacks:backpack_upgrade", "category": "misc",
    "key": {"B": I(SB + "diamond_backpack"), "P": T("c:ingots/prometheum"), "E": T("c:ender_pearls")},
    "pattern": ["PEP", "PBP", "PPP"], "result": {"count": 1, "id": SB + "netherite_backpack"}})
edit_key(SB + "compacting_upgrade", {"R": RES}, ["IRI", "PBP", "IPI"])
o = json.loads(json.dumps(R["ae2:tools/network_tool"]))
o["ingredients"] = [T("c:tools/wrench") if x == {"tag": "ae2:quartz_wrench"} else x for x in o["ingredients"]]
assert T("c:tools/wrench") in o["ingredients"]; put("ae2:tools/network_tool", o)
o = json.loads(json.dumps(R[SB + "tool_swapper_upgrade"]))
o["key"] = {"B": I(SB + "upgrade_base"), "I": T("c:ingots/iron"), "R": T("c:dusts/redstone"), "P": T("c:plates/brass")}
o["pattern"] = ["RPR", "PBP", "IPI"]; put(SB + "tool_swapper_upgrade", o)
for t in ["abandoned_mineshaft", "bastion_treasure", "desert_pyramid", "end_city_treasure", "nether_bridge", "shipwreck_treasure",
          "simple_dungeon", "spawn_bonus_chest", "woodland_mansion"]:
    lid = f"sophisticatedbackpacks:inject/chests/{t}"
    assert lid in LOOT
    write(f"sophisticatedbackpacks/loot_table/inject/chests/{t}.json", {"type": "minecraft:chest", "pools": []})

# ------------------------------------------------------------------ removals: every recipe that makes or uses a gone id
IDRE = re.compile(r"^[a-z0-9_.-]+:[a-z0-9_/.-]+$")
def refs(o, out):
    if isinstance(o, dict):
        for v in o.values(): refs(v, out)
    elif isinstance(o, list):
        for v in o: refs(v, out)
    elif isinstance(o, str) and IDRE.match(o):
        out.add(o)
for rid, o in sorted(R.items()):
    if rid.split(":")[0] not in MINE or rid in REPLACED:
        continue
    s = set(); refs(o, s)
    if s & GONE:
        remove(rid)
for pat in ["ae2:matter_cannon/*", "ae2:entropy/*"]:
    for rid in R:
        if fnmatch.fnmatchcase(rid, pat): remove(rid)
for rid in R:
    if rid.startswith("toms_storage:"): remove(rid)
for rid in ["extendedae:cutter/fishbig_destroy", "extendedae:cutter/mddyue_destroy"]:
    remove(rid)

# ------------------------------------------------------------------ ledger
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
with open(ROOT + "/docs/progression/ledger/storage.csv", "w", newline="", encoding="utf-8") as f:
    w = csv.DictWriter(f, COLS); w.writeheader()
    for r in ROWS: w.writerow(r)

# ------------------------------------------------------------------ Curios slots
CUR = ROOT + "/datapacks/exile-progression/data/curios/curios"
write("curios/curios/slots/curio.json", {"replace": False, "size": 3, "operation": "SET", "icon": "curios:slot/empty_curio_slot"})
write("curios/curios/slots/back.json", {"replace": False, "size": 1, "operation": "SET", "icon": "curios:slot/empty_back_slot"})
write("curios/curios/entities/exile_player.json", {"replace": False, "entities": ["minecraft:player"], "slots": ["curio", "back"]})

# ------------------------------------------------------------------ Core data
def cwrite(rel, obj):
    p = os.path.join(CORE, rel); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f: json.dump(obj, f, indent=2); f.write("\n")
fur = {}
for w_ in WOODS:
    for kind_ in ["full", "half"]:
        for n in (1, 2, 4):
            fur[f"storagedrawers:{w_}_{kind_}_drawers_{n}"] = {"category": "storage", "value": 2 if kind_ == "full" else 1, "room": "any", "act": 3}
for i in ["compacting_drawers_2", "compacting_drawers_3", "compacting_half_drawers_2", "compacting_half_drawers_3"]:
    fur["storagedrawers:" + i] = {"category": "storage", "value": 2, "room": "any", "act": 3}
cwrite("furniture/storagedrawers.json", fur)
m = json.load(open(os.path.join(CORE, "machine_xp/ae2.json")))
for k in ["ae2:crank", "ae2:vibration_chamber", "ae2:spatial_anchor"]:
    m.pop(k, None)
cwrite("machine_xp/ae2.json", m)
cwrite("machine_xp/extendedae.json", {
    "extendedae:crystal_assembler": {"build": 12, "first_run": 8}, "extendedae:circuit_cutter": {"build": 12, "first_run": 8},
    "extendedae:crystal_fixer": {"build": 10}, "extendedae:caner": {"build": 10}, "extendedae:ex_inscriber": {"build": 12},
    "extendedae:ex_charger": {"build": 12}, "extendedae:ex_io_port": {"build": 10}, "extendedae:ex_pattern_provider": {"build": 10},
    "extendedae:ex_interface": {"build": 10}, "extendedae:oversize_interface": {"build": 10},
    "extendedae:assembler_matrix_frame": {"build": 4}, "extendedae:assembler_matrix_wall": {"build": 4},
    "extendedae:assembler_matrix_glass": {"build": 4}, "extendedae:assembler_matrix_crafter": {"build": 10},
    "extendedae:assembler_matrix_pattern": {"build": 10}, "extendedae:assembler_matrix_speed": {"build": 10},
    "extendedae:wireless_connect": {"build": 10}, "extendedae:wireless_hub": {"build": 12}})
# Wave 3: MEGA's only machines (cell dock, portable workbench) are merged, so it has no machine XP file
if os.path.exists(os.path.join(CORE, "machine_xp/megacells.json")):
    os.remove(os.path.join(CORE, "machine_xp/megacells.json"))
cwrite("machine_xp/storagedrawers.json", {"storagedrawers:controller": {"build": 4}, "storagedrawers:controller_io": {"build": 4}})

print(f"rows {len(ROWS)}; replaced {len(REPLACED)}; removed {len(REMOVED)}; files {len(WRITTEN)}; gone ids {len(GONE)}")

if os.environ.get("AUDIT"):  # lists removed recipes whose output is kept
    def outs(o):
        r = o.get("result", o.get("output"))
        if isinstance(r, dict): return [r.get("id") or r.get("item")]
        for k in ("result_cell", "upgraded_block", "cell"):
            if k in o: return [o[k]]
        return []
    for rid in sorted(REMOVED):
        if rid.startswith(("toms_storage:", "ae2:matter_cannon/", "ae2:entropy/")): continue
        o = R[rid]; ou = outs(o)
        if not ou or any(x not in GONE for x in ou if x):
            s=set(); refs(o, s)
            print("KEPT-OUT", rid, ou, sorted(s & GONE)[:4])
