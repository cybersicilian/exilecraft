# Builds exile_core:shop_counter before the player; called by process/shop_counter turned to their heading.
$setblock ^0 ^0 ^2 exile_commons:shop_counter[facing=$(toward)]
setblock ^2 ^0 ^3 exile_core:oak_chest
