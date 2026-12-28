# Passing Cargo (exile_frontier:shards_and_steam/pit_loading), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/pit_track
advancement grant @s until exile_frontier:shards_and_steam/pit_track
exile trial skill all 10
give @s create:controller_rail 1
give @s minecraft:powered_rail 2
give @s minecraft:rail 8
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Passing Cargo"}]
