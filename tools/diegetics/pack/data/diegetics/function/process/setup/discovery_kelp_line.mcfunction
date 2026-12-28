# Builds exile_wilderness:discovery_kelp_line before the player; called by process/discovery_kelp_line turned to their heading.
fill ^2 ^-2 ^1 ^-2 ^-1 ^5 minecraft:stone
fill ^1 ^-1 ^2 ^-1 ^-1 ^4 minecraft:water
setblock ^0 ^0 ^2 minecraft:oak_planks
setblock ^0 ^-1 ^2 exile_wilderness:kelp_line[waterlogged=true,age=3]
