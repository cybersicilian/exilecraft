# Builds exile_core:process_factory before the player; called by process/process_factory turned to their heading.
fill ^3 ^-1 ^2 ^-3 ^3 ^8 minecraft:stone_bricks
fill ^2 ^0 ^3 ^-2 ^2 ^7 minecraft:air
fill ^0 ^0 ^2 ^0 ^1 ^2 minecraft:air
$setblock ^1 ^0 ^2 exile_core:factory_controller[facing=$(toward)]
setblock ^-3 ^1 ^5 exile_core:factory_port
$setblock ^-4 ^1 ^5 minecraft:hopper[facing=$(left)]
setblock ^-4 ^2 ^5 exile_core:oak_chest
