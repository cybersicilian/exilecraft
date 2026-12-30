# exile_core:bloomery: strike it with the sledge hammer to form it, coke and raw iron on the top ring, bellows on the lowest ring, then tap the hearth bare-handed
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/bloomery {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/bloomery {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/bloomery {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/bloomery {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s tconstruct:sledge_hammer
give @s tfmg:coal_coke 32
give @s minecraft:raw_iron 16
give @s exile_core:bellows
give @s tconstruct:flint_and_brick
tellraw @s [{"text": "bloomery: ", "color": "aqua"}, {"text": "strike it with the sledge hammer to form it, coke and raw iron on the top ring, bellows on the lowest ring, then tap the hearth bare-handed", "color": "gray"}]
