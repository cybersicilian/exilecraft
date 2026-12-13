# Ledger rows for the create-power family. (mod, item, name, kind, act, gate, station, skill, level, change, mechanism, replaced_by, notes)
CA = "createaddition"
NA = "create_new_age"
BIO = "createbiomass"
DG = "createdieselgenerators"
AE = "light_bulb_addon_create_crafts_and__addions"
BM = "create_better_motors"
PG = "powergrid"
ST = "create_stats"
EB = "exile:engineering_bench"
WB = "exile:workbench"
MC = "create:mechanical_crafter"

R = []
def r(mod, item, name, kind, act, gate, station="", skill="", level="", change="keep", mech="none", rep="", notes=""):
    R.append([mod, item, name, kind, str(act), gate, station, skill, str(level), change, mech, rep, notes])

# ---------------------------------------------------------------- Crafts & Additions: the one wire, alternator and motor
r(CA, f"{CA}:*", "Crafts & Additions (rest)", "item", 3, "Act 3 electricity: copper wire from the rolling mill, bronze in the machines", EB, "engineering", 15, "keep", "none", "", "Fallback row; specific rows below")
r(CA, f"{CA}:alternator", "Alternator", "block", 3, "Engineering 15 at the mechanical crafter; bronze plates (Act 3) in the stator", MC, "engineering", 15, "recipe", "datapack", "", "The one rotation-to-FE bridge. Config: fe_at_max_rpm 96, so 16,384 su (164 kW) in gives 144 kW out (88%)")
r(CA, f"{CA}:electric_motor", "Electric Motor", "block", 3, "Engineering 15 at the mechanical crafter; bronze plates (Act 3)", MC, "engineering", 15, "recipe", "datapack", "", "The one FE-to-rotation motor: 192 kW in for 164 kW of rotation (85%). Motor then alternator loses 25%, so no loop makes power")
r(CA, f"{CA}:electric_pump", "Electric Pump", "block", 3, "Engineering 15; capacitor (Act 3)", MC, "engineering", 15, "config", "config", "", "pump_fe_at_max_rpm 120 -> 6 FE/t (12 kW), a pump plus a motor's loss, not 240 kW")
r(CA, f"{CA}:servo_motor", "Servo Motor", "block", 3, "Engineering 15; an electric motor and a mechanical bearing", EB, "engineering", 15, "gate", "none", "", "New verb: turns a set angle")
r(CA, f"{CA}:rolling_mill", "Rolling Mill", "block", 1, "Engineering 5; iron plates (Act 1)", EB, "engineering", 5, "keep", "none", "", "The one machine that rolls rods and wires (Diesel's wire cutters and hammer cut)")
r(CA, f"{CA}:*_rod", "Metal rods", "item", 1, "Rolling mill (Act 1)", "createaddition:rolling_mill", "engineering", 5, "keep", "none", "", "Copper, iron, brass at Act 1")
r(CA, f"{CA}:*_wire", "Metal wires", "item", 1, "Rolling mill (Act 1)", "createaddition:rolling_mill", "engineering", 5, "keep", "none", "", "Copper and iron at Act 1. Wire ratings (Advanced Electricity overload): copper 256, gold 1024, electrum 8196 FE/t, i.e. 512 kW, 2 MW, 16 MW")
r(CA, f"{CA}:gold_*", "Gold rod, wire, spool", "item", 2, "Gold (Act 2) on the rolling mill", "createaddition:rolling_mill", "engineering", 10, "keep", "none", "", "Logical completion: copper, gold, electrum carry different current")
r(CA, f"{CA}:electrum_*", "Electrum ingot, nugget, block, sheet, rod, wire, spool", "item", 2, "Electrum (Au + Ag, Act 2) from the mixer", "create:mechanical_mixer", "smithing", 10, "keep", "none", "", "One electrum: Almost Unified picks the item (materials family). If it picks another mod's, these become merge")
r(CA, f"{CA}:electrum_amulet", "Pale Gold Amulet", "item", "-", "Cut (gear and accessory rule)", "", "", "", "cut", "datapack", "Exile Frontier accessories (Curios)", "Accessories are Frontier's; ask gear family for an idea carry-over")
r(CA, f"{CA}:spool", "Empty Spool", "item", 1, "Iron (Act 1)", EB, "engineering", 5, "keep")
r(CA, f"{CA}:copper_spool", "Copper Spool", "item", 1, "Copper wire (Act 1)", EB, "engineering", 5, "keep", "none", "", "A coil of copper wire: the part in the alternator, motor, pump, tesla coil and portable energy interface. Overhead wire is IE's LV coil (#1044, IE call 4a)")
r(CA, f"{CA}:festive_spool", "Festive Spool", "item", "-", "Cut: IE's coils are the one overhead wire (IE call 4a)", "", "", "", "cut", "datapack", "fairylights:hanging_lights", "#1044: recipe removed by rule, hidden; CA's wire network goes with its connectors")
r(CA, f"{CA}:connector", "Small Connector", "block", "-", "Cut: IE's coils are the one overhead wire (IE call 4a)", "", "", "", "cut", "datapack", "immersiveengineering:connector_lv", "#1044: recipe removed by rule, hidden; CA's wire network goes with its connectors")
r(CA, f"{CA}:large_connector", "Large Connector", "block", "-", "Cut: IE's coils are the one overhead wire (IE call 4a)", "", "", "", "cut", "datapack", "immersiveengineering:connector_mv", "#1044: recipe removed by rule, hidden; CA's wire network goes with its connectors")
r(CA, f"{CA}:small_light_connector", "Small Connector With Light", "block", "-", "Cut: IE's coils are the one overhead wire (IE call 4a)", "", "", "", "cut", "datapack", "immersiveengineering:connector_lv", "#1044: recipe removed by rule, hidden; CA's wire network goes with its connectors")
r(CA, f"{CA}:capacitor", "Capacitor", "item", 3, "Copper and zinc plates with a bronze plate (Act 3)", EB, "engineering", 15, "recipe", "datapack", "", "Gates every powered machine of the family to Act 3")
r(CA, f"{CA}:modular_accumulator", "Accumulator", "block", 3, "Capacitor (Act 3) and electrum wire", EB, "engineering", 15, "gate", "none", "", "THE battery from Act 3 (Advanced Electricity's low-voltage battery, Power Grid, Stats banks cut); Oritech's join at Act 7")
r(CA, f"{CA}:accumulator", "Accumulator (legacy)", "block", 3, "Legacy block, no recipe", "", "", "", "hide", "none", "createaddition:modular_accumulator")
r(CA, f"{CA}:tesla_coil", "Tesla Coil", "block", 3, "Engineering 15 at the mechanical crafter; capacitor (Act 3)", MC, "engineering", 15, "gate", "none", "", "The one charging machine (New Age's energisers cut). Charging deoxidizes copper (electro-reduction) and charges certus (AE2)")
r(CA, f"{CA}:portable_energy_interface", "Portable Energy Interface", "block", 3, "Copper spool and brass casing", EB, "engineering", 15, "gate", "none", "", "Powers contraptions (new place: a moving machine)")
r(CA, f"{CA}:redstone_relay", "Redstone Relay", "block", "-", "Cut: IE's coils are the one overhead wire (IE call 4a)", "", "", "", "cut", "datapack", "immersiveengineering:redstone_breaker", "#1044: recipe removed by rule, hidden; CA's wire network goes with its connectors")
r(CA, f"{CA}:barbed_wire", "Barbed Wire", "block", 1, "Iron wire (Act 1)", WB, "construction", 5, "keep", "none", "", "Passive fence that hurts; the powered one is Advanced Electricity's electric fence")
r(CA, f"{CA}:digital_adapter", "Digital Adapter", "block", 3, "Needs ComputerCraft, not in the pack", "", "", "", "hide", "datapack", "", "Uncraftable without ComputerCraft")
r(CA, f"{CA}:creative_energy", "Creative Generator", "block", 0, "Creative only", "", "", "", "hide", "none")
r(CA, f"{CA}:connector_old", "Connector (legacy)", "block", 3, "Legacy", "", "", "", "hide", "none")
r(CA, f"{CA}:copper_wire_casing", "Copper wire casing (internal)", "block", 3, "Internal block", "", "", "", "hide", "none")
r(CA, f"{CA}:brass_figurine", "Brass Figurine (unused name)", "item", 1, "Lang key only, no item", "", "", "", "hide", "none")
r(CA, f"{CA}:copper_goblet", "Copper Goblet (unused name)", "item", 1, "Lang key only, no item", "", "", "", "hide", "none")
r(CA, f"{CA}:gold_goblet", "Gold Goblet (unused name)", "item", 1, "Lang key only, no item", "", "", "", "hide", "none")
r(CA, f"{CA}:bronze_rod", "Bronze Rod (unused name)", "item", 3, "Lang key only, no item", "", "", "", "hide", "none")
r(CA, f"{CA}:liquid_blaze_burner", "Blaze Burner with Straw", "block", "-", "Cut: second liquid-fuel heater", "", "", "", "cut", "datapack", "createdieselgenerators:burner", "One liquid-fuel heater (Diesel's burner, Act 3); blaze heat stays create:blaze_burner. Its liquid_burning fuel list goes with it")
r(CA, f"{CA}:straw", "Straw", "item", 1, "Merged into Farmer's Delight straw (one straw)", "", "", "", "merge", "datapack", "farmersdelight:straw", "Converts 1:1 into FD straw (new shapeless recipe); create:rolling/bamboo and paper still roll it (create namespace)")
r(CA, f"{CA}:zinc_sheet", "Zinc Sheet", "item", 1, "Merged into ChemLib's zinc plate (the c:plates/zinc survivor)", "", "", "", "merge", "datapack", "chemlib:zinc_plate", "Wave 3: one zinc plate. CA's pressing/zinc_ingot removed (Create Deco's press recipe stays, unified to chemlib); 1:1 conversion recipe for old stock")
r(CA, f"{CA}:diamond_grit", "Diamond Grit", "item", 6, "Diamond (Act 6) crushed", "create:crushing_wheel", "engineering", 38, "keep", "none", "", "The c:dusts/diamond (Oritech and Tinkers recipes read the tag)")
r(CA, f"{CA}:diamond_grit_sandpaper", "Diamond Grit Sand Paper", "item", "-", "Cut: a longer-lasting sandpaper is a number, not a verb", "", "", "", "cut", "datapack", "create:sand_paper", "Wave 3")
r(CA, f"{CA}:cake_base*", "Cake Base, Baked Cake Base", "item", 1, "Dough, egg, sugar in the compactor; smoker", "exile:kitchen", "cooking", 5, "keep", "none", "", "Food family: add to the food table")
r(CA, f"{CA}:*_cake", "Chocolate Cake, Honey Cake", "block", 1, "Baked cake base filled with chocolate or honey", "exile:kitchen", "cooking", 5, "keep", "none", "", "Food family: add to the food table")
r(CA, f"{CA}:biomass", "Biomass", "item", "-", "Cut: second biomass line", "", "", "", "cut", "datapack", "createbiomass:biomass_powder", "One biomass line (Create: Biomass)")
r(CA, f"{CA}:biomass_pellet", "Biomass Pellet", "item", "-", "Cut: second biomass pellet", "", "", "", "cut", "datapack", "createbiomass:bio_pellet")
r(CA, f"{CA}:biomass_pellet_block", "Biomass Pallet", "block", 1, "Nine bio-pellets (Create: Biomass)", WB, "construction", 5, "recipe", "datapack", "", "Kept as the storage block of createbiomass:bio_pellet (logical completion: fuels have a block). Fuel table: 22.5 MJ")
r(CA, f"{CA}:bioethanol*", "Bioethanol, Bucket of Biofuel", "fluid", "-", "Cut: second ethanol", "", "", "", "cut", "datapack", "createdieselgenerators:ethanol", "One ethanol, from fermentation")
r(CA, f"{CA}:seed_oil*", "Seed Oil, Bucket of Seed Oil", "fluid", "-", "Cut: second plant oil", "", "", "", "cut", "datapack", "createdieselgenerators:plant_oil")
r(CA, f"recipe:{CA}:charging/deoxidize_*", "Charging removes oxidation", "recipe", 3, "Tesla coil (Act 3)", "createaddition:tesla_coil", "engineering", 15, "keep", "none", "", "Electro-reduction of copper patina")
r(CA, f"recipe:{CA}:charging/electrify_*", "Charging gold into electrum", "recipe", "-", "Cut: gold does not become electrum without silver", "", "", "", "cut", "datapack", f"recipe:{CA}:mixing/electrum", "One electrum recipe (Au + Ag)")
r(CA, f"recipe:{CA}:charging/channeling", "Charging a book into an enchanted book", "recipe", "-", "Cut: enchanting is one path", "", "", "", "cut", "datapack", "Apotheosis through the Arcana bench")
r(CA, f"recipe:{CA}:mixing/electrum", "Electrum (Au + Ag)", "recipe", 2, "Gold and silver (Act 2) in the mixer", "create:mechanical_mixer", "smithing", 10, "keep", "none", "", "The Create tier of the one electrum recipe; oritech:mixing/compat/create/electrum is a second copy (late-tech to cut)")
r(CA, f"recipe:{CA}:mixing/netherrack", "Netherrack from cobble and cinder flour", "recipe", 4, "Cinder flour and lava (Act 4, Nether)", "create:mechanical_mixer", "engineering", 22, "keep")
r(CA, f"recipe:{CA}:mixing/biomass*", "Biomass from plants", "recipe", "-", "Cut with CA biomass", "", "", "", "cut", "datapack", "createbiomass:milling/biomass_from_sources")
r(CA, f"recipe:{CA}:compat/tconstruct/*", "Tinkers alloys in the mixer", "recipe", "-", "Cut: a second recipe for each alloy", "", "", "", "cut", "datapack", "the one alloy recipe each (materials family, Core recipe file)")
r(CA, f"recipe:{CA}:liquid_burning/*", "Liquid blaze burner fuels", "recipe", "-", "Cut with the liquid blaze burner", "", "", "", "cut", "datapack", "exile/fuels (the one fuel table)")
r(CA, f"recipe:{CA}:compat/thermal/*", "Thermal fuels", "recipe", "-", "Cut with the liquid blaze burner", "", "", "", "cut", "datapack", "exile/fuels (the one fuel table)")
r(CA, f"recipe:{CA}:compat/mekanism/*", "Mekanism compat", "recipe", "-", "Mekanism is cut", "", "", "", "cut", "datapack", "create:sandpaper_polishing (rose quartz)")
r(CA, f"recipe:{CA}:compat/ae2/charged_certus_quartz", "Charged certus on the tesla coil", "recipe", 7, "Certus (Act 7)", "createaddition:tesla_coil", "engineering", 46, "keep", "none", "", "Same recipe as AE2's charger on a second machine (allowed)")
r(CA, f"recipe:{CA}:rolling/*", "Rolling rods and wires", "recipe", 1, "Rolling mill", "createaddition:rolling_mill", "engineering", 5, "keep")
r(CA, "mechanic:ca_fe_network", "The FE network (connectors and spools)", "mechanic", 3, "First electricity at Act 3 (the Mossback Engine)", "", "engineering", 15, "config", "config", "", "Units: 1 FE = 100 J, 1 FE/t = 2 kW. Every conversion loses (88% alternator, 85% motor)")

