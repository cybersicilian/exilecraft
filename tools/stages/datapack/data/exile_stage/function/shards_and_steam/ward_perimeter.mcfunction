# The Violet Boundary (exile_frontier:shards_and_steam/ward_perimeter), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/ward_apothecary
advancement grant @s until exile_frontier:shards_and_steam/ward_apothecary
exile trial skill all 10
give @s exile_core:flask 1
give @s exile_core:mortar_and_pestle 1
locate biome exile_frontier:dissonance
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Violet Boundary"}]
