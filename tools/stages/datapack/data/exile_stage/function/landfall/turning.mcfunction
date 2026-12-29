# Let the Land Work (exile_core:landfall/turning), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/alloy
advancement grant @s until exile_core:landfall/clay
advancement grant @s until exile_core:landfall/route_gear_up
advancement grant @s until exile_core:landfall/route_alloy
exile trial skill all 1
give @s create:andesite_alloy 1
give @s create:andesite_casing 1
give @s minecraft:clay_ball 4
give @s exile_core:pit_kiln 1
give @s exile_core:crock 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Let the Land Work"}]
