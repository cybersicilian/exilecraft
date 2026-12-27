# Inside the Geode (exile_core:landfall/trail_geode), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/trail_under
exile trial skill all 1
give @s minecraft:ladder 6
give @s minecraft:cobbled_deepslate 4
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Inside the Geode"}]
