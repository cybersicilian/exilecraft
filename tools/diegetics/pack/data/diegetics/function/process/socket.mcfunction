# exile_tinkers:socket: Clamp the sword. Lay the Sigil of Socketing and strike it with the granite. Strike in the cut gem. Use the Sigil of Withdrawal the same way to lift it whole.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/socket {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/socket {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/socket {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/socket {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s apotheosis:sigil_of_socketing 2
give @s apotheosis:sigil_of_withdrawal
give @s exile_tinkers:loose_granite
exile demo_state socket_stock
tellraw @s [{"text": "socket: ", "color": "aqua"}, {"text": "Clamp the sword. Lay the Sigil of Socketing and strike it with the granite. Strike in the cut gem. Use the Sigil of Withdrawal the same way to lift it whole.", "color": "gray"}]
