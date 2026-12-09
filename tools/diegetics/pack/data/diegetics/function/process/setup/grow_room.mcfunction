# Builds exile_core:grow_room before the player; called by process/grow_room turned to their heading.
fill ^2 ^-1 ^2 ^-2 ^-1 ^10 minecraft:cobblestone
fill ^2 ^0 ^2 ^-2 ^3 ^10 minecraft:stone_bricks
fill ^1 ^0 ^3 ^-1 ^2 ^9 minecraft:air
fill ^1 ^-1 ^7 ^-1 ^-1 ^9 minecraft:dirt
setblock ^0 ^-1 ^8 minecraft:water
setblock ^0 ^3 ^4 minecraft:glowstone
setblock ^0 ^3 ^8 minecraft:glowstone
$setblock ^0 ^0 ^2 minecraft:spruce_door[half=lower,facing=$(away)]
$setblock ^0 ^1 ^2 minecraft:spruce_door[half=upper,facing=$(away)]
