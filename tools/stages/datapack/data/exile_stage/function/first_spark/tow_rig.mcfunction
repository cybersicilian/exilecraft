# Roadside Rescue (exile_frontier:first_spark/tow_rig), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/suspension
advancement grant @s until exile_frontier:first_spark/suspension
exile trial skill all 15
give @s simulated:swivel_bearing 1
give @s simulated:spring 1
give @s simulated:torsion_spring 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Roadside Rescue"}]
