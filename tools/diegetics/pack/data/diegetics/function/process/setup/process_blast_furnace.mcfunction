# Builds exile_core:process_blast_furnace before the player; called by process/process_blast_furnace turned to their heading.
$setblock ^0 ^0 ^2 exile_core:blast_furnace[facing=$(toward)]
fill ^1 ^1 ^1 ^-1 ^3 ^3 exile_core:firebricks
fill ^0 ^1 ^2 ^0 ^3 ^2 minecraft:air
