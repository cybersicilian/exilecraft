# Drover (exile_core:husbandry/drover), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:husbandry/loupe
exile trial skill all 5
exile trial skill husbandry 89
give @s exile_genomics:breeders_loupe 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Drover"}]
