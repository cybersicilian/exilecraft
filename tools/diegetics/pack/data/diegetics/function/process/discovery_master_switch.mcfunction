# exile_frontier:discovery_master_switch: Hold Use with the fuse plate. Release before the switch closes to keep it.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_master_switch
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_master_switch
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_master_switch
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_master_switch
give @s exile_frontier:fulgurium_fuse_plate
tellraw @s [{"text": "discovery_master_switch: ", "color": "aqua"}, {"text": "Hold Use with the fuse plate. Release before the switch closes to keep it.", "color": "gray"}]
