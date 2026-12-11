# A rough stone (exile_core:gemcutting/rough), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:gemcutting/geode
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s exile_core:geode_nodule 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A rough stone"}]
