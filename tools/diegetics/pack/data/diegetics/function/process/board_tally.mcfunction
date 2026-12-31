# exile_core:board_tally: rope the four posts with cordage around the loop, then use a corner post with an empty hand to stand up its tally
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/board_tally
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/board_tally
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/board_tally
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/board_tally
give @s exile_tinkers:cordage 8
give @s minecraft:oak_planks 16
tellraw @s [{"text": "board_tally: ", "color": "aqua"}, {"text": "rope the four posts with cordage around the loop, then use a corner post with an empty hand to stand up its tally", "color": "gray"}]
