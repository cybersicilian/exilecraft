# Breeding pens (exile_core:husbandry/pens), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:husbandry/trough
exile trial skill all 5
exile trial skill husbandry 19
give @s animal_feeding_trough:feeding_trough 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Breeding pens"}]
