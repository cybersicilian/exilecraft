# No Shovel Needed (exile_core:landfall/mattock), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/bound
exile trial skill all 1
give @s tconstruct:hand_axe 1
give @s exile_tinkers:bark_strip 2
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"No Shovel Needed"}]
