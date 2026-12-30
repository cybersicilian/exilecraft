# exile_wilderness:discovery_tidewater: Dig at the holes empty-handed while the tide is low. Test the next flood on a tidal flat.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_tidewater
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_tidewater
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_tidewater
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_tidewater
tellraw @s [{"text": "discovery_tidewater: ", "color": "aqua"}, {"text": "Dig at the holes empty-handed while the tide is low. Test the next flood on a tidal flat.", "color": "gray"}]
