# exile_legends:notice_board: Point at a notice to read it. Select it to accept, then select it again with the goods to deliver them. Scroll to turn the page.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/notice_board
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/notice_board
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/notice_board
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/notice_board
give @s minecraft:wheat 32
give @s minecraft:bread 16
commons found Demo Town
tellraw @s [{"text": "notice_board: ", "color": "aqua"}, {"text": "Point at a notice to read it. Select it to accept, then select it again with the goods to deliver them. Scroll to turn the page.", "color": "gray"}]
