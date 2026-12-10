# exile_core:first_clay: dig clay by hand; sneak-use a ball on a block to start a piece, use bare-handed to pick the form, add and pinch to the outline
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/first_clay
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/first_clay
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/first_clay
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/first_clay
tellraw @s [{"text": "first_clay: ", "color": "aqua"}, {"text": "dig clay by hand; sneak-use a ball on a block to start a piece, use bare-handed to pick the form, add and pinch to the outline", "color": "gray"}]
