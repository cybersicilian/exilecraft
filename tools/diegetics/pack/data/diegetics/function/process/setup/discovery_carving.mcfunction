# Builds exile_legends:discovery_carving before the player; called by process/discovery_carving turned to their heading.
$setblock ^0 ^0 ^2 exile_legends:memorial_stone[facing=$(toward),carved=false]
setblock ^-1 ^0 ^2 exile_core:workbench
