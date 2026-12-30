# exile_commons:settlement_charter: On unclaimed ground away from other towns, place the Charter yourself. Use it to inspect the boundary, then open Residents.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
give @s exile_commons:charter
tellraw @s [{"text": "settlement_charter: ", "color": "aqua"}, {"text": "On unclaimed ground away from other towns, place the Charter yourself. Use it to inspect the boundary, then open Residents.", "color": "gray"}]
