# Lead and Silver (exile_frontier:shards_and_steam/grey_metals), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/cupel
advancement grant @s until exile_frontier:shards_and_steam/bellbronze
exile trial skill all 10
give @s exile_core:cupel_hearth 1
give @s exile_frontier:bellbronze_ingot 1
give @s exile_frontier:tuned_core 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Lead and Silver"}]
