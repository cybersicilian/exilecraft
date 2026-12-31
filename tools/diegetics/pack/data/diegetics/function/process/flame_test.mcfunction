# exile_core:flame_test: use bone meal, rock salt, coal or copper on the idle hearth: each flame shows its element's colour
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/flame_test {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/flame_test {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/flame_test {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/flame_test {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:bone_meal 4
give @s exile_core:rock_salt 4
give @s minecraft:coal 4
give @s minecraft:copper_ingot 2
tellraw @s [{"text": "flame_test: ", "color": "aqua"}, {"text": "use bone meal, rock salt, coal or copper on the idle hearth: each flame shows its element's colour", "color": "gray"}]
