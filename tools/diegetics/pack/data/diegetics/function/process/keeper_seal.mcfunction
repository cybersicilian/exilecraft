# exile_frontier:keeper_seal: use the seal: an iron knock until the Foundry Keeper has fallen, then it opens
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/keeper_seal
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/keeper_seal
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/keeper_seal
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/keeper_seal
tellraw @s [{"text": "keeper_seal: ", "color": "aqua"}, {"text": "use the seal: an iron knock until the Foundry Keeper has fallen, then it opens", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "opening it needs the Foundry Keeper fallen (#2573)", "color": "gray"}]
