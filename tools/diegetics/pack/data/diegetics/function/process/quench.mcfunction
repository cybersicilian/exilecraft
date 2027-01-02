# exile_tinkers:quench: Put tongs in your offhand. Hold Use with steel at the fire until it flares. Use the anvil top or side, hammer the chalk marks, then use the glowing part on the water cauldron. Reheat if cold.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/quench
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/quench
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/quench
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/quench
give @s alloyed:steel_ingot 2
give @s tconstruct:sledge_hammer
give @s exile_tinkers:tongs
tellraw @s [{"text": "quench: ", "color": "aqua"}, {"text": "Put tongs in your offhand. Hold Use with steel at the fire until it flares. Use the anvil top or side, hammer the chalk marks, then use the glowing part on the water cauldron. Reheat if cold.", "color": "gray"}]
