# exile_frontier:egress_stone: use the lit stone to see its refusal
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/build/egress_stone
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/build/egress_stone
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/build/egress_stone
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/build/egress_stone
tellraw @s [{"text": "egress_stone: ", "color": "aqua"}, {"text": "use the lit stone to see its refusal", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "it takes a party out only from inside a ziggurat run (#2564)", "color": "gray"}]
