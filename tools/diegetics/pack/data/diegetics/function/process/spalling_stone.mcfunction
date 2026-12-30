# exile_core:spalling_stone: lay a raw ore and strike it four times; lay an ingot and strike it six times for a plate
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/spalling_stone
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/spalling_stone
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/spalling_stone
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/spalling_stone
give @s minecraft:raw_iron 4
give @s minecraft:iron_ingot 2
give @s tconstruct:sledge_hammer
tellraw @s [{"text": "spalling_stone: ", "color": "aqua"}, {"text": "lay a raw ore and strike it four times; lay an ingot and strike it six times for a plate", "color": "gray"}]
