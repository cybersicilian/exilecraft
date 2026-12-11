# Lifted whole (exile_core:gemcutting/withdrawal), act 4
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s until exile_core:gemcutting/sigil
advancement grant @s until exile_frontier:foundry_keeper/root
exile trial skill all 22
exile trial skill gemcutting 19
give @s apotheosis:sigil_of_socketing 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Lifted whole"}]
