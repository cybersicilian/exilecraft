# Builds exile_wilderness:discovery_tidewater before the player; called by process/discovery_tidewater turned to their heading.
setblock ^0 ^-1 ^2 minecraft:mud
setblock ^0 ^0 ^2 exile_wilderness:tidewater[tide=0,shellfish=true]
