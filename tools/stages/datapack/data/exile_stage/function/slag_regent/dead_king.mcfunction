# The Dead King (exile_frontier:slag_regent/dead_king), act 5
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
exile trial skill all 30
summon irons_spellbooks:dead_king ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Dead King"}]
