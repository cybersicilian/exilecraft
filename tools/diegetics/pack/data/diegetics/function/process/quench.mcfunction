# exile_tinkers:quench: forge a steel part on the anvil (heat it at the fire, strike the chalk); it comes off soft and hot: use it on the water cauldron while it glows. Reheat at the fire if it has cooled
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/quench
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/quench
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/quench
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/quench
give @s alloyed:steel_ingot 2
give @s tconstruct:sledge_hammer
tellraw @s [{"text": "quench: ", "color": "aqua"}, {"text": "forge a steel part on the anvil (heat it at the fire, strike the chalk); it comes off soft and hot: use it on the water cauldron while it glows. Reheat at the fire if it has cooled", "color": "gray"}]
