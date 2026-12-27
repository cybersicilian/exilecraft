# Craft Eight Sails (exile_core:landfall/mill_sails), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/mill_loading
exile trial skill all 1
give @s create:andesite_tunnel 1
give @s create:depot 2
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Craft Eight Sails"}]
