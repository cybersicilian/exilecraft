# exile_tinkers:socket: clamp a Tinkers tool or a gun, lay a sigil of socketing and strike to add a socket, then lay a gem (the Apotheosis creative tab) and strike to set it; the card stands on the first gem set. A sigil of withdrawal takes the gems back out
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] rotated 0 0 run function diegetics:process/setup/socket {toward:"north",away:"south",left:"east",right:"west",rot:0}
execute if entity @s[y_rotation=45..135] rotated 90 0 run function diegetics:process/setup/socket {toward:"east",away:"west",left:"south",right:"north",rot:90}
execute if entity @s[y_rotation=135..-135] rotated 180 0 run function diegetics:process/setup/socket {toward:"south",away:"north",left:"west",right:"east",rot:180}
execute if entity @s[y_rotation=-135..-45] rotated -90 0 run function diegetics:process/setup/socket {toward:"west",away:"east",left:"north",right:"south",rot:-90}
give @s apotheosis:sigil_of_socketing 2
give @s apotheosis:sigil_of_withdrawal
give @s exile_tinkers:loose_granite
tellraw @s [{"text": "socket: ", "color": "aqua"}, {"text": "clamp a Tinkers tool or a gun, lay a sigil of socketing and strike to add a socket, then lay a gem (the Apotheosis creative tab) and strike to set it; the card stands on the first gem set. A sigil of withdrawal takes the gems back out", "color": "gray"}]
tellraw @s [{"text": "not set up: ", "color": "yellow"}, {"text": "no tool or gem is given: make a Tinkers tool with the tinker_station kit (or a gun with the guns kit) and take a gem from the Apotheosis creative tab", "color": "gray"}]
