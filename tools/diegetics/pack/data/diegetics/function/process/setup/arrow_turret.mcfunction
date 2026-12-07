# Builds exile_core:arrow_turret before the player; called by process/arrow_turret turned to their heading.
setblock ^0 ^0 ^2 exile_core:arrow_turret
setblock ^-1 ^0 ^2 exile_core:arrow_rack
summon minecraft:spider ^0 ^0 ^12
