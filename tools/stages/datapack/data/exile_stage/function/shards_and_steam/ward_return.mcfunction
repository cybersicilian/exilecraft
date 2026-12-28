# Two Wards, One Watch (exile_frontier:shards_and_steam/ward_return), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/ward_patrol
advancement grant @s until exile_frontier:shards_and_steam/ward_patrol
exile trial skill all 10
give @s irons_spellbooks:poisonward_ring 1
give @s exile_core:bandage 2
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Two Wards, One Watch"}]
