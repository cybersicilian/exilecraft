# exile_legends:haunt_lantern: Inspect the lantern, then place one within six blocks of a cleared Overworld delve and use it empty-handed.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/haunt_lantern
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/haunt_lantern
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/haunt_lantern
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/haunt_lantern
give @s exile_legends:haunt_lantern
tellraw @s [{"text": "haunt_lantern: ", "color": "aqua"}, {"text": "Inspect the lantern, then place one within six blocks of a cleared Overworld delve and use it empty-handed.", "color": "gray"}]
