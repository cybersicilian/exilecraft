# The Listening Dark (exile_frontier:warden/deep_dark), act 6
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
exile flag set boss/foundry_keeper
exile flag set boss/slag_regent
exile flag set boss/gale_orrery
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s from exile_frontier:foundry_keeper/root
advancement grant @s from exile_frontier:slag_regent/root
advancement grant @s only exile_frontier:warden/root
advancement grant @s until exile_frontier:warden/cinderite
advancement grant @s until exile_frontier:warden/gimbal
exile trial skill all 38
give @s exile_frontier:cinderite_ingot 1
give @s exile_frontier:orrery_gimbal 1
locate biome minecraft:deep_dark
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Listening Dark"}]
