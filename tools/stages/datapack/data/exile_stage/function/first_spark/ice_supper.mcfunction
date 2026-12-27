# A Hot Supper (exile_frontier:first_spark/ice_supper), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/ice_garden
advancement grant @s until exile_frontier:first_spark/ice_garden
exile trial skill all 15
give @s aquamirae:wisteria_niveis 1
give @s aquamirae:oxyhelium 1
summon aquamirae:spinefish ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Hot Supper"}]
