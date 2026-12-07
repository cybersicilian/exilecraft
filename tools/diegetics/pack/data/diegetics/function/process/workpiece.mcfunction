# exile_core:workpiece: hold use with an ingot toward the fire until it glows, lay it on the anvil, strike to draw it over the chalk, reheat when it dulls
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/workpiece
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/workpiece
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/workpiece
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/workpiece
give @s minecraft:iron_ingot 2
give @s exile_tinkers:loose_granite
give @s minecraft:stick 8
tellraw @s [{"text": "workpiece: ", "color": "aqua"}, {"text": "hold use with an ingot toward the fire until it glows, lay it on the anvil, strike to draw it over the chalk, reheat when it dulls", "color": "gray"}]
