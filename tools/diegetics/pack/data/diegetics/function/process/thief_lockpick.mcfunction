# exile_core:thief_lockpick: Try a locked town door or chest empty-handed, then use the pick.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
give @s exile_core:lockpick 2
tellraw @s [{"text": "thief_lockpick: ", "color": "aqua"}, {"text": "Try a locked town door or chest empty-handed, then use the pick.", "color": "gray"}]
