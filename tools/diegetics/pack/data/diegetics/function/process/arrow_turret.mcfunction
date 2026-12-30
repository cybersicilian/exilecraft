# exile_core:arrow_turret: stand arrows in the rack beside the turret, use the turret to read what it reaches; the spider 10 blocks off comes for you
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/arrow_turret
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/arrow_turret
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/arrow_turret
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/arrow_turret
give @s tconstruct:arrow 32
tellraw @s [{"text": "arrow_turret: ", "color": "aqua"}, {"text": "stand arrows in the rack beside the turret, use the turret to read what it reaches; the spider 10 blocks off comes for you", "color": "gray"}]
