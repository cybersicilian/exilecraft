# Builds exile_core:feeding_trough before the player; called by process/feeding_trough turned to their heading.
fill ^2 ^0 ^2 ^-2 ^0 ^6 minecraft:oak_fence outline
fill ^1 ^0 ^3 ^-1 ^0 ^5 minecraft:air
setblock ^0 ^0 ^2 animal_feeding_trough:feeding_trough
summon minecraft:cow ^0 ^0 ^4
