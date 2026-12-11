# The town ledger (exile_commons:commons/ledger), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_commons:commons/town
exile trial skill all 5
give @s exile_commons:garnet_bead 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The town ledger"}]
