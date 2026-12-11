# The Slag Regent (exile_frontier:slag_regent/regent), act 5
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
exile flag set boss/foundry_keeper
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s from exile_frontier:foundry_keeper/root
advancement grant @s only exile_frontier:slag_regent/root
advancement grant @s until exile_frontier:slag_regent/kindled
advancement grant @s until exile_frontier:slag_regent/scorchsteel
advancement grant @s until exile_frontier:slag_regent/nether
advancement grant @s until exile_frontier:slag_regent/foundry
advancement grant @s until exile_frontier:slag_regent/rails
advancement grant @s until exile_frontier:slag_regent/far_cuisine
advancement grant @s until exile_frontier:slag_regent/blazing
advancement grant @s until exile_frontier:slag_regent/fireproof
advancement grant @s until exile_frontier:slag_regent/apprentice
advancement grant @s until exile_frontier:slag_regent/cobalt
advancement grant @s until exile_frontier:slag_regent/netherite
advancement grant @s until exile_frontier:slag_regent/timetable
advancement grant @s until exile_frontier:slag_regent/kindled
exile trial skill all 30
give @s exile_frontier:kindled_crucible 1
give @s exile_frontier:keepers_crucible 1
give @s exile_frontier:scorchsteel_ingot 1
give @s tconstruct:foundry_controller 1
give @s create:track_station 2
give @s create:controls 1
give @s create:blaze_cake 1
give @s minecraft:crimson_planks 8
give @s ars_nouveau:apprentice_spell_book 1
give @s tconstruct:cobalt_ingot 1
give @s minecraft:netherite_ingot 1
give @s create:schedule 1
give @s create:track_signal 1
exile boss slag_regent trial
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Slag Regent"}]
