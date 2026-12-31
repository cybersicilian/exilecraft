# exile_core:kiln_hatch: bowls, grass, logs on the hatch, then light it; when the fire is out use it bare-handed (sneak for all)
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/kiln_hatch {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/kiln_hatch {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/kiln_hatch {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/kiln_hatch {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s exile_core:unfired_bowl 4
give @s minecraft:short_grass 4
give @s minecraft:oak_log 8
give @s tconstruct:flint_and_brick
tellraw @s [{"text": "kiln_hatch: ", "color": "aqua"}, {"text": "bowls, grass, logs on the hatch, then light it; when the fire is out use it bare-handed (sneak for all)", "color": "gray"}]
