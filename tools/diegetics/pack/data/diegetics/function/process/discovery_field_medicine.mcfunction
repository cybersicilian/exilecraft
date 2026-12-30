# exile_core:discovery_field_medicine: Tie two sheets of paper with cordage for two bandages. Canvas or parchment also works. Hold Use while injured.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_field_medicine
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_field_medicine
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_field_medicine
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_field_medicine
give @s minecraft:paper 2
give @s exile_tinkers:cordage
tellraw @s [{"text": "discovery_field_medicine: ", "color": "aqua"}, {"text": "Tie two sheets of paper with cordage for two bandages. Canvas or parchment also works. Hold Use while injured.", "color": "gray"}]
