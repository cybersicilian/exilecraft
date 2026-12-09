# Builds exile_core:tinker_station before the player; called by process/tinker_station turned to their heading.
$setblock ^0 ^0 ^2 tconstruct:tinker_station[facing=$(toward)]
