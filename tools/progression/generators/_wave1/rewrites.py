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
REWRITES["create_new_age:crushing/radioactive_thorium"] = {
    "type": "create:crushing", "processing_time": 400, "ingredients": [I("create_new_age:thorium")],
    "results": [{"id": "create_new_age:radioactive_thorium", "chance": 0.1}, {"id": "minecraft:iron_nugget", "chance": 0.7}]}
REWRITES["create_new_age:sequenced_assembly/nuclear_fuel"] = {
    "type": "create:sequenced_assembly", "ingredient": I("create_new_age:radioactive_thorium"), "loops": 1,
    "transitional_item": {"id": "create_new_age:incomplete_fuel"},
    "sequence": [
        {"type": "create:pressing", "ingredients": [I("create_new_age:incomplete_fuel")], "results": [{"id": "create_new_age:incomplete_fuel"}]},
        {"type": "create:deploying", "ingredients": [I("create_new_age:incomplete_fuel"), T("c:plates/lead")], "results": [{"id": "create_new_age:incomplete_fuel"}]},
        {"type": "create:pressing", "ingredients": [I("create_new_age:incomplete_fuel")], "results": [{"id": "create_new_age:incomplete_fuel"}]}],
    "results": [{"id": "create_new_age:nuclear_fuel"}]}
REWRITES["create_new_age:sequenced_assembly/reactor_casing"] = {
    "type": "create:sequenced_assembly", "ingredient": I("minecraft:bricks"), "loops": 1,
    "transitional_item": {"id": "create_new_age:incomplete_reactor_casing"},
    "sequence": [
        {"type": "create:deploying", "ingredients": [I("create_new_age:incomplete_reactor_casing"), T("c:plates/lead")], "results": [{"id": "create_new_age:incomplete_reactor_casing"}]},
        {"type": "create:deploying", "ingredients": [I("create_new_age:incomplete_reactor_casing"), T("c:ingots/platinum")], "results": [{"id": "create_new_age:incomplete_reactor_casing"}]},
        {"type": "create:pressing", "ingredients": [I("create_new_age:incomplete_reactor_casing")], "results": [{"id": "create_new_age:incomplete_reactor_casing"}]}],
    "results": [{"id": "create_new_age:reactor_casing", "count": 4}]}
REWRITES["create_new_age:mechanical_crafting/reactor_rod"] = {
    "type": "create:mechanical_crafting", "category": "misc", "accept_mirrored": True,
    "key": {"C": I("create_new_age:reactor_casing"), "F": I("create_new_age:nuclear_fuel"), "G": I("create_new_age:reactor_glass"), "P": T("c:plates/platinum")},
    "pattern": ["CPPPC", " GFG ", " GFG ", "CPPPC"], "result": {"id": "create_new_age:reactor_rod", "count": 2}}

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
    "key": {"B": T("c:storage_blocks/brass"), "F": I("create:fluid_tank"), "P": I("createdieselgenerators:engine_piston"), "Q": I("minecraft:flint_and_steel"), "S": T("c:plates/plastic")},
    "pattern": [" Q ", "PBP", "SFS"], "result": {"id": "createdieselgenerators:diesel_engine", "count": 1}}
REWRITES["createdieselgenerators:crafting/large_diesel_engine"] = {
    "type": "minecraft:crafting_shaped",
    "key": {"A": I("create:andesite_alloy"), "B": T("c:plates/plastic"), "D": I("createdieselgenerators:diesel_engine"), "S": T("c:plates/brass")},
    "pattern": [" A ", "SDS", " B "], "result": {"id": "createdieselgenerators:large_diesel_engine", "count": 1}}
REWRITES["createdieselgenerators:crafting/burner"] = {
    "type": "minecraft:crafting_shaped",
    "key": {"A": I("create:andesite_alloy"), "B": I("create:empty_blaze_burner"), "F": I("minecraft:flint_and_steel"), "I": T("c:ingots/bronze"), "S": I("create:shaft")},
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
ae("asphalt_line_white", {"A": I("tfmg:asphalt"), "W": T("c:dyes/white")}, ["AAA", "AWA", "AAA"], "asphalt_line_white", 8, "building")
ae("asphalt_line_yellow", {"A": I("tfmg:asphalt"), "W": T("c:dyes/yellow")}, ["AAA", "AWA", "AAA"], "asphalt_line_yellow", 8, "building")
REWRITES["createbiomass:mixing/liquid_biomass_mixing"] = None
