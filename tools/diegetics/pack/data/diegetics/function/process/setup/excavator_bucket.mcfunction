# Builds exile_core:excavator_bucket before the player; called by process/excavator_bucket turned to their heading.
$setblock ^0 ^0 ^2 exile_core:excavator_bucket[facing=$(away)]
setblock ^-1 ^0 ^2 exile_core:dump_bed
fill ^1 ^0 ^3 ^-1 ^0 ^3 minecraft:stone
