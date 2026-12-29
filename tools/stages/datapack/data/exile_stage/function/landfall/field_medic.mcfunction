# Field Medic (exile_core:landfall/field_medic), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/make_splint
exile trial skill all 1
give @s exile_core:splint 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Field Medic"}]
