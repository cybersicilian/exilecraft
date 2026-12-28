# Builds exile_core:process_fish_pot before the player; called by process/process_fish_pot turned to their heading.
fill ^2 ^-2 ^1 ^-2 ^-1 ^5 minecraft:stone
fill ^1 ^-1 ^2 ^-1 ^-1 ^4 minecraft:water
setblock ^0 ^-1 ^2 exile_core:fish_pot[waterlogged=true]
