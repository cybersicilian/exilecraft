# Builds exile_frontier:resonance_panel before the player; called by process/resonance_panel turned to their heading.
setblock ^0 ^0 ^3 minecraft:stone_bricks
$setblock ^0 ^0 ^2 exile_frontier:resonance_panel[facing=$(toward),mode=standard]
