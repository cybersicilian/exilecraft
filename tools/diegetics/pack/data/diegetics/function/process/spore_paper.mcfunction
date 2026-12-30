# exile_wilderness:spore_paper: use the printed paper to lift its cap; to lay one, a chanterelle in the main hand and paper in the off hand on the stone's top, then wait a night
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/spore_paper
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/spore_paper
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/spore_paper
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/spore_paper
give @s exile_wilderness:chanterelle 2
give @s minecraft:paper 4
tellraw @s [{"text": "spore_paper: ", "color": "aqua"}, {"text": "use the printed paper to lift its cap; to lay one, a chanterelle in the main hand and paper in the off hand on the stone's top, then wait a night", "color": "gray"}]
