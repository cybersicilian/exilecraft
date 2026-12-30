# exile_core:fusion_core: Point both injectors at the core on the same level. Check the core empty-handed.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/fusion_core
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/fusion_core
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/fusion_core
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/fusion_core
give @s draconicevolution:basic_crafting_injector 2
tellraw @s [{"text": "fusion_core: ", "color": "aqua"}, {"text": "Point both injectors at the core on the same level. Check the core empty-handed.", "color": "gray"}]
