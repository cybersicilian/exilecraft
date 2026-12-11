# The Ender Dragon (exile_frontier:ender_dragon/dragon_falls), act 8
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
advancement grant @s from exile_frontier:wither/root
advancement grant @s only exile_frontier:ender_dragon/root
advancement grant @s until exile_frontier:ender_dragon/the_end
advancement grant @s until exile_frontier:ender_dragon/nether_star
advancement grant @s until exile_frontier:ender_dragon/beacon
advancement grant @s until exile_frontier:ender_dragon/geiger
advancement grant @s until exile_frontier:ender_dragon/lead_lining
advancement grant @s until exile_frontier:ender_dragon/essence_seeds
advancement grant @s until exile_frontier:ender_dragon/network
advancement grant @s until exile_frontier:ender_dragon/storage_bus
advancement grant @s until exile_frontier:ender_dragon/autocraft
advancement grant @s until exile_frontier:ender_dragon/requester
advancement grant @s until exile_frontier:ender_dragon/bulk_cell
advancement grant @s until exile_frontier:ender_dragon/cannon_interface
advancement grant @s until exile_frontier:ender_dragon/eyes
advancement grant @s until exile_frontier:ender_dragon/stronghold
advancement grant @s until exile_frontier:ender_dragon/the_end
exile trial skill all 55
give @s minecraft:nether_star 1
give @s minecraft:nether_star 1
give @s minecraft:beacon 1
give @s exile_core:geiger_counter 1
give @s mysticalagriculture:infusion_altar 1
give @s ae2:controller 1
give @s ae2:drive 1
give @s ae2:storage_bus 1
give @s ae2:molecular_assembler 1
give @s create:factory_gauge 1
give @s merequester:requester 1
give @s megacells:bulk_item_cell 1
give @s schematicenergistics:cannon_interface 1
give @s minecraft:ender_eye 12
execute in minecraft:the_end run tp @s 0 90 0
effect give @s minecraft:slow_falling 30
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Ender Dragon"}]
