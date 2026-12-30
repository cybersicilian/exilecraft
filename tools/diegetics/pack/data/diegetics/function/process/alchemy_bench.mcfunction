# exile_core:alchemy_bench: brew one draught by hand in the cauldron (magma heats it), then use the bench bare-handed to stand up the brews you know
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/alchemy_bench {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/alchemy_bench {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/alchemy_bench {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/alchemy_bench {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:water_bucket
give @s minecraft:wheat 4
give @s minecraft:apple 4
give @s exile_core:paddle
give @s exile_core:bellows
give @s minecraft:glass_bottle 4
tellraw @s [{"text": "alchemy_bench: ", "color": "aqua"}, {"text": "brew one draught by hand in the cauldron (magma heats it), then use the bench bare-handed to stand up the brews you know", "color": "gray"}]
