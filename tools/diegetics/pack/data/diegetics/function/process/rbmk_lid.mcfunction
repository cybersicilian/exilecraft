# exile_core:rbmk_lid: Use the rod on the lid. Take it back empty-handed while it is cold.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/rbmk_lid
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/rbmk_lid
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/rbmk_lid
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/rbmk_lid
give @s hbm:rbmk_fuel_meu
tellraw @s [{"text": "rbmk_lid: ", "color": "aqua"}, {"text": "Use the rod on the lid. Take it back empty-handed while it is cold.", "color": "gray"}]
