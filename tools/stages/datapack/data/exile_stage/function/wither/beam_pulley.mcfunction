# Belt on a beam (exile_frontier:wither/beam_pulley), act 7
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
advancement grant @s until exile_frontier:wither/laser
advancement grant @s until exile_frontier:first_spark/drive_pulley
exile trial skill all 46
give @s oritech:laser_arm_block 1
give @s exile_core:drive_pulley 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Belt on a beam"}]
