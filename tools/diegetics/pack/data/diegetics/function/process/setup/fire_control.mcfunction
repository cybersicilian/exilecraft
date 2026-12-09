# Builds exile_core:fire_control before the player; called by process/fire_control turned to their heading.
$setblock ^0 ^0 ^2 exile_core:fire_control[facing=$(away)]
setblock ^-1 ^0 ^2 exile_core:munitions_rack
$setblock ^0 ^0 ^3 createbigcannons:cannon_mount[facing=$(toward)]
$setblock ^0 ^1 ^3 createbigcannons:cast_iron_autocannon_breech[facing=$(away)]
$setblock ^0 ^1 ^4 createbigcannons:cast_iron_autocannon_recoil_spring[facing=$(away)]
$setblock ^0 ^1 ^5 createbigcannons:cast_iron_autocannon_barrel[facing=$(away)]
setblock ^0 ^0 ^4 minecraft:redstone_block
summon minecraft:spider ^0 ^0 ^12
