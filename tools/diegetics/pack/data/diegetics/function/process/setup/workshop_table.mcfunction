# Builds exile_core:workshop_table before the player; called by process/workshop_table turned to their heading.
setblock ^0 ^0 ^2 exile_core:chemists_bench
$setblock ^-1 ^0 ^2 exile_core:roasting_hearth[facing=$(toward)]
setblock ^-2 ^0 ^2 minecraft:campfire[lit=true]
