# The Mossback Engine (exile_frontier:first_spark/mossback), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/splinter_core
advancement grant @s until exile_frontier:first_spark/spark
advancement grant @s until exile_frontier:first_spark/wiring
advancement grant @s until exile_frontier:first_spark/bronze
advancement grant @s until exile_frontier:first_spark/facade
advancement grant @s until exile_frontier:first_spark/computer
advancement grant @s until exile_frontier:first_spark/drawers
advancement grant @s until exile_frontier:first_spark/drawer_controller
advancement grant @s until exile_frontier:first_spark/magnet
advancement grant @s until exile_frontier:first_spark/overhead
advancement grant @s until exile_frontier:first_spark/wheels
advancement grant @s until exile_frontier:first_spark/machine_kitchen
advancement grant @s until exile_frontier:first_spark/novice
advancement grant @s until exile_frontier:first_spark/vault
advancement grant @s until exile_frontier:first_spark/monument
exile trial skill all 15
give @s exile_frontier:splinter_core 1
give @s createaddition:capacitor 1
give @s immersiveengineering:connector_lv 1
give @s alloyed:bronze_ingot 1
give @s exile_core:conduit_facade 1
give @s computercraft:computer_normal 1
give @s computercraft:monitor_normal 1
give @s storagedrawers:controller 1
give @s alexscaves:scarlet_magnet 1
give @s createaddition:alternator 1
give @s immersiveengineering:wirecoil_copper 8
give @s immersiveengineering:treated_post 1
give @s simulated:physics_assembler 1
give @s simulated:steering_wheel 1
give @s create:spout 1
give @s ars_nouveau:novice_spell_book 1
give @s create:item_vault 1
exile boss mossback_engine trial
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Mossback Engine"}]