# ---------------------------------------------------------------- Create: New Age: kept only for Act 7 sunlight heat and Act 8 fission
r(NA, f"{NA}:*_energiser", "Basic, Advanced, Reinforced Energiser", "block", "-", "Cut: second charging machine; tiers are numbers", "", "", "", "cut", "datapack", "createaddition:tesla_coil")
r(NA, f"{NA}:*motor*", "New Age motors and extensions", "block", "-", "Cut: second motor line; tiers are numbers", "", "", "", "cut", "datapack", "createaddition:electric_motor")
r(NA, f"{NA}:generator_coil", "Generator Coil", "block", "-", "Cut: second alternator", "", "", "", "cut", "datapack", "createaddition:alternator")
r(NA, f"{NA}:carbon_brushes", "Carbon Brushes", "block", "-", "Cut with the generator coil", "", "", "", "cut", "datapack", "createaddition:alternator")
r(NA, f"{NA}:*magnet*", "Magnets, magnetite block", "block", "-", "Cut with the generator coil; magnetite is iron ore (ore data pack)", "", "", "", "cut", "datapack", "createaddition:alternator", "Its magnetite blobs no longer generate (biome modifier set to none)")
r(NA, f"{NA}:*wire*", "New Age wires", "item", "-", "Cut: second wire system", "", "", "", "cut", "datapack", "immersiveengineering:wirecoil_copper")
r(NA, f"{NA}:electrical_connector", "Electrical Connector", "block", "-", "Cut: second connector", "", "", "", "cut", "datapack", "immersiveengineering:connector_lv")
r(NA, f"{NA}:overcharged_*", "Overcharged iron, gold, diamond and sheets", "item", "-", "Cut with the energisers", "", "", "", "cut", "datapack", "createaddition:tesla_coil")
r(NA, f"{NA}:*circuit", "Blank and Copper Circuit", "item", "-", "Cut: second circuit part", "", "", "", "cut", "datapack", "create:electron_tube")
r(NA, f"{NA}:heater", "Heater", "block", "-", "Cut: FE-to-heat for boilers repeats the burner", "", "", "", "cut", "datapack", "createdieselgenerators:burner")
r(NA, f"{NA}:heat_pump", "Heat Pump", "block", "-", "Cut", "", "", "", "cut", "datapack", "create_new_age:heat_pipe")
r(NA, f"{NA}:stirling_engine", "Stirling Engine", "block", "-", "Cut: second heat-to-rotation engine", "", "", "", "cut", "datapack", "create:steam_engine")
r(NA, f"{NA}:lamp_post", "Lamp Post", "block", "-", "Cut: one electric lamp line", "", "", "", "cut", "datapack", f"{AE}:street_lamp")
r(NA, f"{NA}:street_light", "Street Light", "block", "-", "Cut: one electric lamp line", "", "", "", "cut", "datapack", f"{AE}:street_lamp")
r(NA, f"{NA}:incomplete_enchanted_golden_apple", "Incomplete Enchanted Golden Apple", "item", "-", "Cut: makes a loot-only item from gold blocks", "", "", "", "cut", "datapack", "loot (minecraft:enchanted_golden_apple)")
r(NA, f"{NA}:advanced_solar_heating_plate", "Advanced Solar Heating Plate", "block", "-", "Cut: a bigger number of the same plate", "", "", "", "cut", "datapack", "oritech:big_solar_panel_block")
r(NA, f"{NA}:basic_solar_heating_plate", "Basic Solar Heating Plate", "block", "-", "Cut: sunlight as boiler fuel", "", "", "", "cut", "datapack", "oritech:big_solar_panel_block", "Ian 2026-11-30 (#1106): the factory engine grid (biomass burner Act 6, geothermal vents Act 7) and Oritech's big solar panel (Act 8) cover it, so New Age leaves the pack")
r(NA, f"{NA}:heat_pipe", "Heat Pipe", "block", "-", "Cut with the solar heating plate", "", "", "", "cut", "datapack", "oritech:big_solar_panel_block", "Ian 2026-11-30 (#1106): the factory engine grid (biomass burner Act 6, geothermal vents Act 7) and Oritech's big solar panel (Act 8) cover it, so New Age leaves the pack")
r('create_new_age', 'create_new_age:thorium_ore', 'Thorium Ore', 'block', '-', 'Mining 55; the ore data pack should place it in an Act 8 band', '', '', '', 'cut', 'datapack', 'oritech:uranium_crystal (uranium ore)', "Ian 2026-11-29: Oritech's uranium reactor is the one fission reactor; New Age's thorium reactor is cut (ore placement removed by biome modifier)")
r('create_new_age', 'create_new_age:thorium', 'Thorium', 'item', '-', 'Mined thorium ore', '', '', '', 'cut', 'datapack', 'oritech:raw_uranium', "Ian 2026-11-29: Oritech's uranium reactor is the one fission reactor; New Age's thorium reactor is cut")
r('create_new_age', 'create_new_age:radioactive_thorium', 'Radioactive Thorium', 'item', '-', 'Crushed thorium (no XP nugget)', '', '', '', 'cut', 'datapack', 'oritech:uranium_dust', "Ian 2026-11-29: Oritech's uranium reactor is the one fission reactor; New Age's thorium reactor is cut")
r('create_new_age', 'create_new_age:*fuel', 'Nuclear Fuel, Incomplete Fuel', 'item', '-', 'Radioactive thorium clad in lead plates (Act 2 lead, Act 8 thorium)', '', '', '', 'cut', 'datapack', 'oritech:uranium_pellet', "Ian 2026-11-29: Oritech's uranium reactor is the one fission reactor; New Age's thorium reactor is cut")
r('create_new_age', 'create_new_age:reactor_*', 'Reactor glass, rod, heat vent, fuel acceptor', 'block', '-', 'Reactor casing (Act 8)', '', '', '', 'cut', 'datapack', 'oritech:reactor_controller (Oritech reactor)', "Ian 2026-11-29: Oritech's uranium reactor is the one fission reactor; New Age's thorium reactor is cut")
r('create_new_age', 'create_new_age:*reactor_casing', 'Reactor Casing', 'block', '-', 'Bricks, lead plates and platinum (Act 8)', '', '', '', 'cut', 'datapack', 'oritech:reactor_wall', "Ian 2026-11-29: Oritech's uranium reactor is the one fission reactor; New Age's thorium reactor is cut")
r('create_new_age', 'create_new_age:reactor_rod', 'Reactor Rod', 'block', '-', 'Reactor casing, nuclear fuel, platinum plates (Act 8)', '', '', '', 'cut', 'datapack', 'oritech:reactor_rod', "Ian 2026-11-29: Oritech's uranium reactor is the one fission reactor; New Age's thorium reactor is cut")
r(NA, f"{NA}:*corium", "Corium, Solid Corium", "block", "-", "A melted-down thorium reactor", "", "", "", "cut", "none", "none (jar dropped, #1106)", "Ian 2026-11-29: Oritech's uranium reactor is the one fission reactor; New Age's thorium reactor is cut")
r('create_new_age', 'recipe:create_new_age:mixing/thorium', 'Thorium from stone and clay', 'recipe', '-', 'Cut: an infinite ore source', '', '', '', 'cut', 'datapack', 'oritech:uranium_crystal (uranium ore)', 'Nothing infinite before Act 7, and ore comes from ore')
r(NA, f"recipe:{NA}:energising/*", "Energising", "recipe", "-", "Cut with the energisers", "", "", "", "cut", "datapack", "createaddition:charging (tesla coil)")
r('create_new_age', 'mechanic:new_age_radiation', 'Reactor radiation', 'mechanic', '-', "Fission (Act 8) is the hazards rule's radiation", '', '', '', 'cut', 'datapack', 'mechanic:oritech:reactor', "Ian 2026-11-29: Oritech's uranium reactor is the one fission reactor; New Age's thorium reactor is cut")

