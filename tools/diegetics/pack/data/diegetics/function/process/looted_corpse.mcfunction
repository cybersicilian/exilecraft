# exile_frontier:looted_corpse: use a looted corpse to search it; each player finds their own share
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
tellraw @s [{"text": "looted_corpse: ", "color": "aqua"}, {"text": "use a looted corpse to search it; each player finds their own share", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "a corpse placed by command carries no loot table; find one in the Wake (#2564)", "color": "gray"}]
