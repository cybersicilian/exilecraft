# The Sapper Leviathan (exile_frontier:above_the_sky/sapper_leviathan), act 9
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
exile flag set boss/foundry_keeper
exile flag set boss/slag_regent
exile flag set boss/gale_orrery
exile flag set boss/warden
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s from exile_frontier:foundry_keeper/root
advancement grant @s from exile_frontier:slag_regent/root
advancement grant @s from exile_frontier:warden/root
advancement grant @s from exile_frontier:wither/root
advancement grant @s from exile_frontier:ender_dragon/root
advancement grant @s only exile_frontier:above_the_sky/root
advancement grant @s until exile_frontier:above_the_sky/dragons_breath
advancement grant @s until exile_frontier:above_the_sky/outer_end
advancement grant @s until exile_frontier:above_the_sky/ender_chest
advancement grant @s until exile_frontier:above_the_sky/shulker
advancement grant @s until exile_frontier:above_the_sky/ender_jar
advancement grant @s until exile_frontier:above_the_sky/titanium_alloy
advancement grant @s until exile_frontier:above_the_sky/rocket
advancement grant @s until exile_frontier:above_the_sky/orbit
advancement grant @s until exile_frontier:above_the_sky/moon
advancement grant @s until exile_frontier:above_the_sky/star_radar
advancement grant @s until exile_frontier:above_the_sky/spatial
advancement grant @s until exile_frontier:above_the_sky/factory_building
exile trial skill all 65
give @s minecraft:dragon_breath 4
give @s minecraft:dragon_breath 1
give @s minecraft:shulker_shell 1
give @s minecraft:ender_chest 1
give @s minecraft:shulker_box 1
give @s ars_additions:ender_source_jar 1
give @s rocketnautics:titanium_alloy 1
give @s rocketnautics:rocket_thruster 1
give @s celestech:star_radar 1
give @s ae2:spatial_storage_cell_2 1
give @s ae2:spatial_io_port 1
give @s exile_core:factory_controller 1
exile boss sapper_leviathan trial
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Sapper Leviathan"}]
