# Builds exile_core:larder before the player; called by process/larder turned to their heading.
$setblock ^0 ^0 ^2 exile_core:larder[facing=$(toward)]
$setblock ^-2 ^0 ^2 exile_core:oak_crafting_stump[facing=$(toward)]
