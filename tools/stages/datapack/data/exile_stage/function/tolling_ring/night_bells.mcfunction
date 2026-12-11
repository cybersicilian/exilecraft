# The Tuning Fork (exile_frontier:tolling_ring/night_bells), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/press
advancement grant @s until exile_frontier:tolling_ring/heat
advancement grant @s until exile_frontier:tolling_ring/smeltery
advancement grant @s until exile_frontier:tolling_ring/coke
advancement grant @s until exile_frontier:tolling_ring/blast
advancement grant @s until exile_frontier:tolling_ring/brass
advancement grant @s until exile_frontier:tolling_ring/wire
advancement grant @s until exile_frontier:tolling_ring/pipes
advancement grant @s until exile_frontier:tolling_ring/cart
advancement grant @s until exile_frontier:tolling_ring/stove
advancement grant @s until exile_frontier:tolling_ring/market
advancement grant @s until exile_frontier:tolling_ring/brew
advancement grant @s until exile_frontier:tolling_ring/delve
exile trial skill all 5
give @s create:mechanical_press 1
give @s tfmg:coal_coke 1
give @s tconstruct:smeltery_controller 1
give @s tfmg:cast_iron_ingot 1
give @s exile_core:blast_furnace 1
give @s minecraft:iron_ingot 1
give @s create:blaze_burner 1
give @s create:mechanical_mixer 1
give @s create:brass_ingot 1
give @s createaddition:rolling_mill 1
give @s createaddition:copper_wire 4
give @s create:mechanical_pump 1
give @s create:fluid_tank 1
give @s farmersdelight:stove 1
give @s farmersdelight:cooking_pot 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Tuning Fork"}]
