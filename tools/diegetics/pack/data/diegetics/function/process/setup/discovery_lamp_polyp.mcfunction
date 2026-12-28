# Builds exile_wilderness:discovery_lamp_polyp before the player; called by process/discovery_lamp_polyp turned to their heading.
fill ^2 ^-2 ^1 ^-2 ^-1 ^5 minecraft:stone
fill ^1 ^-1 ^2 ^-1 ^-1 ^4 minecraft:water
setblock ^0 ^-2 ^2 exile_wilderness:hold_shell
setblock ^0 ^-1 ^2 exile_wilderness:lamp_polyp[waterlogged=true]
