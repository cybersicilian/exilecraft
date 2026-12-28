# Builds exile_wilderness:dart_trap before the player; called by process/dart_trap turned to their heading.
$setblock ^0 ^0 ^2 exile_wilderness:dart_trap[facing=$(away)]{Items:[{Slot:0b,id:"minecraft:arrow",count:4}]}
setblock ^-1 ^0 ^2 minecraft:lever[face=floor]
