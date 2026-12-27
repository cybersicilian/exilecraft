# The Iron Hunt (exile_frontier:first_spark/iron_hunt), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/notor_beacon
advancement grant @s until exile_frontier:first_spark/notor_beacon
advancement grant @s until exile_frontier:first_spark/floating_track
exile trial skill all 15
give @s alexscaves:notor_gizmo 1
give @s alexscaves:magnetic_light 1
give @s alexscaves:magnetic_activator 1
give @s alexscaves:magnetic_levitation_rail 4
give @s minecraft:minecart 1
summon alexscaves:teletor ~4 ~ ~
summon alexscaves:boundroid ~4 ~ ~
summon alexscaves:magnetron ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Iron Hunt"}]
