# exile_core:process_fermentation_barrel: pour red grapejuice into the top, then add sugar on the side; the returned bottle makes the first red wine. Take it bare-handed, then add sugar and the spare wine bottle for the next batch; no screen opens
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_fermentation_barrel
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_fermentation_barrel
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_fermentation_barrel
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_fermentation_barrel
give @s vinery:red_grapejuice
give @s minecraft:sugar 2
give @s vinery:wine_bottle
tellraw @s [{"text": "process_fermentation_barrel: ", "color": "aqua"}, {"text": "pour red grapejuice into the top, then add sugar on the side; the returned bottle makes the first red wine. Take it bare-handed, then add sugar and the spare wine bottle for the next batch; no screen opens", "color": "gray"}]
