# exile_frontier:ascent_gate: you stand in the Descent's landing below: use the Ascent gate two blocks west to go back up to the Descent chamber
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
exile demo_state foundry_landing
tellraw @s [{"text": "ascent_gate: ", "color": "aqua"}, {"text": "you stand in the Descent's landing below: use the Ascent gate two blocks west to go back up to the Descent chamber", "color": "gray"}]
