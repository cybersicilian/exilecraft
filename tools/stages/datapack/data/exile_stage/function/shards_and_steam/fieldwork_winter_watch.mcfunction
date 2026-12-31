# Winter Watch (exile_frontier:shards_and_steam/fieldwork_winter_watch), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/fieldwork_den_map
exile trial skill all 10
give @s irons_spellbooks:furled_map_ice_spider_den 1
summon irons_spellbooks:ice_spider ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Winter Watch"}]
