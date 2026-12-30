# exile_wilderness:wild_garden: use the ripe garden bare-handed to forage seeds and crops; it ripens again in its season
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/wild_garden
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/wild_garden
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/wild_garden
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/wild_garden
tellraw @s [{"text": "wild_garden: ", "color": "aqua"}, {"text": "use the ripe garden bare-handed to forage seeds and crops; it ripens again in its season", "color": "gray"}]
