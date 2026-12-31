# exile_core:first_command_post_work: climb the ladder, place the post on the pillar (13 up), use it bare-handed, pick townsfolk, then use the workbench to set them to work; beads in the crate pay wages
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_command_post_work {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_command_post_work {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_command_post_work {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_command_post_work {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s exile_command:command_post
give @s exile_commons:garnet_bead 16
commons found Demo Town
exile demo_state townsfolk
tellraw @s [{"text": "first_command_post_work: ", "color": "aqua"}, {"text": "climb the ladder, place the post on the pillar (13 up), use it bare-handed, pick townsfolk, then use the workbench to set them to work; beads in the crate pay wages", "color": "gray"}]
