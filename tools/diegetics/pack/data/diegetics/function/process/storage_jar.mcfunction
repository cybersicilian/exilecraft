# exile_core:storage_jar: use a stack on the jar to put it in, then bare-handed to take the last stack out
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/storage_jar
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/storage_jar
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/storage_jar
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/storage_jar
give @s minecraft:bread 16
give @s minecraft:wheat 32
tellraw @s [{"text": "storage_jar: ", "color": "aqua"}, {"text": "use a stack on the jar to put it in, then bare-handed to take the last stack out", "color": "gray"}]
