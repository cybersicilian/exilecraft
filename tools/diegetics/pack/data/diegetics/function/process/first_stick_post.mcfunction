# exile_core:first_stick_post: use a stick on the ground (not sneaking) to plant a post; plant four at a rectangle's corners and rope them round with cordage
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
give @s minecraft:stick 4
give @s exile_tinkers:cordage 8
tellraw @s [{"text": "first_stick_post: ", "color": "aqua"}, {"text": "use a stick on the ground (not sneaking) to plant a post; plant four at a rectangle's corners and rope them round with cordage", "color": "gray"}]
