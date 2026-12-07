# exile_core:process_fermentation_barrel: use apple juice on the barrel's top to pour it in, then one apple juice on its side (apple wine), wait, then take the wine bare-handed; no screen opens
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/process_fermentation_barrel
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/process_fermentation_barrel
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/process_fermentation_barrel
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/process_fermentation_barrel
give @s vinery:apple_juice 16
give @s vinery:wine_bottle 4
tellraw @s [{"text": "process_fermentation_barrel: ", "color": "aqua"}, {"text": "use apple juice on the barrel's top to pour it in, then one apple juice on its side (apple wine), wait, then take the wine bare-handed; no screen opens", "color": "gray"}]
