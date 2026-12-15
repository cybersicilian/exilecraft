# The Wither (exile_frontier:wither/wither_falls), act 7
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
exile flag set boss/foundry_keeper
exile flag set boss/slag_regent
exile flag set boss/gale_orrery
exile flag set boss/warden
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s from exile_frontier:foundry_keeper/root
advancement grant @s from exile_frontier:slag_regent/root
advancement grant @s from exile_frontier:warden/root
advancement grant @s only exile_frontier:wither/root
advancement grant @s until exile_frontier:wither/three_skulls
advancement grant @s until exile_frontier:wither/heart_of_the_deep
advancement grant @s until exile_frontier:wither/otherside
advancement grant @s until exile_frontier:wither/tithe_court
advancement grant @s until exile_frontier:wither/three_skulls
advancement grant @s until exile_frontier:wither/certus
advancement grant @s until exile_frontier:wither/fluix
advancement grant @s until exile_frontier:wither/current
advancement grant @s until exile_frontier:wither/refinery
advancement grant @s until exile_frontier:wither/asphalt
advancement grant @s until exile_frontier:wither/diesel_engine
advancement grant @s until exile_frontier:wither/laser
advancement grant @s until exile_frontier:wither/silicon
advancement grant @s until exile_frontier:wither/processor
advancement grant @s until exile_frontier:wither/catenary
advancement grant @s until exile_frontier:wither/extruder
exile trial skill all 46
give @s minecraft:wither_skeleton_skull 3
give @s minecraft:soul_sand 4
give @s deeperdarker:heart_of_the_deep 1
give @s ae2:certus_quartz_crystal 1
give @s ae2:fluix_crystal 1
give @s oritech:powered_furnace_block 1
give @s oritech:still_oil_bucket 1
give @s oritech:refinery_block 1
give @s createdieselgenerators:asphalt_block 8
give @s createdieselgenerators:diesel_engine 1
give @s oritech:laser_arm_block 1
give @s ae2:silicon 1
give @s ae2:logic_processor 1
give @s pantographsandwires:pantograph 1
give @s pantographsandwires:wire_coil 1
give @s create_mechanical_extruder:mechanical_extruder 1
execute in minecraft:the_nether run locate structure minecraft:fortress
give @s minecraft:wither_skeleton_skull 3
give @s minecraft:soul_sand 4
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Wither"}]
