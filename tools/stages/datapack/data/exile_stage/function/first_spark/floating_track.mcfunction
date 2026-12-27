# The Floating Line (exile_frontier:first_spark/floating_track), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/swarf_yard
advancement grant @s until exile_frontier:first_spark/swarf_yard
exile trial skill all 15
give @s alexscaves:ferrouslime_ball 1
give @s alexscaves:metal_swarf 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Floating Line"}]
