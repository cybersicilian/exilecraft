# exile_legends:burial: a townsperson has died: take their coffin from your feet, set it within 2 blocks of the headstone, then use the headstone to carve the name
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/burial {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/burial {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/burial {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/burial {toward:"west",away:"east",left:"north",right:"south",rot:-90}
commons found Demo Town
exile demo_state burial
tellraw @s [{"text": "burial: ", "color": "aqua"}, {"text": "a townsperson has died: take their coffin from your feet, set it within 2 blocks of the headstone, then use the headstone to carve the name", "color": "gray"}]