# ---------------------------------------------------------------- Create: Biomass: the one solid biofuel line
r(BIO, f"{BIO}:biomass_mush", "Biomass Mush", "item", 1, "Saplings, leaves and plants milled", "create:millstone", "farming", 5, "retag", "datapack", "", "createbiomass:biomass_sources now also takes leaves, flowers, grass, ferns, vines and kelp (CA's biomass inputs)")
r(BIO, f"{BIO}:biomass_powder", "Biomass Powder", "item", 1, "Crushed mush", "create:crushing_wheel", "engineering", 5, "keep", "none", "", "Fuel table: 0.5 MJ")
r(BIO, f"{BIO}:bio_pellet", "Bio-Pellet", "item", 1, "Two mush and a charcoal in the compactor", "create:mechanical_press", "engineering", 5, "keep", "none", "", "THE solid biofuel. Fuel table: 2.5 MJ (between wood and charcoal)")
r(BIO, f"{BIO}:mechanical_fertilizer", "Mechanical Fertilizer", "item", 1, "Biomass powder, bone meal and clay, heated mixing", "create:mechanical_mixer", "farming", 5, "hook", "core-hook", "Exile Core soil nutrients (#21)", "Should restore N and P on a field instead of bone-meal growth; until the soil hook it behaves as the mod ships")
r(BIO, f"{BIO}:liquid_biomass_bucket", "Liquid Biomass Bucket", "item", "-", "Cut: a third liquid biofuel", "", "", "", "cut", "datapack", "createdieselgenerators:ethanol")
r(BIO, f"{BIO}:bio_charged_cake", "Bio-Charged Cake", "item", "-", "Cut: a second superheat cake", "", "", "", "cut", "datapack", "create:blaze_cake")
r(BIO, "mechanic:createbiomass_efficiency", "Biomass fuel efficiency", "mechanic", 1, "Fuel values come from exile/fuels", "", "", "", "hook", "core-hook", "exile/fuels (#35)", "biomassEfficiency stays 1.0; the table sets MJ")

