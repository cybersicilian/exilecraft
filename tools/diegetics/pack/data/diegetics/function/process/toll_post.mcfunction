# exile_legends:toll_post: stand by the post and use it to pay; with its boom laid, walking into it takes the toll and lifts it
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/toll_post {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/toll_post {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/toll_post {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/toll_post {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s minecraft:wheat 20
exile coins add 1000 garnet
tellraw @s [{"text": "toll_post: ", "color": "aqua"}, {"text": "stand by the post and use it to pay; with its boom laid, walking into it takes the toll and lifts it", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "a post placed by command lays no boom and has no share set (TollPostEntity.settle and fix) (#2564)", "color": "gray"}]
