# exile_core:crank_stone_saw: load stone, sand and water, turn the crank bare-handed (three turns a block), take slabs from the front tray
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/crank_stone_saw {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/crank_stone_saw {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/crank_stone_saw {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/crank_stone_saw {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:stone 16
give @s minecraft:sand 4
give @s minecraft:water_bucket
tellraw @s [{"text": "crank_stone_saw: ", "color": "aqua"}, {"text": "load stone, sand and water, turn the crank bare-handed (three turns a block), take slabs from the front tray", "color": "gray"}]
