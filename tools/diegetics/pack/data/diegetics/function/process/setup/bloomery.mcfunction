# Builds exile_core:bloomery before the player; called by process/bloomery turned to their heading.
$setblock ^0 ^0 ^3 exile_core:blast_furnace[facing=$(toward)]
fill ^0 ^1 ^2 ^0 ^3 ^2 exile_core:firebricks
fill ^1 ^1 ^3 ^1 ^3 ^3 exile_core:firebricks
fill ^-1 ^1 ^3 ^-1 ^3 ^3 exile_core:firebricks
fill ^0 ^1 ^4 ^0 ^3 ^4 exile_core:firebricks
fill ^0 ^1 ^3 ^0 ^4 ^3 minecraft:air
