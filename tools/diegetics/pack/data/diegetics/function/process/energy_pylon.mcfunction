# exile_core:energy_pylon: Form and activate the core with four stabilisers at its height. Put glass on top of the pylon. Use the pylon empty-handed to trace the link. Crouch and use it to select another core.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/energy_pylon
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/energy_pylon
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/energy_pylon
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/energy_pylon
give @s minecraft:glass 2
give @s draconicevolution:energy_core_stabilizer 4
give @s draconicevolution:draconium_block 8
tellraw @s [{"text": "energy_pylon: ", "color": "aqua"}, {"text": "Form and activate the core with four stabilisers at its height. Put glass on top of the pylon. Use the pylon empty-handed to trace the link. Crouch and use it to select another core.", "color": "gray"}]
