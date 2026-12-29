# exile_core:mortar: Hold the mortar in your main hand and sugar in the other. Aim into open air. Use four times for 100%. Add one sugar to a water cauldron over a lit campfire and stir.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
give @s exile_core:mortar_and_pestle
give @s minecraft:sugar 8
give @s minecraft:campfire
give @s exile_core:cauldron
give @s minecraft:water_bucket
give @s exile_core:paddle
tellraw @s [{"text": "mortar: ", "color": "aqua"}, {"text": "Hold the mortar in your main hand and sugar in the other. Aim into open air. Use four times for 100%. Add one sugar to a water cauldron over a lit campfire and stir.", "color": "gray"}]
