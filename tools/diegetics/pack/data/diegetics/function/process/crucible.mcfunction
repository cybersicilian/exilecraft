# exile_core:crucible: copper into the crucible over the fire; once melted use a raised grip empty-handed to lift it and use it on the ingot mould
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/crucible
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/crucible
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/crucible
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/crucible
give @s minecraft:raw_copper 4
give @s minecraft:stick 8
tellraw @s [{"text": "crucible: ", "color": "aqua"}, {"text": "copper into the crucible over the fire; once melted use a raised grip empty-handed to lift it and use it on the ingot mould", "color": "gray"}]
