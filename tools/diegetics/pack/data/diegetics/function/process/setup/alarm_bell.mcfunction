# Builds exile_command:alarm_bell before the player; called by process/alarm_bell turned to their heading.
setblock ^0 ^0 ^3 minecraft:stone_bricks
$setblock ^0 ^0 ^2 exile_command:alarm_bell[facing=$(toward)]
setblock ^-1 ^0 ^2 minecraft:lever[face=floor]
