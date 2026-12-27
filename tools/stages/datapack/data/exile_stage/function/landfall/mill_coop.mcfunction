# When the River Runs Low (exile_core:landfall/mill_coop), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/mill_loading
advancement grant @s until exile_core:landfall/mill_loft
exile trial skill all 1
give @s create:andesite_tunnel 1
give @s create:depot 2
give @s create:vertical_gearbox 1
give @s create:turntable 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"When the River Runs Low"}]
