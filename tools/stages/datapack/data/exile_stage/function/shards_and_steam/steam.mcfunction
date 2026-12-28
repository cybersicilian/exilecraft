# Steam Engine (exile_frontier:shards_and_steam/steam), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/boiler
advancement grant @s until exile_frontier:shards_and_steam/bellbronze
advancement grant @s until exile_frontier:shards_and_steam/precision
advancement grant @s until exile_frontier:shards_and_steam/grey_metals
advancement grant @s until exile_frontier:shards_and_steam/route_boiler
exile trial skill all 10
give @s create:fluid_tank 1
give @s create:mechanical_pump 1
give @s create:blaze_burner 1
give @s exile_frontier:bellbronze_ingot 1
give @s exile_frontier:tuned_core 1
give @s create:precision_mechanism 1
give @s chemlib:lead_ingot 1
give @s chemlib:silver_ingot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Steam Engine"}]
