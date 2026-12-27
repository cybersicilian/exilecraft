# Salt and Current (exile_frontier:first_spark/salt_works), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/pump_house
advancement grant @s until exile_frontier:first_spark/pump_house
advancement grant @s until exile_frontier:first_spark/bronze
exile trial skill all 15
give @s createaddition:electric_pump 1
give @s create:smart_fluid_pipe 1
give @s create:fluid_tank 1
give @s alloyed:bronze_ingot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Salt and Current"}]
