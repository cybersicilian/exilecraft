# Builds exile_tinkers:trip_hammer_forge before the player; called by process/trip_hammer_forge turned to their heading.
setblock ^1 ^0 ^3 create:encased_fan
setblock ^0 ^0 ^3 minecraft:campfire[lit=true]
setblock ^-1 ^0 ^3 minecraft:iron_block
setblock ^1 ^1 ^3 minecraft:iron_block
setblock ^0 ^1 ^3 create:shaft[axis=z]
setblock ^-1 ^1 ^3 minecraft:iron_block
fill ^1 ^2 ^3 ^-1 ^2 ^3 minecraft:iron_block
$setblock ^0 ^1 ^4 create:hand_crank[facing=$(away)]
setblock ^0 ^0 ^2 tconstruct:tinkers_anvil
