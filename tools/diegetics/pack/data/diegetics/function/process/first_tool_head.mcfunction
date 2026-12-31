# exile_core:first_tool_head: drop the head and pick it up; carve a handle from a stick on the stone with the knife, lay head, handle and cordage on the stump and strike with the granite
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/first_tool_head {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/first_tool_head {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/first_tool_head {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/first_tool_head {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s tconstruct:pick_head[custom_data={Material:"tconstruct:flint"}]
give @s tconstruct:small_blade[custom_data={Material:"tconstruct:flint"}]
give @s minecraft:stick 2
give @s exile_tinkers:cordage 2
give @s exile_tinkers:loose_granite
tellraw @s [{"text": "first_tool_head: ", "color": "aqua"}, {"text": "drop the head and pick it up; carve a handle from a stick on the stone with the knife, lay head, handle and cordage on the stump and strike with the granite", "color": "gray"}]
