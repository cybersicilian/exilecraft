# exile_core:bench_vise: use an ingot on the vise, then the draw plate on its side bare-handed (five pulls) for rods; clamp a rod and file it (four strokes) for screws
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/bench_vise {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/bench_vise {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/bench_vise {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/bench_vise {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:iron_ingot 2
give @s createaddition:iron_rod 2
tellraw @s [{"text": "bench_vise: ", "color": "aqua"}, {"text": "use an ingot on the vise, then the draw plate on its side bare-handed (five pulls) for rods; clamp a rod and file it (four strokes) for screws", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "no file yet: files come with #2333, until then filing can't be tried", "color": "gray"}]
