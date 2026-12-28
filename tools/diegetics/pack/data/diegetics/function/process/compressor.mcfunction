# exile_core:compressor: Feed iron into the compressor and check the total before adding more. A full batch takes 4,096 units.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/compressor
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/compressor
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/compressor
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/compressor
give @s minecraft:iron_ingot 64
tellraw @s [{"text": "compressor: ", "color": "aqua"}, {"text": "Feed iron into the compressor and check the total before adding more. A full batch takes 4,096 units.", "color": "gray"}]
