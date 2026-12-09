# Builds exile_core:first_command_post_work before the player; called by process/first_command_post_work turned to their heading.
fill ^0 ^0 ^2 ^0 ^12 ^2 minecraft:stone_bricks
$fill ^0 ^0 ^1 ^0 ^12 ^1 minecraft:ladder[facing=$(toward)]
setblock ^-4 ^0 ^6 exile_core:workbench
setblock ^-5 ^0 ^6 exile_core:work_crate
