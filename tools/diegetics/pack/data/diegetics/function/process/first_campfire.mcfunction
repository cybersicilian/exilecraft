# exile_core:first_campfire: place the campfire (it goes down unlit), hold use on it with the bow drill until it catches, feed it sticks
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
give @s minecraft:campfire
give @s exile_core:bow_drill
give @s minecraft:stick 8
give @s minecraft:oak_log 2
tellraw @s [{"text": "first_campfire: ", "color": "aqua"}, {"text": "place the campfire (it goes down unlit), hold use on it with the bow drill until it catches, feed it sticks", "color": "gray"}]
