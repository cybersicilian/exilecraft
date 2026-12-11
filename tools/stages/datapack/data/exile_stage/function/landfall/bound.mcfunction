# A Bound Axe (exile_core:landfall/bound), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/stump
advancement grant @s until exile_core:landfall/twist
advancement grant @s until exile_core:landfall/hafted
exile trial skill all 1
give @s minecraft:stick 4
give @s tconstruct:dagger 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Bound Axe"}]
