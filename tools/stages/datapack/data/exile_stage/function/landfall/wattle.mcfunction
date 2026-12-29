# Shut the World Out (exile_core:landfall/wattle), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/pegs
advancement grant @s until exile_core:landfall/frame
advancement grant @s until exile_core:landfall/weave
exile trial skill all 1
give @s exile_core:wooden_peg 1
give @s exile_core:wooden_frame 1
give @s exile_core:woven_panel 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Shut the World Out"}]
