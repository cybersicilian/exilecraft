# Gold in the Tailings (exile_frontier:shards_and_steam/pit_crush), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/pit_sort
advancement grant @s until exile_frontier:shards_and_steam/pit_sort
exile trial skill all 10
give @s create:smart_chute 2
give @s create:content_observer 1
give @s tfmg:raw_lead 1
give @s minecraft:raw_gold 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Gold in the Tailings"}]
