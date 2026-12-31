# Builds exile_core:process_storehouse before the player; called by process/process_storehouse turned to their heading.
fill ^3 ^-1 ^2 ^-3 ^-1 ^6 minecraft:cobblestone
fill ^3 ^0 ^2 ^-3 ^1 ^6 minecraft:oak_log
fill ^3 ^2 ^2 ^-3 ^2 ^6 minecraft:oak_stairs
fill ^2 ^0 ^3 ^-2 ^1 ^5 minecraft:air
fill ^0 ^0 ^2 ^0 ^1 ^2 minecraft:air
$setblock ^1 ^0 ^2 exile_core:storehouse_controller[facing=$(toward)]
