# exile_core:keystone_herb: use an open flower bare-handed to pick its bloom; it stays spent until its own moment comes again
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/keystone_herb
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/keystone_herb
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/keystone_herb
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/keystone_herb
tellraw @s [{"text": "keystone_herb: ", "color": "aqua"}, {"text": "use an open flower bare-handed to pick its bloom; it stays spent until its own moment comes again", "color": "gray"}]
