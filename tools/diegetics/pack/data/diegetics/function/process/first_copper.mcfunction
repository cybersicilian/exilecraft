# exile_core:first_copper: drop the copper and pick it up; use it on the crucible over the fire (~30 s a piece), use a raised grip empty-handed to lift it, pour into the mould; feed the fire
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_copper
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_copper
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_copper
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_copper
give @s minecraft:raw_copper 2
give @s minecraft:stick 8
tellraw @s [{"text": "first_copper: ", "color": "aqua"}, {"text": "drop the copper and pick it up; use it on the crucible over the fire (~30 s a piece), use a raised grip empty-handed to lift it, pour into the mould; feed the fire", "color": "gray"}]
