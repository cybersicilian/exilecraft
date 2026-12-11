# A flintlock (exile_core:gunsmithing/flintlock), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:gunsmithing/parts
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s exile_tinkers:gun_barrel 1
give @s exile_tinkers:gun_lock 1
give @s exile_tinkers:gun_stock 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A flintlock"}]
