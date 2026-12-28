# Builds exile_core:bound_chest before the player; called by process/bound_chest turned to their heading.
$setblock ^0 ^0 ^2 exile_core:bound_chest[facing=$(toward)]
$setblock ^-2 ^0 ^2 exile_core:oak_chest[facing=$(toward)]
