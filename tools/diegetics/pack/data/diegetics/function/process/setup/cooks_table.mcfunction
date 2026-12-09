# Builds exile_core:cooks_table before the player; called by process/cooks_table turned to their heading.
$setblock ^0 ^0 ^2 exile_core:cooks_table[facing=$(toward)]
setblock ^-1 ^0 ^2 minecraft:campfire[lit=true]