# ---------------------------------------------------------------- Create Diesel Generators: the one combustion engine, fermentation, biofuels
r(DG, f"{DG}:*", "Diesel Generators (rest)", "item", 1, "Create parts (Act 1)", WB, "construction", 5, "keep", "none", "", "Fallback row")
r(DG, f"{DG}:diesel_engine", "Diesel Engine", "block", 7, "Engineering 46; steel pistons (Act 4) and plastic (Act 7)", EB, "engineering", 46, "recipe", "datapack", "", "THE combustion engine (Act 7): liquid fuel to rotation. Burns Oritech diesel and biodiesel; spark is flint (flint and steel is cut)")
r(DG, f"{DG}:large_diesel_engine", "Modular Diesel Engine", "block", 7, "A diesel engine and plastic (Act 7)", EB, "engineering", 46, "recipe", "datapack", "", "Kept for its verb: the engine is built longer, cylinder by cylinder (a multiblock)")
r(DG, f"{DG}:huge_diesel_engine", "Huge Diesel Engine", "block", "-", "Cut: a bigger number of the same engine", "", "", "", "cut", "config", "createdieselgenerators:large_diesel_engine", "Config: Huge Diesel Engines = false")
r(DG, f"{DG}:powered_engine_shaft", "Powered Engine Shaft", "block", 7, "Part of the modular engine", "", "engineering", 46, "keep")
r(DG, f"{DG}:engine_piston", "Engine Piston", "item", 4, "Steel plate (Act 4) and a shaft", EB, "engineering", 22, "recipe", "datapack")
r(DG, f"{DG}:engine_silencer", "Engine Silencer", "item", 7, "Iron, wool, pipe", EB, "engineering", 46, "keep", "none", "", "Verb: a quiet engine")
r(DG, f"{DG}:engine_turbocharger", "Engine Turbocharger", "item", "-", "Cut: twice the speed is a number", "", "", "", "cut", "datapack", "createdieselgenerators:large_diesel_engine")
r(DG, f"{DG}:burner", "Burner", "block", 3, "Bronze (Act 3), flint and an empty blaze burner", EB, "engineering", 15, "recipe", "datapack", "", "THE liquid-fuel heater (Hot heat from ethanol, plant oil, biodiesel); fuel values from exile/fuels")
r(DG, f"{DG}:basin_lid", "Basin Lid", "block", 1, "Andesite alloy and a clock", WB, "engineering", 5, "keep", "none", "", "Fermentation in a basin")
r(DG, f"{DG}:bulk_fermenter", "Bulk Fermenter", "block", 3, "Barrels and bronze plates (Act 3)", EB, "engineering", 15, "recipe", "datapack", "", "Second machine for the same fermenting recipe, faster (allowed)")
r(DG, f"{DG}:ethanol*", "Ethanol", "fluid", 1, "Fermented sugar, apples, potatoes, cane", "createdieselgenerators:basin_lid", "alchemy", 5, "keep", "none", "", "THE ethanol (CA bioethanol and Biomass's liquid cut). Fuel table: 12 MJ per bucket. Materials: unify with ChemLib ethanol if it has one")
r(DG, f"{DG}:plant_oil*", "Plant Oil", "fluid", 1, "Seeds in the compactor", "create:mechanical_press", "farming", 5, "keep", "none", "", "THE plant oil (CA seed oil cut). Fuel table: 10 MJ per bucket")
r(DG, f"{DG}:biodiesel*", "Biodiesel", "fluid", 1, "Plant oil and ethanol in the mixer", "create:mechanical_mixer", "alchemy", 5, "keep", "none", "", "Fuel table: 18 MJ per bucket. Runs the diesel engine (Act 7) and the burner (Act 3)")
r(DG, f"{DG}:crude_oil*", "Crude Oil", "fluid", 7, "Merged into Oritech's crude oil (ruling R1)", "", "", "", "merge", "datapack", "oritech:still_oil", "One crude oil: Oritech's finite wells (Act 7). Oil chunks off by config")
r(DG, f"{DG}:diesel", "Diesel", "fluid", 7, "Merged into Oritech's diesel (ruling R1)", "", "", "", "merge", "datapack", "oritech:still_diesel", "Oritech's refinery (crude to heavy oil to diesel) is the one refinery; same c:fluid/diesel tag, which the engines burn. Fuel table: 24 MJ per bucket")
r(DG, f"{DG}:diesel_bucket", "Diesel Bucket", "item", 7, "Merged into Oritech's diesel (ruling R1)", "", "", "", "merge", "datapack", "oritech:still_diesel_bucket")
r(DG, f"{DG}:gasoline*", "Gasoline", "fluid", "-", "Cut: the one refinery (Oritech's) makes no gasoline", "", "", "", "cut", "datapack", "oritech:still_diesel", "Engines run on diesel and biodiesel")
r(DG, f"{DG}:distillation_*", "Distillation Controller, Distillation Tank", "block", "-", "Cut: second refinery", "", "", "", "cut", "datapack", "oritech:refinery_block", "Ruling R1: Oritech's refinery makes diesel from crude, so it is the one refinery")
r(DG, f"{DG}:pumpjack_*", "Pumpjack parts", "block", "-", "Cut: second oil well", "", "", "", "cut", "datapack", "oritech:pump_block", "Oil chunks off (config); one crude oil, Oritech's finite wells (R1)")
r(DG, f"{DG}:oil_scanner*", "Oil Scanner", "item", "-", "Cut with the oil chunks", "", "", "", "cut", "datapack", "Oritech's oil springs (visible in the world)")
r(DG, f"{DG}:oil_barrel", "Oil Barrel", "block", "-", "Cut: second fluid tank", "", "", "", "cut", "datapack", "create:fluid_tank")
r(DG, f"{DG}:canister", "Canister", "block", 1, "Barrel and iron plates", WB, "engineering", 5, "keep", "none", "", "The one portable fluid can (fuel for vehicles)")
r(DG, f"{DG}:*cement*", "Cement (16 colours) and buckets", "fluid", "-", "Cut: concrete is TFMG's and vanilla's", "", "", "", "cut", "datapack", "tfmg:concrete", "materials keeps TFMG concrete")
r(DG, f"{DG}:*_concrete_encased_fluid_pipe", "Concrete encased fluid pipes", "block", "-", "Cut with cement", "", "", "", "cut", "datapack", "create:encased_fluid_pipe")
r(DG, f"{DG}:asphalt_*", "Asphalt block, slab, stairs", "block", 7, "Gravel and sand bound with Oritech heavy oil (Act 7)", WB, "construction", 46, "recipe", "datapack", "", "THE asphalt (ruling R1); its crude-oil recipes now take heavy oil from the one refinery")
r(DG, f"{DG}:chemical_*", "Chemical Sprayer, Chemical Turret", "item", "-", "Cut: a weapon and a turret (gear rule)", "", "", "", "cut", "datapack", "Tinkers and Create Big Cannons (gear and vehicles families)")
r(DG, f"{DG}:kelp_handle", "Kelp Handle", "item", "-", "Cut with the sprayer", "", "", "", "cut", "datapack", "Tinkers (gear family)")
r(DG, f"{DG}:entity_filter", "Entity Filter", "item", "-", "Cut with the turret", "", "", "", "cut", "datapack", "Create Big Cannons (vehicles family)")
r(DG, f"{DG}:lighter*", "Lighter", "item", "-", "Cut: a second fire starter", "", "", "", "cut", "datapack", "minecraft:flint_and_steel")
r(DG, f"{DG}:hammer", "Hammer", "item", "-", "Cut: hand sheets are the forge's hand tier", "", "", "", "cut", "datapack", "exile:forge (hand tier), create:mechanical_press")
r(DG, f"{DG}:wire_cutters*", "Wire Cutters", "item", "-", "Cut: wires are rolled", "", "", "", "cut", "datapack", "createaddition:rolling_mill")
r(DG, f"{DG}:mold*", "Molds", "item", "-", "Cut: compression molding repeats vanilla and Create recipes", "", "", "", "cut", "datapack", "create:mechanical_press")
r(DG, f"{DG}:sheet_metal_panel", "Sheet Metal Panel", "block", 1, "Two iron plates riveted with two iron nuggets (molding cut)", WB, "construction", 5, "recipe", "datapack", "", "New crafting recipe in place of compression molding")
r(DG, f"{DG}:wood_chip", "Wood Chip", "item", 1, "Crushed wooden things", "create:crushing_wheel", "logging", 5, "keep", "none", "", "c:dusts/wood: sawdust. Fuel table: 0.2 MJ")
r(DG, f"{DG}:chip_wood_*", "Chip wood block, slab, stairs, beam", "block", 1, "Wood chips", WB, "construction", 5, "keep", "none", "", "Particleboard decor; in minecraft:planks (decor family: Every Compat completes the set if wanted)")
r(DG, f"{DG}:andesite_girder*", "Andesite Girder, encased shaft, strut", "block", 0, "Andesite alloy", WB, "construction", 1, "keep", "none", "", "Logical completion of Create's metal girder in andesite")
r(DG, f"{DG}:track_layers_bag*", "Track Layer's Bag", "item", 3, "Leather and andesite alloy", WB, "engineering", 15, "keep", "none", "", "Vehicles family: lays track; check against trains' act")
r(DG, f"recipe:{DG}:basin_fermenting/*", "Other basin fermenting (dough, golden apple, spider eye, magma cream)", "recipe", "-", "Cut: a second recipe for each output", "", "", "", "cut", "datapack", "the existing vanilla and Create recipes")
r(DG, f"recipe:{DG}:bulk_fermenting/*", "Other bulk fermenting (lava from cobblestone, pulp, magma cream)", "recipe", "-", "Cut: lava from cobble is infinite; the rest repeat recipes", "", "", "", "cut", "datapack", "finite lava sources; Create's own pulp and magma recipes")
r(DG, f"recipe:{DG}:basin_fermenting/fermentable", "Ethanol by fermenting", "recipe", 1, "Basin with a lid", "createdieselgenerators:basin_lid", "alchemy", 5, "keep")
r(DG, f"recipe:{DG}:bulk_fermenting/fermentable", "Ethanol in the bulk fermenter", "recipe", 3, "Bulk fermenter", "createdieselgenerators:bulk_fermenter", "alchemy", 15, "keep")
r(DG, f"recipe:{DG}:hammering/*", "Hammering sheets", "recipe", "-", "Cut with the hammer", "", "", "", "cut", "datapack", "create:pressing")
r(DG, f"recipe:{DG}:wire_cutting/*", "Wire cutting", "recipe", "-", "Cut with the wire cutters", "", "", "", "cut", "datapack", "createaddition:rolling")
r(DG, f"recipe:{DG}:compression_molding/*", "Compression molding", "recipe", "-", "Cut with the molds", "", "", "", "cut", "datapack", "vanilla and Create recipes for the same items")
r(DG, f"recipe:{DG}:casting/*", "Casting chocolate bars", "recipe", "-", "Cut with the molds", "", "", "", "cut", "datapack", "create:bar_of_chocolate (Create's recipe)")
r(DG, f"recipe:{DG}:compat/*", "Compat recipes (CA, IE, Electro Energetics)", "recipe", "-", "Cut with the hammer and wire cutters", "", "", "", "cut", "datapack", "createaddition:rolling, create:pressing")
r(DG, f"recipe:{DG}:distillation/*", "Distilling crude oil", "recipe", "-", "Cut: refining is Oritech's (R1)", "", "", "", "cut", "datapack", "oritech:refinery/oilbase and oritech:refinery/heavyoil")
r(DG, f"recipe:{DG}:crushing/wood_chip_*", "Wood chips from wooden things", "recipe", 1, "Crushing wheels", "create:crushing_wheel", "engineering", 5, "keep")
r(DG, "mechanic:createdieselgenerators_oil_chunks", "Oil chunks (incl. infinite ones)", "mechanic", "-", "Cut: an infinite oil source and a second oil system", "", "", "", "cut", "config", "Oritech's finite wells (R1)", "Config: Disable normal oil chunks and Disable high oil chunks = true")
r(DG, "mechanic:createdieselgenerators_fuel_types", "Engine fuel values", "mechanic", 7, "Fuels come from the one fuel table", "", "", "", "hook", "core-hook", "exile/fuels (#35)", "Diesel 24, biodiesel 18, ethanol 12, plant oil 10 MJ per bucket; Core should drive the engines' burn rate from the table (unverified how the mod reads fuel types)")

