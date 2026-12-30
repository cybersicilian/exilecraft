# exile_core:coin_turret: put the beads in the chest beside the turret, use the turret to read them, the spider 10 blocks off comes for you: each shot spends a bead
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/coin_turret
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/coin_turret
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/coin_turret
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/coin_turret
give @s exile_commons:diamond_bead 16
tellraw @s [{"text": "coin_turret: ", "color": "aqua"}, {"text": "put the beads in the chest beside the turret, use the turret to read them, the spider 10 blocks off comes for you: each shot spends a bead", "color": "gray"}]
