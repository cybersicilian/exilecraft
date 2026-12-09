# Builds exile_core:appliance before the player; called by process/appliance turned to their heading.
setblock ^1 ^0 ^2 exile_core:chemists_bench
$setblock ^0 ^0 ^2 exile_core:roasting_hearth[facing=$(toward)]
setblock ^-1 ^0 ^2 minecraft:campfire[lit=true]
