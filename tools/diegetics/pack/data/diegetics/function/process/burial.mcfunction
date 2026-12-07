# exile_legends:burial: set the filled coffin within 2 blocks of the headstone, then use the headstone to carve the name
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/burial {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/burial {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/burial {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/burial {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s exile_legends:coffin[custom_data={Departed:[I;1,2,3,4],Name:"Test Sleeper"}]
commons found Demo Town
tellraw @s [{"text": "burial: ", "color": "aqua"}, {"text": "set the filled coffin within 2 blocks of the headstone, then use the headstone to carve the name", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "a real burial needs a townsperson's death record; the coffin here is made up (#2564)", "color": "gray"}]
