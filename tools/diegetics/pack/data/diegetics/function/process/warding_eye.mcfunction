# exile_wilderness:warding_eye: Place a block in front of the eye to trigger a pulse. Use the wand on the eye and repeat.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/warding_eye {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/warding_eye {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/warding_eye {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/warding_eye {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:dirt 4
give @s ars_nouveau:dominion_wand
tellraw @s [{"text": "warding_eye: ", "color": "aqua"}, {"text": "Place a block in front of the eye to trigger a pulse. Use the wand on the eye and repeat.", "color": "gray"}]
