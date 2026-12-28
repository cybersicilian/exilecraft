# Day and Night (exile_frontier:shards_and_steam/ward_blooms), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/ward_ring
advancement grant @s until exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/ward_ring
exile trial skill all 10
give @s irons_spellbooks:frostward_ring 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Day and Night"}]
