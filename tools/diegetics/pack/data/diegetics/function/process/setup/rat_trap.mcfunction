# Builds exile_legends:rat_trap before the player; called by process/rat_trap turned to their heading.
fill ^2 ^0 ^2 ^-2 ^0 ^6 minecraft:oak_fence outline
fill ^1 ^0 ^3 ^-1 ^0 ^5 minecraft:air
setblock ^0 ^0 ^4 exile_legends:rat_trap[sprung=false]
summon exile_legends:rat ^-1 ^0 ^5
