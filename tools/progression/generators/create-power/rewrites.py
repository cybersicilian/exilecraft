# Explicit recipe rewrites (1.21.1 format). Executed inside gen.py; REWRITES is a dict id -> recipe json (None removes it).
T = lambda t: {"tag": t}
I = lambda i: {"item": i}

# --- Crafts & Additions: bronze (Act 3) gates the network
REWRITES["createaddition:mechanical_crafting/alternator"] = {
    "type": "create:mechanical_crafting", "category": "misc", "accept_mirrored": True,
    "key": {"A": I("create:andesite_alloy"), "I": T("c:plates/bronze"), "R": T("c:rods/iron"), "S": I("createaddition:copper_spool")},
    "pattern": ["  A  ", " ISI ", "ISRSI", " ISI ", "  A  "], "result": {"id": "createaddition:alternator", "count": 1}}
REWRITES["createaddition:mechanical_crafting/electric_motor"] = {
    "type": "create:mechanical_crafting", "category": "misc", "accept_mirrored": True,
    "key": {"A": I("create:andesite_alloy"), "B": T("c:plates/bronze"), "C": I("createaddition:capacitor"), "R": T("c:rods/iron"), "S": I("createaddition:copper_spool")},
    "pattern": ["  A  ", " BSB ", "BSRSB", " BCB "], "result": {"id": "createaddition:electric_motor", "count": 1}}
REWRITES["createaddition:crafting/connector"] = {
    "type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": [T("c:rods/copper"), T("c:ingots/bronze"), T("c:slime_balls")],
    "result": {"id": "createaddition:connector", "count": 3}}
REWRITES["createaddition:crafting/large_connector"] = {
    "type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": [T("createaddition:large_connector_usable_rods"), T("c:ingots/bronze"), T("c:ingots/bronze"), T("c:slime_balls")],
    "result": {"id": "createaddition:large_connector", "count": 2}}
for n, pat in (("capacitor_1", ["Z", "C", "T"]), ("capacitor_2", ["C", "Z", "T"])):
    REWRITES[f"createaddition:crafting/{n}"] = {
        "type": "minecraft:crafting_shaped", "category": "misc",
        "key": {"C": T("c:plates/copper"), "Z": T("c:plates/zinc"), "B": T("c:plates/bronze"), "T": I("minecraft:redstone_torch")},
        "pattern": [pat[0] + "B", pat[1] + " ", pat[2] + " "], "result": {"id": "createaddition:capacitor", "count": 1}}
REWRITES["createaddition:crafting/festive_spool"] = {
    "type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": [I("createaddition:copper_spool"), T("c:dusts/redstone"), T("c:dyes/green")],
    "result": {"id": "createaddition:festive_spool", "count": 1}}
REWRITES["createaddition:crafting/biomass_pallet_block"] = {
    "type": "minecraft:crafting_shaped", "category": "building",
    "key": {"#": I("createbiomass:bio_pellet")}, "pattern": ["###", "###", "###"],
    "result": {"id": "createaddition:biomass_pellet_block", "count": 1}}
REWRITES["createaddition:crafting/biomass_pellet_from_biomass_pallet_block"] = {
    "type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": [I("createaddition:biomass_pellet_block")], "result": {"id": "createbiomass:bio_pellet", "count": 9}}

# --- New Age: Act 7 solar heat, Act 8 fission
REWRITES["create_new_age:shaped/basic_solar_heating_plate"] = {
    "type": "minecraft:crafting_shaped", "category": "misc",
    "key": {"G": T("c:glass_blocks/colorless"), "I": T("c:ingots/nickel"), "P": I("create_new_age:heat_pipe")},
    "pattern": ["GGG", "IPI", "IPI"], "result": {"id": "create_new_age:basic_solar_heating_plate", "count": 1}}
hp = {"type": "minecraft:crafting_shaped", "category": "misc",
      "key": {"C": T("c:plates/copper"), "N": T("c:plates/nickel"), "T": I("minecraft:terracotta")},
      "pattern": ["NTN", "TCT"], "result": {"id": "create_new_age:heat_pipe", "count": 4}}
REWRITES["create_new_age:shaped/heat_pipe"] = hp
REWRITES["create_new_age:shaped/heat_pipe_mirrored"] = dict(hp, pattern=["TCT", "NTN"])
# New Age's thorium reactor, fuel and ore are cut (Ian 2026-11-29: Oritech's uranium reactor is the one fission reactor).

# --- Diesel Generators
REWRITES["createdieselgenerators:crafting/engine_piston"] = {
    "type": "minecraft:crafting_shaped",
    "key": {"A": T("c:plates/steel"), "S": I("create:shaft"), "Z": T("c:nuggets/zinc")},
    "pattern": ["A  ", " S ", "  Z"], "result": {"id": "createdieselgenerators:engine_piston", "count": 2}}
REWRITES["createdieselgenerators:crafting/engine_piston_from_rods"] = {
    "type": "minecraft:crafting_shaped",
    "key": {"A": T("c:plates/steel"), "R": T("c:rods/iron"), "Z": T("c:nuggets/zinc")},
    "pattern": ["A  ", " R ", "  Z"], "result": {"id": "createdieselgenerators:engine_piston", "count": 2}}
REWRITES["createdieselgenerators:crafting/diesel_engine"] = {
    "type": "minecraft:crafting_shaped",
    "key": {"B": T("c:storage_blocks/brass"), "F": I("create:fluid_tank"), "P": I("createdieselgenerators:engine_piston"), "Q": I("minecraft:flint"), "S": T("c:plates/plastic")},
    "pattern": [" Q ", "PBP", "SFS"], "result": {"id": "createdieselgenerators:diesel_engine", "count": 1}}
