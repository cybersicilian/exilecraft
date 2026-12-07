# Builds exile_core:process_ammo_stores before the player; called by process/process_ammo_stores turned to their heading.
$setblock ^0 ^0 ^2 exile_core:munitions_rack[facing=$(toward)]
$setblock ^2 ^0 ^2 exile_core:arrow_rack[facing=$(toward)]
