# Builds exile_core:catalytic_plant before the player; called by process/catalytic_plant turned to their heading.
setblock ^1 ^0 ^2 minecraft:copper_block
setblock ^0 ^0 ^2 exile_core:sample_prism
setblock ^-1 ^0 ^2 minecraft:iron_block
setblock ^1 ^1 ^2 minecraft:redstone_block
setblock ^0 ^1 ^2 minecraft:hopper
setblock ^-1 ^1 ^2 exile_core:catalyst_window
setblock ^2 ^1 ^2 createaddition:creative_energy
