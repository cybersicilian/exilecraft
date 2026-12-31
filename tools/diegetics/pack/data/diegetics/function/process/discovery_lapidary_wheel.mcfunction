# exile_tinkers:discovery_lapidary_wheel: Put the rough opal on the wheel. Grind a chalked facet, then sneak and lift the stone empty-handed.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_lapidary_wheel
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_lapidary_wheel
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_lapidary_wheel
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_lapidary_wheel
give @s exile_core:rough_opal
tellraw @s [{"text": "discovery_lapidary_wheel: ", "color": "aqua"}, {"text": "Put the rough opal on the wheel. Grind a chalked facet, then sneak and lift the stone empty-handed.", "color": "gray"}]
