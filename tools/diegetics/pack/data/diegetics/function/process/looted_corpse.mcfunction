# exile_frontier:looted_corpse: use the corpse before you to search it; each player finds their own share
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
exile demo_state wake_corpse
tellraw @s [{"text": "looted_corpse: ", "color": "aqua"}, {"text": "use the corpse before you to search it; each player finds their own share", "color": "gray"}]
