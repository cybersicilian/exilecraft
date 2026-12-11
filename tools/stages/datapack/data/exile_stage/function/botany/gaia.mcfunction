# The Gaia Guardian (exile_core:botany/gaia), act 8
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
advancement grant @s until exile_core:botany/terrasteel
advancement grant @s until exile_frontier:ender_dragon/dragon_falls
exile trial skill all 55
give @s minecraft:nether_star 1
give @s botania:terrasteel_ingot 1
summon botania:gaia_guardian ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Gaia Guardian"}]
