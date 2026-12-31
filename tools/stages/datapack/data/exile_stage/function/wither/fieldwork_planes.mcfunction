# In and Out of Storage (exile_frontier:wither/fieldwork_planes), act 7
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
advancement grant @s only exile_frontier:wither/root
advancement grant @s until exile_frontier:wither/fieldwork_quartz
exile trial skill all 46
give @s ae2:formation_core 1
give @s ae2:annihilation_core 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"In and Out of Storage"}]
