# exile_core:compressor: Sneak and use the compressor to load the 64 iron ingots in the input slot. Check the count empty-handed. A full batch takes 4,096 ingots of one metal.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/compressor
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/compressor
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/compressor
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/compressor
give @s minecraft:iron_ingot 64
tellraw @s [{"text": "compressor: ", "color": "aqua"}, {"text": "Sneak and use the compressor to load the 64 iron ingots in the input slot. Check the count empty-handed. A full batch takes 4,096 ingots of one metal.", "color": "gray"}]
