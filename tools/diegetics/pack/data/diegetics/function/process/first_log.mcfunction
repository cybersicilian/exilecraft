# exile_core:first_log: drop the oak log and pick it up for the card; then use the knife on the standing log's top (not sneaking): it becomes a stump and pops a bark strip
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_log
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_log
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_log
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_log
give @s minecraft:oak_log
give @s tconstruct:small_blade[custom_data={Material:"tconstruct:flint"}]
tellraw @s [{"text": "first_log: ", "color": "aqua"}, {"text": "drop the oak log and pick it up for the card; then use the knife on the standing log's top (not sneaking): it becomes a stump and pops a bark strip", "color": "gray"}]
