# Garden in the Dust (exile_core:landfall/field_garden), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/field_water
exile trial skill all 1
give @s exile_core:dew_cairn 1
give @s exile_core:rain_cistern 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Garden in the Dust"}]
