# Builds exile_wilderness:warding_eye before the player; called by process/warding_eye turned to their heading.
$setblock ^0 ^0 ^2 exile_wilderness:warding_eye[facing=$(toward)]
setblock ^0 ^0 ^3 exile_core:logic_gate_lamp
