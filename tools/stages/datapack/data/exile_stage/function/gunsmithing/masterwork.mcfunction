# A lock that never fails (exile_core:gunsmithing/masterwork), act 5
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
advancement grant @s until exile_core:gunsmithing/rifle
exile trial skill all 30
exile trial skill gunsmithing 98
give @s irons_artifice:clockwork_rifle 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A lock that never fails"}]