# ---------------------------------------------------------------- Create: Advanced Electricity: the fittings of the one network
A = AE
r(A, f"{A}:*", "Advanced Electricity (rest)", "block", 3, "Act 3 electricity: CA copper wire and connectors", EB, "engineering", 15, "recipe", "datapack", "", "Fallback row. Every kept recipe now uses c: tags. Display unit set to W (config)")
CATWALKS = {'andesite_catwalk': 'createdeco:andesite_catwalk', 'andesite_catwalk_stairs': 'createdeco:andesite_catwalk_stairs', 'catwalk': 'createdeco:iron_catwalk', 'catwalk_stairs': 'createdeco:iron_catwalk_stairs', 'copper_catwalk': 'createdeco:copper_catwalk', 'copper_catwalk_stairs': 'createdeco:copper_catwalk_stairs'}
for it, sv in CATWALKS.items():
    r(A, f"{A}:{it}", it.replace('_', ' ').title(), "block", 1, "Merged into Create Deco's catwalks (one catwalk set)", "", "", "", "merge", "datapack", sv, "Wave 3: 1:1 conversion recipe for old stock")
r(A, f"{A}:*barrier*", "Road, chain, crowd and concrete barriers, barrier tape", "block", 1, "Iron, dyes, stone", WB, "construction", 5, "recipe", "datapack")
for it, nm in [("bollard", "Bollard"), ("construction_fence", "Construction Fence"), ("curb", "Curb"), ("sidewalk", "Sidewalk Tiles"), ("manhole", "Manhole Cover"), ("raised_floor", "Raised Floor Tile"), ("vent_duct", "Ventilation Duct"), ("reinforced_glass", "Reinforced Glass"), ("hazard_concrete", "Hazard Concrete"), ("traffic_cone", "Traffic Cone"), ("traffic_light", "Traffic Light"), ("fire_extinguisher", "Fire Extinguisher"), ("lab_door", "Lab Door"), ("security_door", "Security Door"), ("bunker_door", "Bunker Door"), ("key", "Key"), ("small_key", "Small Key")]:
    r(A, f"{A}:{it}", nm, "block", 1, "Iron and stone (Act 1)", WB, "construction", 5, "recipe", "datapack", "", "Decor of the electric era" if it not in ("key", "small_key") else "Locks the security doors")
for row in R[-2:]:
    row[3] = "item"
r(A, f"{A}:sign_*", "Safety signs", "block", 1, "Iron sheet and dyes", WB, "construction", 5, "recipe", "datapack")
r(A, f"{A}:flare_stack*", "Flare Stack and pipe", "block", 1, "Fluid tank, pipes, flint", WB, "engineering", 5, "hook", "core-hook", "Exile Core pollution (#16)", "Burns off gas: should add CO2 to the region's air")
r(A, f"{A}:asphalt", "Asphalt", "block", "-", "Cut: second asphalt", "", "", "", "cut", "datapack", "createdieselgenerators:asphalt_block")
r(A, f"{A}:asphalt_line_*", "Asphalt with white and yellow lines", "block", 7, "Diesel asphalt (Act 7) and dye", WB, "construction", 46, "recipe", "datapack", "", "Kept as the road-marking variants of the one asphalt")
r(A, f"{A}:steel_door", "Steel Door", "block", 4, "Merged into Alloyed's steel door (the one steel decor set)", "", "", "", "merge", "datapack", "alloyed:steel_door", "Wave 3; AE's recipe used iron sheets. 1:1 conversion recipe")
r(A, f"{A}:steel_hatch", "Steel Hatch", "block", 4, "Merged into Alloyed's steel trapdoor", "", "", "", "merge", "datapack", "alloyed:steel_trapdoor", "Wave 3; 1:1 conversion recipe")
r(A, f"{A}:blast_door*", "Blast Door", "block", 4, "Obsidian and iron blocks (Act 4)", WB, "construction", 22, "recipe", "datapack")
r(A, f"{A}:blast_door_part", "Blast door part (internal)", "block", 4, "Internal block", "", "", "", "hide", "none")
r(A, f"{A}:tab_icon", "Tab icon", "item", 0, "Creative tab icon", "", "", "", "hide", "none")
# electrical fittings, Act 3
for it, nm in [("light_bulb", "Light Bulb"), ("industrial_lamp", "Industrial Lamp"), ("alarm_lamp", "Alarm Lamp"), ("ceiling_light", "Ceiling Light Panel"), ("room_lamp", "Ceiling Lamp"), ("street_lamp", "Street Lamp"), ("exit_sign", "Emergency Exit Sign"), ("warning_beacon", "Warning Beacon")]:
    r(A, f"{A}:{it}", nm, "block", 3, "Copper wire; draws power from the CA network (Act 3)", EB, "engineering", 15, "recipe", "datapack", "", "THE electric lamp line (New Age, Power Grid, Stats lamps cut)")
