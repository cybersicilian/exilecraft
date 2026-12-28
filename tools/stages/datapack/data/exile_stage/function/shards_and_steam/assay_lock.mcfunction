# The Bullion Window (exile_frontier:shards_and_steam/assay_lock), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/assay_cast
advancement grant @s until exile_frontier:shards_and_steam/assay_cast
exile trial skill all 10
give @s exile_core:lead_gear 1
give @s exile_core:silver_gear 1
give @s exile_core:gold_gear 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Bullion Window"}]
