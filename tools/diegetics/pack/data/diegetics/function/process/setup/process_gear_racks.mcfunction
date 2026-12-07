# Builds exile_core:process_gear_racks before the player; called by process/process_gear_racks turned to their heading.
$setblock ^1 ^0 ^2 exile_core:weapon_rack[facing=$(toward)]
$setblock ^-1 ^0 ^2 exile_core:armour_rack[facing=$(toward)]
