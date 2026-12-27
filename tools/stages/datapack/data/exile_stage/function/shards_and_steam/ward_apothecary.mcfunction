# The Field Apothecary (exile_frontier:shards_and_steam/ward_apothecary), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/ward_blooms
advancement grant @s until exile_frontier:shards_and_steam/ward_blooms
exile trial skill all 10
exile trial skill alchemy 9
give @s exile_core:gravebell_bloom 1
give @s exile_core:sunwort_bloom 1
give @s exile_core:nightlace_bloom 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Field Apothecary"}]
