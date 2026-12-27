# The Assayer’s Bench (exile_frontier:shards_and_steam/assay_lab), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/assay_draw
advancement grant @s until exile_frontier:shards_and_steam/assay_draw
exile trial skill all 10
give @s createaddition:rolling_mill 1
give @s exile_core:lead_rod 1
give @s exile_core:lead_wire 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Assayer\u2019s Bench"}]
