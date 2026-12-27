# A Smokeless Kitchen (exile_frontier:first_spark/wire_kiln), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/line_crew
advancement grant @s until exile_frontier:first_spark/line_crew
exile trial skill all 15
give @s immersiveengineering:connector_lv_relay 1
give @s immersiveengineering:voltmeter 1
give @s immersiveengineering:wirecutter 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Smokeless Kitchen"}]
