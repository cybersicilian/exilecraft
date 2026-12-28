# Builds exile_core:listening_shelf before the player; called by process/listening_shelf turned to their heading.
setblock ^0 ^0 ^2 exile_core:listening_shelf
$setblock ^-3 ^0 ^4 exile_core:oak_chest[facing=$(toward)]
