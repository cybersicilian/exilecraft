# exile_core:energy_core: Use the core empty-handed to check the frame. Place the four stabilisers at the same height as the core.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/energy_core
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/energy_core
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/energy_core
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/energy_core
give @s draconicevolution:energy_core_stabilizer 4
give @s draconicevolution:draconium_block 8
tellraw @s [{"text": "energy_core: ", "color": "aqua"}, {"text": "Use the core empty-handed to check the frame. Place the four stabilisers at the same height as the core.", "color": "gray"}]
