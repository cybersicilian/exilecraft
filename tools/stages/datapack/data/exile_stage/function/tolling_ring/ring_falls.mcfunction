# The Ring Falls (exile_frontier:tolling_ring/ring_falls), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/night_bells
exile trial skill all 5
give @s exile_frontier:cracked_tuning_fork 1
exile boss tolling_ring trial
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Ring Falls"}]
