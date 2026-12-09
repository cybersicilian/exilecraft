# Builds exile_wilderness:wild_garden before the player; called by process/wild_garden turned to their heading.
setblock ^0 ^-1 ^2 minecraft:grass_block
setblock ^0 ^0 ^2 exile_wilderness:wild_garden[kind=windy,ripe=true]
