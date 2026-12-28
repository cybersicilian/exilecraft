# Scrap Merchant (exile_frontier:first_spark/swarf_yard), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/opposite_poles
advancement grant @s until exile_frontier:first_spark/opposite_poles
exile trial skill all 15
give @s alexscaves:scarlet_magnet 1
give @s alexscaves:azure_magnet 1
summon alexscaves:ferrouslime ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Scrap Merchant"}]
