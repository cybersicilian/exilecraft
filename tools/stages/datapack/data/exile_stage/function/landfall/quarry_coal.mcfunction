# Read the Black Flecks (exile_core:landfall/quarry_coal), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/samples
exile trial skill all 1
give @s exile_core:loose_copper 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Read the Black Flecks"}]
