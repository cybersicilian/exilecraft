# exile_core:mason_table_chisel: lay a stone, sneak-use the chisel to switch the face, chisel it six times
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/mason_table_chisel
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/mason_table_chisel
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/mason_table_chisel
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/mason_table_chisel
give @s minecraft:stone 4
give @s exile_tinkers:chisel
tellraw @s [{"text": "mason_table_chisel: ", "color": "aqua"}, {"text": "lay a stone, sneak-use the chisel to switch the face, chisel it six times", "color": "gray"}]
