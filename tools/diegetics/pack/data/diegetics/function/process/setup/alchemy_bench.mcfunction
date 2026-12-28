# Builds exile_core:alchemy_bench before the player; called by process/alchemy_bench turned to their heading.
setblock ^0 ^0 ^2 exile_core:alchemy_bench
setblock ^-1 ^-1 ^2 minecraft:magma_block
setblock ^-1 ^0 ^2 exile_core:cauldron
$setblock ^1 ^0 ^2 exile_core:oak_chest[facing=$(toward)]
