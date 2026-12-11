# The Ancient Guardian (exile_frontier:shards_and_steam/ancient_guardian), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
exile trial skill all 10
summon legendary_monsters:ancient_guardian ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Ancient Guardian"}]
