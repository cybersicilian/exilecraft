# Builds exile_core:first_raw_hide before the player; called by process/first_raw_hide turned to their heading.
$setblock ^1 ^0 ^2 exile_core:oak_crafting_stump[facing=$(toward)]
setblock ^-1 ^0 ^2 twilightforest:oak_drying_rack
