# exile_core:thief_lockpick: hold the pick and use a town's locked door or chest (town locks stand only in towns)
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
give @s exile_core:lockpick 2
tellraw @s [{"text": "thief_lockpick: ", "color": "aqua"}, {"text": "hold the pick and use a town's locked door or chest (town locks stand only in towns)", "color": "gray"}]
