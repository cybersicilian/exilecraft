# exile_command:city_planning: Use an existing town or place the Charter on unclaimed land. Place the Command Post inside an enclosed room. Open Build with N and release with Shift to leave a draft. Check Works without placing the order.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
give @s exile_command:command_post
give @s exile_commons:charter
tellraw @s [{"text": "city_planning: ", "color": "aqua"}, {"text": "Use an existing town or place the Charter on unclaimed land. Place the Command Post inside an enclosed room. Open Build with N and release with Shift to leave a draft. Check Works without placing the order.", "color": "gray"}]
