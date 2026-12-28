# exile_core:trail_loadout: Place the stand and put the helmet on it. Sneak and use the stand empty-handed twice to swap and restore your gear.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
give @s minecraft:armor_stand
give @s tconstruct:travelers_helmet
tellraw @s [{"text": "trail_loadout: ", "color": "aqua"}, {"text": "Place the stand and put the helmet on it. Sneak and use the stand empty-handed twice to swap and restore your gear.", "color": "gray"}]
