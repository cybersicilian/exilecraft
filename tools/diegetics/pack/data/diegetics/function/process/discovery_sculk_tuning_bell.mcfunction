# exile_frontier:discovery_sculk_tuning_bell: Ring the bell empty-handed. The Warden encounter needs the Hushed City plaza.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_sculk_tuning_bell
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_sculk_tuning_bell
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_sculk_tuning_bell
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_sculk_tuning_bell
tellraw @s [{"text": "discovery_sculk_tuning_bell: ", "color": "aqua"}, {"text": "Ring the bell empty-handed. The Warden encounter needs the Hushed City plaza.", "color": "gray"}]
