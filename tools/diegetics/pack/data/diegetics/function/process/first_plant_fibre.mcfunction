# exile_core:first_plant_fibre: Drop the fibre and pick it back up. Make two cords from three fibres each, then bind them together.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_plant_fibre
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_plant_fibre
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_plant_fibre
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_plant_fibre
give @s exile_tinkers:plant_fibre 6
tellraw @s [{"text": "first_plant_fibre: ", "color": "aqua"}, {"text": "Drop the fibre and pick it back up. Make two cords from three fibres each, then bind them together.", "color": "gray"}]
