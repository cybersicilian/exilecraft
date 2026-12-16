# Builds exile_core:rocker_box before the player; called by process/rocker_box turned to their heading.
$setblock ^0 ^0 ^2 exile_core:rocker_box[facing=$(toward)]
setblock ^-1 ^-1 ^2 minecraft:stone
setblock ^0 ^-1 ^2 minecraft:water
