# exile_frontier:cast_lock: use a Cast Key on the lock: every lock block touching it opens and the key is spent
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/cast_lock
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/cast_lock
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/cast_lock
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/cast_lock
give @s exile_frontier:cast_key 2
tellraw @s [{"text": "cast_lock: ", "color": "aqua"}, {"text": "use a Cast Key on the lock: every lock block touching it opens and the key is spent", "color": "gray"}]
