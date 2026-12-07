# Builds exile_core:ammo_store before the player; called by process/ammo_store turned to their heading.
$setblock ^0 ^0 ^2 exile_core:arrow_rack[facing=$(toward)]
$setblock ^-2 ^0 ^2 exile_core:ammo_crate[facing=$(toward)]
