# Builds exile_core:market_stall before the player; called by process/market_stall turned to their heading.
$setblock ^0 ^0 ^2 exile_commons:market_stall[facing=$(toward)]
setblock ^2 ^0 ^3 exile_core:oak_chest
