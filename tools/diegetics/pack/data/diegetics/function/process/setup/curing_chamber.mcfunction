# Builds exile_core:curing_chamber before the player; called by process/curing_chamber turned to their heading.
fill ^2 ^-1 ^2 ^-2 ^-1 ^6 minecraft:cobblestone
fill ^2 ^0 ^2 ^-2 ^2 ^6 exile_core:kiln_bricks
setblock ^1 ^1 ^2 minecraft:stripped_spruce_log
fill ^1 ^0 ^3 ^-1 ^1 ^5 minecraft:air
fill ^1 ^2 ^3 ^-1 ^2 ^5 minecraft:chain
fill ^2 ^3 ^2 ^-2 ^3 ^6 minecraft:spruce_planks
setblock ^0 ^3 ^4 exile_core:drying_beam
$setblock ^0 ^0 ^2 minecraft:spruce_door[half=lower,facing=$(away)]
$setblock ^0 ^1 ^2 minecraft:spruce_door[half=upper,facing=$(away)]
$setblock ^4 ^0 ^2 exile_core:oak_crafting_stump[facing=$(toward)]
