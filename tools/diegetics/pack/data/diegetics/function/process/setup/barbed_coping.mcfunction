# Builds exile_core:barbed_coping before the player; called by process/barbed_coping turned to their heading.
fill ^1 ^0 ^2 ^-1 ^1 ^2 minecraft:stone_bricks
$fill ^1 ^2 ^2 ^-1 ^2 ^2 exile_core:barbed_coping[facing=$(toward)]
$fill ^0 ^0 ^1 ^0 ^1 ^1 minecraft:ladder[facing=$(toward)]
