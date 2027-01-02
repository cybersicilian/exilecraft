# Builds exile_core:kiln_hatch before the player; called by process/kiln_hatch turned to their heading.
fill ^1 ^0 ^2 ^-1 ^2 ^4 exile_core:kiln_bricks
setblock ^0 ^1 ^3 minecraft:air
$setblock ^0 ^1 ^2 exile_core:kiln_hatch[facing=$(toward),lit=false]