r(A, f"{A}:fuse_*", "Fuses 16 A to 500 A", "item", 3, "Copper, gold or electrum wire and brick", EB, "engineering", 15, "recipe", "datapack", "", "New verb: overload protection. Ratings follow the wire materials (logical completion)")
r(A, f"{A}:fuse_10kw", "Heavy-Duty Fuse (10 kW)", "item", 4, "Sturdy sheet (Act 4) and an electrum spool", EB, "engineering", 22, "recipe", "datapack")
r(A, f"{A}:breaker_*", "Circuit breakers 16 A to 500 A", "item", 3, "A fuse and a lever", EB, "engineering", 15, "recipe", "datapack", "", "Resettable fuses")
for it, nm in [("afdd_16a", "Arc Fault Breaker 16 A"), ("burnt_fuse", "Blown Fuse"), ("fuse_box", "Fuse Box"), ("distribution_box", "Distribution Cabinet"), ("main_switch", "Main Switch"), ("din_rail", "DIN Rail"), ("terminal_strip", "Terminal Strip"), ("light_switch", "Light Switch"), ("wall_socket", "Wall Socket"), ("emergency_stop", "Emergency Stop"), ("transfer_switch", "Transfer Switch"), ("power_meter", "Power Meter"), ("electric_fence", "Electric Fence"), ("fence_energizer", "Fence Energizer"), ("utility_pole", "Utility Pole"), ("utility_pole_top", "Utility Pole Top"), ("pole_lightning_rod", "Pole Lightning Rod")]:
    r(A, f"{A}:{it}", nm, "block", 3, "Copper wire and CA connectors (Act 3)", EB, "engineering", 15, "recipe", "datapack", "", {"power_meter": "Shows W (config wattsPerFe 2000); speaks the pack's units", "utility_pole": "New place: overhead lines on wooden poles, 32-block spans", "electric_fence": "Pasture and perimeter fence that needs power"}.get(it, ""))
r(A, f"{A}:flow_meter", "Flow Meter", "block", 3, "Pipes and an electron tube (circuit boards cut)", EB, "engineering", 15, "recipe", "datapack", "", "Shows mB")
for it, nm in [("pylon_arm", "HV Pylon Cross Arm"), ("pylon_foot", "HV Pylon Foot"), ("pylon_segment", "HV Pylon Segment"), ("pylon_top", "HV Pylon Top"), ("mast_lightning_rod", "Pylon Lightning Rod"), ("transformer", "Transformer"), ("transformer_box", "Transformer Station"), ("high_voltage_battery", "High Voltage Battery")]:
    r(A, f"{A}:{it}", nm, "block", 4, "Steel plates (Act 4)", EB, "engineering", 22, "recipe", "datapack", "", {"pylon_arm": "#1113: takes IE's MV connector (CA's connectors cut, #1044)", "pylon_foot": "New verb: high voltage. Pylons string CA spool wire 128 blocks between their own arms; transformers step between LV and HV (2% loss)", "high_voltage_battery": "The HV grid's store (made from a CA accumulator)", "transformer": "2% loss per step (config)"}.get(it, ""))
# cuts
r(A, f"{A}:low_voltage_battery", "Low Voltage Battery", "block", "-", "Cut: second battery", "", "", "", "cut", "datapack", "createaddition:modular_accumulator")
r(A, f"{A}:solar_panel*", "Solar panels (small, medium, large)", "block", "-", "Cut: one solar generator, and free power waits for Act 7", "", "", "", "cut", "datapack", "create_new_age:basic_solar_heating_plate")
r(A, f"{A}:wind_turbine_*", "Wind turbines (small, medium, large)", "block", "-", "Cut: wind is Create's windmill", "", "", "", "cut", "datapack", "create:windmill_bearing and createaddition:alternator")
r(A, f"{A}:subsea_*", "Subsea Cable and Converter", "block", "-", "Cut: a second cable", "", "", "", "cut", "datapack", "immersiveengineering:connector_mv")
r(A, f"{A}:wall_cable", "Power Cable (concealed)", "block", "-", "Cut: a second cable", "", "", "", "cut", "datapack", "immersiveengineering:connector_lv (and the Oritech fork's cables from Act 7)")
r(A, f"{A}:cable_*", "Cable Drum, Cable Clip", "item", "-", "Cut with the cables", "", "", "", "cut", "datapack", "immersiveengineering:wirecoil_copper")
r(A, f"{A}:charging_station", "Charging Station", "block", "-", "Cut: second charger", "", "", "", "cut", "datapack", "createaddition:tesla_coil")
r(A, f"{A}:diving_*", "Diving suit, helmet, leggings, boots", "item", "-", "Cut (gear rule)", "", "", "", "cut", "datapack", "Tinkers armor (gear family)")
r(A, f"{A}:oxygen_tank*", "Oxygen tanks", "item", "-", "Cut with the diving suit", "", "", "", "cut", "datapack", "Tinkers armor (gear family)")
r(A, f"{A}:air_*", "Air Pump, Air Hose", "block", "-", "Cut with the diving suit", "", "", "", "cut", "datapack", "Tinkers armor (gear family)")
for it, nm in [("computer", "Computer"), ("laptop*", "Laptop, Laptop Shell"), ("pc_*", "PC Case, PC Monitor"), ("keyboard", "Keyboard"), ("mouse", "Mouse"), ("printer", "Printer"), ("server*", "Server, Server Chassis, Server Rack"), ("router", "WiFi Router"), ("network_monitor", "Control Room Computer"), ("usb_stick*", "USB sticks"), ("disk", "Hard Drive"), ("cpu", "Processor"), ("gpu", "Graphics Card"), ("ram", "Memory"), ("chip", "Microchip"), ("circuit_*", "Circuit boards, PC Workbench"), ("security_camera", "Security Camera"), ("controller", "Control Panel")]:
    r(A, f"{A}:{it}", nm, "item", "-", "Cut: a menu computer system with no job in the pack", "", "", "", "cut", "datapack", "the Ledger and Create's display boards (in-world surfaces)" if it != "controller" else "minecraft:lever (Exile Core wiring later)")
for it, nm, rep in [("relay", "Relay", "immersiveengineering:redstone_breaker"), ("resistor", "Resistor", "create:electron_tube"), ("transistor", "Transistor", "create:electron_tube"), ("capacitor", "Electrolytic Capacitor", "createaddition:capacitor"), ("led", "LED", f"{A}:light_bulb"), ("screwdriver", "Electrician's Screwdriver", "create:wrench"), ("electric_valve", "Electric Valve", "create:fluid_valve"), ("valve_actuator", "Valve Actuator", "create:fluid_valve"), ("power_box", "Power Box", "immersiveengineering:connector_lv")]:
    r(A, f"{A}:{it}", nm, "item", "-", "Cut: duplicate part or tool", "", "", "", "cut", "datapack", rep, "Power Box powers Refurbished Furniture, not in the pack" if it == "power_box" else "")
