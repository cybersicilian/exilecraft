# exile_frontier:egress_stone: you are a ziggurat's party, floor 1 cleared (one rises ahead first if none stands near): use the lit Egress Stone to take everyone out; the ziggurat is spent
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
exile demo_state ziggurat_run
tellraw @s [{"text": "egress_stone: ", "color": "aqua"}, {"text": "you are a ziggurat's party, floor 1 cleared (one rises ahead first if none stands near): use the lit Egress Stone to take everyone out; the ziggurat is spent", "color": "gray"}]
