# exile_core:bench_vise: Clamp an ingot. Pull the side plate 5 times with an empty hand for rods. Clamp a rod and use the file 4 times for 4 screws.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/bench_vise {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/bench_vise {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/bench_vise {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/bench_vise {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:iron_ingot 2
give @s createaddition:iron_rod 2
exile demo_state filing_tool
tellraw @s [{"text": "bench_vise: ", "color": "aqua"}, {"text": "Clamp an ingot. Pull the side plate 5 times with an empty hand for rods. Clamp a rod and use the file 4 times for 4 screws.", "color": "gray"}]
