# Wok over Flame (exile_frontier:shards_and_steam/rice_fry), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/rice_steam
advancement grant @s until exile_frontier:shards_and_steam/rice_steam
exile trial skill all 10
give @s wok_and_bowl:steamed_rice 1
give @s wok_and_bowl:steamed_sticky_rice 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Wok over Flame"}]
