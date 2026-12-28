# Draw the Wire (exile_frontier:shards_and_steam/assay_draw), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/grey_metals
advancement grant @s until exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/grey_metals
exile trial skill all 10
give @s chemlib:lead_ingot 1
give @s chemlib:silver_ingot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Draw the Wire"}]
