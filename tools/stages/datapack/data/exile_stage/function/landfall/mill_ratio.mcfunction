# Two Speeds (exile_core:landfall/mill_ratio), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/mill_handle
exile trial skill all 1
give @s create:hand_crank 1
give @s create:shaft 2
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Two Speeds"}]
