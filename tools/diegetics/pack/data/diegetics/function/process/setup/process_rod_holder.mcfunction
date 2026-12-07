# Builds exile_core:process_rod_holder before the player; called by process/process_rod_holder turned to their heading.
fill ^1 ^-1 ^3 ^-1 ^-1 ^5 minecraft:water
$setblock ^0 ^0 ^2 exile_core:rod_holder[facing=$(away)]
