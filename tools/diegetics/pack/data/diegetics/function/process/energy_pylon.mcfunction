# exile_core:energy_pylon: Place glass on top of the pylon. Check the transfer direction with an empty hand.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/energy_pylon
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/energy_pylon
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/energy_pylon
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/energy_pylon
give @s minecraft:glass 2
tellraw @s [{"text": "energy_pylon: ", "color": "aqua"}, {"text": "Place glass on top of the pylon. Check the transfer direction with an empty hand.", "color": "gray"}]
