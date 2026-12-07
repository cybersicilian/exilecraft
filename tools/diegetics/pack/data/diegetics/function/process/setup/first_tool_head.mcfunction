# Builds exile_core:first_tool_head before the player; called by process/first_tool_head turned to their heading.
setblock ^1 ^0 ^2 minecraft:smooth_stone
$setblock ^-1 ^0 ^2 tconstruct:tinker_station[facing=$(toward)]
