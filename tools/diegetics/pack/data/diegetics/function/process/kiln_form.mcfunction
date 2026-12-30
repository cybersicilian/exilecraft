# exile_core:kiln_form: strike the kiln with the sledge hammer to form it, load bowls at the hatch, charcoal then fire on the floor block; use the roof bare-handed for progress
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/kiln_form {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/kiln_form {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/kiln_form {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/kiln_form {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s tconstruct:sledge_hammer
give @s exile_core:unfired_bowl 4
give @s minecraft:charcoal 16
give @s tconstruct:flint_and_brick
tellraw @s [{"text": "kiln_form: ", "color": "aqua"}, {"text": "strike the kiln with the sledge hammer to form it, load bowls at the hatch, charcoal then fire on the floor block; use the roof bare-handed for progress", "color": "gray"}]
