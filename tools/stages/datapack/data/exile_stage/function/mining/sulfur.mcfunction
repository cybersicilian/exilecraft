# Sulphur (exile_core:mining/sulfur), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:mining/davy
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s exile_core:davy_lamp 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Sulphur"}]
