# Builds exile_core:collector before the player; called by process/collector turned to their heading.
$setblock ^0 ^0 ^2 exile_core:oak_chest[facing=$(toward)]
setblock ^0 ^1 ^2 avaritia:neutron_collector
