# exile_core:mould: melt the copper in the crucible on the fire, lift it, pour into the mould; when it stops smoking take the head bare-handed
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/mould
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/mould
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/mould
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/mould
give @s minecraft:raw_copper 2
give @s minecraft:stick 8
tellraw @s [{"text": "mould: ", "color": "aqua"}, {"text": "melt the copper in the crucible on the fire, lift it, pour into the mould; when it stops smoking take the head bare-handed", "color": "gray"}]