REWRITES["createdieselgenerators:crafting/large_diesel_engine"] = {
    "type": "minecraft:crafting_shaped",
    "key": {"A": I("create:andesite_alloy"), "B": T("c:plates/plastic"), "D": I("createdieselgenerators:diesel_engine"), "S": T("c:plates/brass")},
    "pattern": [" A ", "SDS", " B "], "result": {"id": "createdieselgenerators:large_diesel_engine", "count": 1}}
REWRITES["createdieselgenerators:crafting/burner"] = {
    "type": "minecraft:crafting_shaped",
    "key": {"A": I("create:andesite_alloy"), "B": I("create:empty_blaze_burner"), "F": I("minecraft:flint"), "I": T("c:ingots/bronze"), "S": I("create:shaft")},
    "pattern": ["FIF", " S ", "ABA"], "result": {"id": "createdieselgenerators:burner", "count": 1}}
REWRITES["createdieselgenerators:crafting/bulk_fermenter"] = {
    "type": "minecraft:crafting_shaped",
    "key": {"A": T("c:plates/bronze"), "B": T("c:barrels/wooden")},
    "pattern": ["ABA"], "result": {"id": "createdieselgenerators:bulk_fermenter", "count": 1}}
REWRITES["createdieselgenerators:compression_molding/sheet_metal_panel"] = None
EXTRA = {}
EXTRA["createdieselgenerators:crafting/sheet_metal_panel"] = {
    "type": "minecraft:crafting_shaped", "category": "building",
    "key": {"P": T("c:plates/iron")}, "pattern": ["PP", "PP"],
    "result": {"id": "createdieselgenerators:sheet_metal_panel", "count": 4}}

# --- Advanced Electricity: steel (Act 4) for HV and steel doors; replacements for cut parts
A = "light_bulb_addon_create_crafts_and__addions"
def ae(rid, key, pattern, res, count=1, cat="redstone"):
    REWRITES[f"{A}:{rid}"] = {"type": "minecraft:crafting_shaped", "category": cat, "key": key, "pattern": pattern,
                              "result": {"id": f"{A}:{res}", "count": count}}
ae("high_voltage_battery", {"B": I("createaddition:modular_accumulator"), "E": T("c:ingots/electrum"), "S": T("c:plates/steel"), "W": T("c:wires/electrum")}, ["EWE", "SBS", "SSS"], "high_voltage_battery")
ae("transformer", {"C": I("createaddition:copper_spool"), "G": T("c:wires/gold"), "I": T("c:storage_blocks/iron"), "S": T("c:plates/steel")}, ["G G", "CIC", "SSS"], "transformer")
ae("flow_meter", {"B": I("create:electron_tube"), "G": T("c:glass_panes/colorless"), "P": I("create:fluid_pipe"), "S": T("c:plates/iron")}, ["SGS", "PBP", "SSS"], "flow_meter")
ae("asphalt_line_white", {"A": I("createdieselgenerators:asphalt_block"), "W": T("c:dyes/white")}, ["AAA", "AWA", "AAA"], "asphalt_line_white", 8, "building")
ae("asphalt_line_yellow", {"A": I("createdieselgenerators:asphalt_block"), "W": T("c:dyes/yellow")}, ["AAA", "AWA", "AAA"], "asphalt_line_yellow", 8, "building")
REWRITES["createbiomass:mixing/liquid_biomass_mixing"] = None

REWRITES["createdieselgenerators:crafting/asphalt_block"] = {
    "type": "minecraft:crafting_shaped",
    "key": {"C": I("oritech:still_heavy_oil_bucket"), "G": I("minecraft:gravel"), "S": T("c:sands")},
    "pattern": ["SSS", "SCG", "GGG"], "result": {"id": "createdieselgenerators:asphalt_block", "count": 8}}
REWRITES["createdieselgenerators:mixing/asphalt_block"] = {
    "type": "create:mixing", "heat_requirement": "heated",
    "ingredients": [I("minecraft:gravel"), I("minecraft:gravel"), T("c:sands"), T("c:sands"),
                    {"type": "fluid_stack", "fluid": "oritech:still_heavy_oil", "amount": 100}],
    "results": [{"id": "createdieselgenerators:asphalt_block", "count": 4}]}
EXTRA["createaddition:crafting/straw_to_farmersdelight_straw"] = {
    "type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": [I("createaddition:straw")], "result": {"id": "farmersdelight:straw", "count": 1}}

# --- Wave 3 consolidation: 1:1 conversions so old stock becomes the survivor
def _conv(src, dst):
    return {"type": "minecraft:crafting_shapeless", "ingredients": [I(src)], "result": {"id": dst, "count": 1}}
EXTRA["createaddition:crafting/zinc_sheet_to_chemlib_zinc_plate"] = _conv("createaddition:zinc_sheet", "chemlib:zinc_plate")
for _it, _sv in CATWALKS.items():
    EXTRA[f"{AE}:crafting/{_it}_to_createdeco"] = _conv(f"{AE}:{_it}", _sv)
EXTRA[f"{AE}:crafting/steel_door_to_alloyed"] = _conv(f"{AE}:steel_door", "alloyed:steel_door")
EXTRA[f"{AE}:crafting/steel_hatch_to_alloyed"] = _conv(f"{AE}:steel_hatch", "alloyed:steel_trapdoor")