r(A, "mechanic:ae_grid_chunk_loading", "Power grids keep their chunks loaded", "mechanic", "-", "Cut: chunk keeping is Exile Commons'", "", "", "", "cut", "config", "Exile Commons' Outpost Deed", "Config gridChunkLoading = false")
r(A, "mechanic:ae_overload_and_voltage", "Wire overload, fuses, LV/HV", "mechanic", 3, "CA wires overheat past their rating; fuses and transformers protect", "", "engineering", 15, "keep", "config", "", "The verb that makes copper, gold and electrum wire differ")

# ---------------------------------------------------------------- Better Motors: cut whole
r(BM, f"{BM}:*", "Better Motors", "block", "-", "Cut: stat tiers of the CA motor", "", "", "", "cut", "datapack", "createaddition:electric_motor", "Tiers are bigger numbers only (rule 2). Recommend dropping the jar")
r(BM, f"{BM}:*alternator*", "Andesite, Copper, Brass Alternators and upgrades", "block", "-", "Cut: stat tiers of the CA alternator", "", "", "", "cut", "datapack", "createaddition:alternator")
r(BM, f"{BM}:heavy_connector", "Heavy Connector", "block", "-", "Cut: third connector", "", "", "", "cut", "datapack", "immersiveengineering:connector_mv")
r(BM, f"{BM}:multimeter", "Multimeter", "block", "-", "Cut: shows FE", "", "", "", "cut", "datapack", f"{AE}:power_meter")
r(BM, f"{BM}:*reggarfonite*", "Reggarfonite ore and metal", "block", "-", "Cut: not a pack material; ore no longer generates", "", "", "", "cut", "datapack", "the materials table (no reggarfonite)", "Biome modifier set to none")
r(BM, f"{BM}:*lava*", "Lava Quartz, Lava Tube", "item", "-", "Cut with the motors", "", "", "", "cut", "datapack", "createaddition:electric_motor")

# ---------------------------------------------------------------- Power Grid: cut whole
r(PG, f"{PG}:*", "Power Grid", "block", "-", "Cut: a second electricity system (voltage and current simulation)", "", "", "", "cut", "datapack", "createaddition (the one FE network) and Advanced Electricity's fittings", "Recommend dropping the jar")
r(PG, f"{PG}:*wire*", "Wires, wire connectors, wire cutters", "item", "-", "Cut: second wire system", "", "", "", "cut", "datapack", "immersiveengineering:wirecoil_copper")
r(PG, f"{PG}:*cord*", "Cords and string lights", "item", "-", "Cut: second wire system", "", "", "", "cut", "datapack", "fairylights:hanging_lights")
r(PG, f"{PG}:generator_*", "Generator housing, rotors, commutators, clutch", "block", "-", "Cut: second alternator", "", "", "", "cut", "datapack", "createaddition:alternator")
r(PG, f"{PG}:vertical_generator_housing", "Vertical Generator Housing", "block", "-", "Cut: second alternator", "", "", "", "cut", "datapack", "createaddition:alternator")
r(PG, f"{PG}:*motor", "Electric and constant-speed motors", "block", "-", "Cut: second motor", "", "", "", "cut", "datapack", "createaddition:electric_motor")
r(PG, f"{PG}:*battery*", "Batteries", "block", "-", "Cut: second battery", "", "", "", "cut", "datapack", "createaddition:modular_accumulator")
r(PG, f"{PG}:*solar*", "Solar panels", "block", "-", "Cut: one solar generator", "", "", "", "cut", "datapack", "create_new_age:basic_solar_heating_plate")
r(PG, f"{PG}:*light*", "Lamps and bulbs", "block", "-", "Cut: one lamp line", "", "", "", "cut", "datapack", f"{AE}:light_bulb")
r(PG, f"{PG}:*lamp*", "Lamps", "block", "-", "Cut: one lamp line", "", "", "", "cut", "datapack", f"{AE}:industrial_lamp")
r(PG, f"{PG}:*bulb", "Bulbs", "item", "-", "Cut: one lamp line", "", "", "", "cut", "datapack", f"{AE}:light_bulb")
r(PG, f"{PG}:portable_*", "Portable drill, saw, battery", "item", "-", "Cut (gear rule)", "", "", "", "cut", "datapack", "Tinkers tools (gear family)")
r(PG, f"{PG}:electro*", "Electro-Baton, Electro-Zapper", "item", "-", "Cut (gear rule)", "", "", "", "cut", "datapack", "Tinkers weapons (gear family)")
r(PG, f"{PG}:*switch", "Switches", "block", "-", "Cut: second switchgear", "", "", "", "cut", "datapack", f"{AE}:main_switch")
r(PG, f"{PG}:*gauge", "Gauges", "block", "-", "Cut: second meters", "", "", "", "cut", "datapack", f"{AE}:power_meter")
r(PG, f"{PG}:transformer_*", "Transformers", "block", "-", "Cut: second transformer", "", "", "", "cut", "datapack", f"{AE}:transformer")
r(PG, f"{PG}:fuse_holder", "Fuse Holder", "block", "-", "Cut: second fuses", "", "", "", "cut", "datapack", f"{AE}:fuse_box")
r(PG, f"{PG}:copper_plating*", "Copper plating, slab, stairs", "block", "-", "Cut with the mod", "", "", "", "cut", "datapack", "minecraft:cut_copper (decor)")
r(PG, f"{PG}:acid*", "Blazing acid", "fluid", "-", "Cut with circuit etching", "", "", "", "cut", "datapack", "ChemLib acids (materials family)")
r(PG, f"{PG}:growth_lamp", "Growth Lamp", "item", "-", "Cut: crops grow by sunlight and soil", "", "", "", "cut", "datapack", "Exile Core soil and climate (#21)")
r(PG, f"{PG}:zinc_sheet", "Zinc Sheet", "item", "-", "Cut: second zinc sheet", "", "", "", "cut", "datapack", "chemlib:zinc_plate")
r(PG, "mechanic:powergrid_circuits", "Circuit design, logic parts, punch cards", "mechanic", "-", "Cut: logic is redstone, then Exile Core wiring", "", "", "", "cut", "datapack", "redstone and Create logistics (Exile Core wiring #22 later)")

