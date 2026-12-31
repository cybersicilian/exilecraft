# exile_tinkers:carving: sneak-use a stick, leather or a feather on the log's top to lay it (planks and string with the blade in the other hand), then hold use with the flint blade and sweep off the stock outside the outline
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/carving
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/carving
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/carving
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/carving
give @s minecraft:stick 8
give @s minecraft:bone 4
give @s minecraft:leather 4
give @s minecraft:string 4
give @s minecraft:feather 4
give @s minecraft:crimson_planks 2
give @s tconstruct:small_blade[custom_data={Material:"tconstruct:flint"}]
tellraw @s [{"text": "carving: ", "color": "aqua"}, {"text": "sneak-use a stick, leather or a feather on the log's top to lay it (planks and string with the blade in the other hand), then hold use with the flint blade and sweep off the stock outside the outline", "color": "gray"}]
