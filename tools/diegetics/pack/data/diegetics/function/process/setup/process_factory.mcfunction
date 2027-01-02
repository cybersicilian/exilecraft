# Builds exile_core:process_factory before the player; called by process/process_factory turned to their heading.
fill ^3 ^-1 ^2 ^-3 ^-1 ^8 minecraft:deepslate
fill ^3 ^0 ^2 ^-3 ^2 ^8 exile_core:steel_bricks
fill ^3 ^3 ^2 ^-3 ^3 ^8 exile_core:steel_grate
fill ^2 ^0 ^3 ^-2 ^2 ^7 minecraft:air
fill ^0 ^0 ^2 ^0 ^1 ^2 minecraft:air
$setblock ^1 ^0 ^2 exile_core:factory_controller[facing=$(toward)]
setblock ^-3 ^0 ^5 exile_core:factory_port[role=item_in]
$setblock ^-4 ^0 ^5 exile_core:oak_chest[facing=$(toward)]
