# Make a Splint (exile_core:landfall/make_splint), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/bandage
exile trial skill all 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Make a Splint"}]
