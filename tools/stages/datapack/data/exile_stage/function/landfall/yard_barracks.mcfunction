# The Bunkhouse (exile_core:landfall/yard_barracks), act 0
gamemode survival @s
advancement grant @s only exile_core:landfall/root
advancement grant @s until exile_core:landfall/yard_inventory
advancement grant @s until exile_core:landfall/yard_spares
exile trial skill all 1
give @s exile_core:storehouse_controller 1
give @s exile_core:storehouse_rack 4
give @s exile_core:parts_pouch 1
give @s tconstruct:tool_handle 1
give @s tconstruct:small_blade 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Bunkhouse"}]
