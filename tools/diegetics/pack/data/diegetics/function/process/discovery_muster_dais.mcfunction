# exile_frontier:discovery_muster_dais: Fit the pin and ring. Check the dais empty-handed before fitting the shackle.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_muster_dais
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_muster_dais
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_muster_dais
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_muster_dais
give @s exile_frontier:yoke_pin
give @s exile_frontier:slew_ring
give @s exile_frontier:jess_shackle
tellraw @s [{"text": "discovery_muster_dais: ", "color": "aqua"}, {"text": "Fit the pin and ring. Check the dais empty-handed before fitting the shackle.", "color": "gray"}]
