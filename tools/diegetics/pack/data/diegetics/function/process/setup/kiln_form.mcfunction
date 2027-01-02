# Builds exile_core:kiln_form before the player; called by process/kiln_form turned to their heading.
setblock ^0 ^0 ^3 exile_core:kiln_bricks
setblock ^1 ^1 ^3 exile_core:kiln_bricks
setblock ^-1 ^1 ^3 exile_core:kiln_bricks
setblock ^0 ^1 ^4 exile_core:kiln_bricks
$setblock ^0 ^1 ^2 exile_core:kiln_hatch[facing=$(toward)]
setblock ^0 ^2 ^3 exile_core:kiln_bricks
