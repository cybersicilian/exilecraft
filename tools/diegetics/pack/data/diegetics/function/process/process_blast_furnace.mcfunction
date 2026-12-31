# exile_core:process_blast_furnace: coke and raw iron on the hearth (or down the shaft), bellows until the face glows white, then tap it bare-handed
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/process_blast_furnace {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/process_blast_furnace {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/process_blast_furnace {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/process_blast_furnace {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s tfmg:coal_coke 8
give @s minecraft:raw_iron 4
give @s exile_core:bellows
tellraw @s [{"text": "process_blast_furnace: ", "color": "aqua"}, {"text": "coke and raw iron on the hearth (or down the shaft), bellows until the face glows white, then tap it bare-handed", "color": "gray"}]
