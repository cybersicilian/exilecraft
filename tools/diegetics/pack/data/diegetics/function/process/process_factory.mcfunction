# exile_core:process_factory: Form the hall. Leave the right port on Items In. Put one stick in the chest against it. Enter and mount the funnel on the matching port, pointing into the room. Collect the stick.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_factory {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_factory {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_factory {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_factory {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s create:wrench
give @s create:andesite_funnel
give @s minecraft:stick 4
tellraw @s [{"text": "process_factory: ", "color": "aqua"}, {"text": "Form the hall. Leave the right port on Items In. Put one stick in the chest against it. Enter and mount the funnel on the matching port, pointing into the room. Collect the stick.", "color": "gray"}]
