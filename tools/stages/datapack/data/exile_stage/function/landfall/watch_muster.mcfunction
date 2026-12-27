# The Second Watch (exile_core:landfall/watch_muster), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/watch_lance
advancement grant @s until exile_core:landfall/watch_cloth
exile trial skill all 1
give @s tconstruct:javelin 1
give @s minecraft:gunpowder 1
give @s exile_core:bandage 1
give @s exile_core:splint 1
give @s exile_core:basket 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Second Watch"}]
