# The Stellar Cannon Fires (exile_frontier:hollow_star/cannon_fired), act 10
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
exile flag set boss/foundry_keeper
exile flag set boss/slag_regent
exile flag set boss/gale_orrery
exile flag set boss/warden
exile flag set boss/sapper_leviathan
exile flag set boss/crane_foreman
exile flag set boss/iron_harrier
exile flag set boss/selenarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s from exile_frontier:foundry_keeper/root
advancement grant @s from exile_frontier:slag_regent/root
advancement grant @s from exile_frontier:warden/root
advancement grant @s from exile_frontier:wither/root
advancement grant @s from exile_frontier:ender_dragon/root
advancement grant @s from exile_frontier:above_the_sky/root
advancement grant @s only exile_frontier:hollow_star/root
advancement grant @s until exile_frontier:hollow_star/cannon_charged
advancement grant @s until exile_frontier:hollow_star/lens
exile trial skill all 75
give @s exile_frontier:starlit_lens 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Stellar Cannon Fires"}]
