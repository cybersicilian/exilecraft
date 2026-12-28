# At the Top of the Food Chain (exile_frontier:shards_and_steam/amber_apex), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/amber_hunt
advancement grant @s until exile_frontier:shards_and_steam/amber_hunt
exile trial skill all 10
give @s alexscaves:heavy_bone 1
give @s alexscaves:amber_curiosity 1
summon alexscaves:tremorsaurus ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"At the Top of the Food Chain"}]
