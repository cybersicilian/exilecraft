# Watch on the Floes (exile_frontier:first_spark/ice_watch), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/ice_shelter
advancement grant @s until exile_frontier:first_spark/ice_shelter
advancement grant @s until exile_frontier:first_spark/ice_supper
exile trial skill all 15
give @s aquamirae:logbook 1
give @s aquamirae:esca 1
give @s aquamirae:luminescent_lamp 1
give @s aquamirae:sea_stew 1
summon aquamirae:scuttler ~4 ~ ~
summon aquamirae:shellback ~4 ~ ~
summon aquamirae:maw ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Watch on the Floes"}]
