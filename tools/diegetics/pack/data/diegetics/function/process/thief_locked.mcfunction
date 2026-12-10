# exile_core:thief_locked: use a town's locked door or chest bare-handed: the knock and this card, then try the pick
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
give @s exile_core:lockpick 2
tellraw @s [{"text": "thief_locked: ", "color": "aqua"}, {"text": "use a town's locked door or chest bare-handed: the knock and this card, then try the pick", "color": "gray"}]
