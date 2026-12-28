# Builds exile_core:drawn_vehicle before the player; called by process/drawn_vehicle turned to their heading.
$setblock ^-2 ^0 ^2 exile_core:oak_chest[facing=$(toward)]
summon exile_core:wheelbarrow ^0 ^0 ^3
