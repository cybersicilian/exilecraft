# Builds exile_core:greenhouse before the player; called by process/greenhouse turned to their heading.
fill ^2 ^-1 ^2 ^-2 ^-1 ^6 exile_core:kiln_bricks
fill ^1 ^-1 ^3 ^-1 ^-1 ^5 minecraft:farmland[moisture=7]
setblock ^0 ^-1 ^4 minecraft:water
fill ^2 ^0 ^2 ^-2 ^1 ^6 minecraft:glass
fill ^1 ^0 ^3 ^-1 ^1 ^5 minecraft:air
fill ^2 ^0 ^2 ^2 ^1 ^2 minecraft:oak_log
fill ^-2 ^0 ^2 ^-2 ^1 ^2 minecraft:oak_log
fill ^2 ^0 ^6 ^2 ^1 ^6 minecraft:oak_log
fill ^-2 ^0 ^6 ^-2 ^1 ^6 minecraft:oak_log
$setblock ^1 ^0 ^2 farmersdelight:stove[facing=$(toward)]
fill ^0 ^0 ^2 ^0 ^1 ^2 minecraft:air
fill ^2 ^2 ^2 ^-2 ^2 ^6 minecraft:glass
setblock ^0 ^2 ^4 minecraft:oak_trapdoor
fill ^1 ^0 ^3 ^-1 ^0 ^5 minecraft:wheat[age=0]
setblock ^0 ^0 ^4 minecraft:air
