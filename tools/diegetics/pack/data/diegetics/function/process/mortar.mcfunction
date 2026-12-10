# exile_core:mortar: hold the mortar in the main hand and sugar in the off hand, then use it a few times; the sugar's tooltip shows how ground it is
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
give @s exile_core:mortar_and_pestle
give @s minecraft:sugar 8
tellraw @s [{"text": "mortar: ", "color": "aqua"}, {"text": "hold the mortar in the main hand and sugar in the off hand, then use it a few times; the sugar's tooltip shows how ground it is", "color": "gray"}]
