# The Prospector’s Cabinet (exile_core:landfall/quarry_display), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/quarry_rocker
advancement grant @s until exile_core:landfall/quarry_tub
exile trial skill all 1
give @s exile_core:rocker_box 1
give @s create:copper_nugget 6
give @s exile_core:leaching_tub 1
give @s exile_core:chemists_bench 1
give @s exile_core:tannin 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Prospector\u2019s Cabinet"}]
