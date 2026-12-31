# exile_legends:council_table: Place the Oak Desk, then crouch and use its top with an empty hand. Review Council without signing an order. Use the side for maps.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
give @s handcrafted:oak_desk
tellraw @s [{"text": "council_table: ", "color": "aqua"}, {"text": "Place the Oak Desk, then crouch and use its top with an empty hand. Review Council without signing an order. Use the side for maps.", "color": "gray"}]
