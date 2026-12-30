# exile_wilderness:kitegrass: Run on a Welkin island. Follow the lean of the grass towards an updraft.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/kitegrass
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/kitegrass
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/kitegrass
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/kitegrass
tellraw @s [{"text": "kitegrass: ", "color": "aqua"}, {"text": "Run on a Welkin island. Follow the lean of the grass towards an updraft.", "color": "gray"}]
