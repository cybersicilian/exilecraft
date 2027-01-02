# Builds exile_tinkers:quench before the player; called by process/quench turned to their heading.
setblock ^0 ^0 ^2 tconstruct:tinkers_anvil{Material:"tconstruct:steel"}
setblock ^-2 ^0 ^2 minecraft:campfire[lit=true]
setblock ^2 ^0 ^2 minecraft:water_cauldron[level=3]
