# Builds exile_core:flame_test before the player; called by process/flame_test turned to their heading.
$setblock ^0 ^0 ^2 exile_core:roasting_hearth[facing=$(toward)]
setblock ^-1 ^0 ^2 minecraft:campfire[lit=true]
