# exile_scp:glowbulb_plant: Pick the ripe bulb empty-handed and plant it on the spare dirt.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/glowbulb_plant
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/glowbulb_plant
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/glowbulb_plant
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/glowbulb_plant
tellraw @s [{"text": "glowbulb_plant: ", "color": "aqua"}, {"text": "Pick the ripe bulb empty-handed and plant it on the spare dirt.", "color": "gray"}]
