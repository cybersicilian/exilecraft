# Bellows (exile_core:landfall/bellows), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/charcoal
exile trial skill all 1
give @s exile_core:charcoal_pit 1
give @s minecraft:charcoal 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Bellows"}]
