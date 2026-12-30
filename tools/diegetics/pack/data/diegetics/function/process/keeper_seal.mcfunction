# exile_frontier:keeper_seal: the Keeper has fallen (for good, in this world): use the seal and every seal block touching it opens; before, it only knocked
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/keeper_seal
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/keeper_seal
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/keeper_seal
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/keeper_seal
exile demo_state keeper_fallen
tellraw @s [{"text": "keeper_seal: ", "color": "aqua"}, {"text": "the Keeper has fallen (for good, in this world): use the seal and every seal block touching it opens; before, it only knocked", "color": "gray"}]
