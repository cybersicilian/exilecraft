# exile_tinkers:carving: sneak-use a stick on the log's top to lay it, then hold use with the flint blade and sweep off the wood outside the outline
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/build/carving
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/build/carving
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/build/carving
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/build/carving
give @s minecraft:stick 8
give @s minecraft:bone 4
give @s tconstruct:small_blade[tconstruct:material="tconstruct:flint"]
tellraw @s [{"text": "carving: ", "color": "aqua"}, {"text": "sneak-use a stick on the log's top to lay it, then hold use with the flint blade and sweep off the wood outside the outline", "color": "gray"}]
