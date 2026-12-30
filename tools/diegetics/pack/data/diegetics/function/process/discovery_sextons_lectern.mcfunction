# exile_frontier:discovery_sextons_lectern: In a clear test field, count 9 lids on the raised court. Open the Register on the lectern to call the Dread Lich. Keep other grave lids more than 26 blocks away.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/discovery_sextons_lectern
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/discovery_sextons_lectern
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/discovery_sextons_lectern
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/discovery_sextons_lectern
give @s exile_frontier:sextons_register
tellraw @s [{"text": "discovery_sextons_lectern: ", "color": "aqua"}, {"text": "In a clear test field, count 9 lids on the raised court. Open the Register on the lectern to call the Dread Lich. Keep other grave lids more than 26 blocks away.", "color": "gray"}]
