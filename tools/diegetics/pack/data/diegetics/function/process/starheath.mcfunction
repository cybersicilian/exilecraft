# exile_wilderness:starheath: Run in the Welkin at Y 320 or higher under a clear night sky. Pick an open flower empty-handed; it reopens on a later clear night.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/starheath
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/starheath
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/starheath
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/starheath
tellraw @s [{"text": "starheath: ", "color": "aqua"}, {"text": "Run in the Welkin at Y 320 or higher under a clear night sky. Pick an open flower empty-handed; it reopens on a later clear night.", "color": "gray"}]