# ---------------------------------------------------------------- Create: Stats & Power: cut whole (does not speak J and W)
r(ST, f"{ST}:*", "Stats & Power", "block", "-", "Cut: its displays speak RPM, su and FE (no unit setting), and it brings a third power network", "", "", "", "cut", "datapack", "createaddition and Advanced Electricity (power); create:display_link and create:display_board (readouts)", "Recommend dropping the jar")
groups = [
    ("*wire*", "Wires", "immersiveengineering:wirecoil_copper"), ("*cable*", "Cables", "immersiveengineering:wirecoil_copper"), ("*connector*", "Power connectors", "immersiveengineering:connector_lv"),
    ("*dynamo*", "Dynamos", "createaddition:alternator"), ("industrial_alternator", "Industrial Alternator", "createaddition:alternator"), ("fe_motor_*", "Electric Drives", "createaddition:electric_motor"),
    ("capacitor_bank", "Capacitor Bank", "createaddition:modular_accumulator"), ("fe_battery_controller", "FE Battery Controller", "createaddition:modular_accumulator"), ("starter_capacitor", "Starter Capacitor", "createaddition:capacitor"),
    ("*breaker*", "Breakers", f"{AE}:breaker_16a"), ("*outlet*", "Outlets", f"{AE}:wall_socket"), ("power_*", "Power meter, limiter, track, distribution unit", f"{AE}:power_meter"), ("pdu_cabinet", "PDU Cabinet", f"{AE}:distribution_box"),
    ("*solar*", "Solar panels", "create_new_age:basic_solar_heating_plate"), ("photovoltaic_array", "Photovoltaic Array", "create_new_age:basic_solar_heating_plate"), ("storm_coil*", "Storm Coil", "createaddition:tesla_coil"),
    ("*lamp*", "Lamps", f"{AE}:industrial_lamp"), ("*light*", "Lights", f"{AE}:street_lamp"), ("filament_bulb", "Filament Bulb", f"{AE}:light_bulb"), ("wall_sconce", "Wall Sconce", f"{AE}:room_lamp"),
    ("stats_*", "Stats displays, recorder, alarm, handheld", "create:display_link and create:display_board"), ("*display*", "Displays", "create:display_board"), ("*scanner*", "Topology, path and seismic scanners", "create:goggles"),
    ("kinetic_multimeter", "Kinetic Multimeter", "create:goggles"), ("eink_panel", "E-Ink Data Panel", "create:display_board"), ("data_dial", "Data Dial", "create:display_board"), ("weather_panel", "Weather Panel", "create:display_board"),
    ("holographic_projector*", "Holographic Projectors", "create:display_board"), ("flow_meter", "Flow Meter", f"{AE}:flow_meter"), ("production_detector", "Inventory Display", "create:display_link"),
    ("*cake*", "Cakes and cake molds", "Farmer's Delight kitchen (food family)"), ("blueberry*", "Blueberries", "Farmer's Delight crops (food family)"), ("strawberry*", "Strawberries", "Farmer's Delight crops (food family)"), ("cinnamon*", "Cinnamon", "expandeddelight:cinnamon"), ("vanilla_bean*", "Vanilla", "Farmer's Delight crops (food family)"),
    ("*mug*", "Mugs and drinks", "Farmer's Delight kitchen (food family)"), ("coffee_machine", "Coffee Machine", "Farmer's Delight kitchen (food family)"), ("toast*", "Toaster and toast", "Farmer's Delight kitchen (food family)"), ("bread_*", "Bread slicer, slice", "Farmer's Delight kitchen (food family)"), ("flour", "Flour", "create:wheat_flour"), ("oven", "Oven", "Farmer's Delight kitchen (food family)"), ("air_fryer", "Air Fryer", "Farmer's Delight kitchen (food family)"), ("induction_range", "Induction Range", "farmersdelight:stove"), ("water_cooler", "Water Cooler", "Farmer's Delight kitchen (food family)"),
    ("arc_furnace", "Electric Arc Furnace", "the one processing chain (Create, then Oritech)"), ("induction_*", "Induction smelter, heater, coil", "create:blaze_burner and the one processing chain"), ("bulk_washer", "Bulk Washer", "create:encased_fan (washing)"), ("vacuum_*", "Vacuum cleaner, collector, sniffer", "create:mechanical_harvester and funnels"), ("suction_wand", "Suction Wand", "create:funnel"),
    ("vcc_*", "Vehicle control computers", "Create trains' schedules and Aeronautics' own controls (vehicles family)"), ("bta_g1", "VCC ground", "Create trains' schedules"), ("vehicle_*", "Vehicle lights and control unit", "Aeronautics' own parts (vehicles family)"), ("flight_control_computer", "Flight Control Computer", "Aeronautics' own controls"), ("pathfinder_computer", "Pathfinder Computer", "Create trains' schedules"), ("*_helmet", "Aviator, driver, pilot helmets", "Tinkers armor (gear family)"), ("hinge", "Aeronautics Hinge", "Aeronautics' own parts"), ("*_card", "Cards (governor, propeller, machine, link)", "Create's own controls"), ("*antenna", "Signal antennas", "create:display_link"),
    ("rpm_governor", "RPM Governor", "create:rotation_speed_controller"), ("*clutch", "Clutches", "create:clutch"), ("smart_gearshift", "Smart Gearshift", "create:gearshift"), ("dispatch_board", "Dispatch Board", "Create trains' schedules"), ("freight_manifest_clipboard", "Freight Manifest Clipboard", "create:clipboard"), ("track_feeder", "Track Feeder", "createaddition:portable_energy_interface"), ("current_collector", "Current Collector", "createaddition:portable_energy_interface"), ("section_insulator", "Section Insulator", "immersiveengineering:connector_lv"), ("battle_screen_display", "Battle Bridge", "create:display_board"), ("damage_observer", "Section Marker", "create:display_link"), ("cine_camera", "Cine Camera", "none needed (no job in the pack)"),
    ("security_*", "Security locker and relay", "stockpiles and Storage Drawers (storage family)"), ("*_panel", "Home and security panels", "minecraft:lever (Exile Core wiring later)"), ("*sensor", "Sensors", "create:smart_observer"), ("sentry_alarm", "Sentry Alarm", "minecraft:bell"), ("klaxon_alarm", "Klaxon Alarm", "minecraft:bell"), ("pa_*", "Announcement system", "minecraft:bell"), ("table_alarm_clock", "Alarm Clock", "minecraft:clock"), ("time_switch", "Time Switch", "minecraft:daylight_detector"), ("mob_repeller", "Ultrasonic Mob Repeller", "the fauna rules and light (no repellers)"),
    ("*_powered_door", "Powered doors", "vanilla and decor doors"), ("blast_shutter", "Blast Shutter", f"{AE}:blast_door"), ("window_shutter", "Window Shutter", "decor family shutters"), ("garage_door_*", "Garage door", "decor family doors"),
    ("spark_crown*", "Spark Crown (chunk loader)", "Exile Commons' Outpost Deed"), ("*upgrade*", "Slot and stack upgrades", "stockpile tiers (storage family)"), ("students_manual", "Student's Manual (guide book)", "the Ledger"),
    ("slag", "Slag", "the processing chain's slag (materials family)"), ("refined_copper*", "Refined copper, sheet", "#c:ingots/copper"), ("*insulator", "Porcelain and unfired insulators", "immersiveengineering:connector_lv"), ("appliance_cord", "Appliance Cord", "immersiveengineering:wirecoil_copper"), ("hv_line", "HV Line", "createaddition:electrum_spool"), ("incomplete_*", "Incomplete parts", "immersiveengineering:wirecoil_copper"),
    ("biofuel_burner", "Biofuel Burner", "createdieselgenerators:burner"), ("compacted_biofuel", "Compacted Biofuel", "createbiomass:bio_pellet"), ("conductors_lens", "Conductor's Lens", "create:goggles"), ("surveyor_staff*", "Surveyor's Staff", "exile:survey_desk (Exile Core)"), ("support_terminal", "Support Terminal", "none needed"), ("memory_cog", "Memory Cog (legacy)", "none needed"), ("*switch", "Switches", f"{AE}:light_switch"), ("push_button", "Push Button", "minecraft:stone_button"), ("calculator", "Calculator", "none needed"), ("ceramic_mug", "Ceramic Mug", "Farmer's Delight kitchen"),
    ("rotary_dimmer_*", "Dimmers", f"{AE}:light_switch"), ("load_balancer", "Load Balancer", f"{AE}:distribution_box"), ("overflow_gate", "Overflow Gate", "create:smart_chute"), ("factory_logic_controller", "Factory Logic Controller", "Create logistics (Exile Core wiring later)"), ("universal_power_coupler", "Universal Power Coupler", "immersiveengineering:connector_lv"), ("*bezel", "Monitor bezel", "create:display_board"), ("bus_duct", "Bus Duct", "immersiveengineering:connector_mv"), ("busbar_trunk", "Busbar Trunk", "immersiveengineering:connector_mv"), ("conduit_junction_box", "Conduit Junction Box", "immersiveengineering:connector_lv"), ("contactor", "Contactor", f"{AE}:main_switch"), ("isolator_switch", "Isolator Switch", f"{AE}:main_switch"), ("wire_terminal_junction", "Wire Terminal Junction", f"{AE}:terminal_strip"), ("floor_grating", "Floor Grating", "createdeco:iron_catwalk"), ("guard_railing", "Guard Railing", "createdeco:iron_catwalk"), ("hazard_trim", "Hazard Trim", f"{AE}:hazard_concrete"), ("fluid_pump_*", "FE fluid pumps", "createaddition:electric_pump"), ("kinetic_flywheel", "Kinetic Flywheel", "create:flywheel"),
]
groups.sort(key=lambda g: 0 if g[0].startswith("*") else 1)
for g, nm, rep in groups:
    r(ST, f"{ST}:{g}", nm, "block", "-", "Cut with Stats & Power", "", "", "", "cut", "datapack", rep)
r(ST, "mechanic:create_stats_route_chunk_loading", "Route vehicles keep chunks loaded", "mechanic", "-", "Cut: chunk keeping is Exile Commons'", "", "", "", "cut", "config", "Exile Commons' Outpost Deed", "Config routeChunkLoading = false")
r(ST, "mechanic:create_stats_berry_worldgen", "Wild blueberry, strawberry, cinnamon and vanilla patches", "mechanic", "-", "Cut with its crops", "", "", "", "cut", "datapack", "Farmer's Delight and the flora table (food, nature families)", "Four biome modifiers set to none")
