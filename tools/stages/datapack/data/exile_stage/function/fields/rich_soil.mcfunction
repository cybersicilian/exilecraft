# Rich soil (exile_core:fields/rich_soil), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:fields/harvest
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Rich soil"}]
