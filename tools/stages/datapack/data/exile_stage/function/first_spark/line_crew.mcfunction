# Line Crew (exile_frontier:first_spark/line_crew), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/overhead
advancement grant @s until exile_frontier:first_spark/overhead
advancement grant @s until exile_frontier:first_spark/root
exile trial skill all 15
give @s createaddition:alternator 1
give @s immersiveengineering:wirecoil_copper 8
give @s immersiveengineering:treated_post 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Line Crew"}]
