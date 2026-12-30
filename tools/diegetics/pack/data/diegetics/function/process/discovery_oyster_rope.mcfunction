# exile_wilderness:discovery_oyster_rope: Pick the oysters empty-handed below the support. Use open seawater for the next crop.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_oyster_rope
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_oyster_rope
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_oyster_rope
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_oyster_rope
tellraw @s [{"text": "discovery_oyster_rope: ", "color": "aqua"}, {"text": "Pick the oysters empty-handed below the support. Use open seawater for the next crop.", "color": "gray"}]
