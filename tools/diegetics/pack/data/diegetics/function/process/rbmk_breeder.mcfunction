# exile_core:rbmk_breeder: Craft a breeder rod with two depleted uranium down the middle and steel on both sides. Use it on the lid.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/rbmk_breeder
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/rbmk_breeder
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/rbmk_breeder
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/rbmk_breeder
give @s alloyed:steel_ingot 4
give @s hbm:depleted_uranium 2
tellraw @s [{"text": "rbmk_breeder: ", "color": "aqua"}, {"text": "Craft a breeder rod with two depleted uranium down the middle and steel on both sides. Use it on the lid.", "color": "gray"}]
