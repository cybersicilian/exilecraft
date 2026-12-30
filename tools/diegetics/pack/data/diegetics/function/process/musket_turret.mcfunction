# exile_core:musket_turret: Put the bullets in the crate next to the turret. Check the turret empty-handed.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/musket_turret
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/musket_turret
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/musket_turret
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/musket_turret
give @s irons_artifice:bullet 16
tellraw @s [{"text": "musket_turret: ", "color": "aqua"}, {"text": "Put the bullets in the crate next to the turret. Check the turret empty-handed.", "color": "gray"}]
