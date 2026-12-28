# Builds exile_core:discovery_drip_line before the player; called by process/discovery_drip_line turned to their heading.
fill ^1 ^-1 ^2 ^-1 ^-1 ^4 minecraft:farmland
setblock ^1 ^0 ^2 minecraft:wheat
setblock ^-1 ^0 ^2 minecraft:wheat
setblock ^0 ^0 ^2 exile_core:drip_line
