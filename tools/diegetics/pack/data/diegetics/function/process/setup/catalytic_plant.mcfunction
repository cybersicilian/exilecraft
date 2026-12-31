# Builds exile_core:catalytic_plant before the player; called by process/catalytic_plant turned to their heading.
setblock ^1 ^0 ^2 create:fluid_tank
setblock ^0 ^0 ^2 exile_core:sample_prism
setblock ^-1 ^0 ^2 create:mechanical_pump
setblock ^1 ^1 ^2 immersiveengineering:coil_lv
setblock ^0 ^1 ^2 create:chute
setblock ^-1 ^1 ^2 exile_core:catalyst_window
setblock ^2 ^1 ^2 createaddition:creative_energy
