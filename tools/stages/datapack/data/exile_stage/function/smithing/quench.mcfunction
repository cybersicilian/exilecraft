# Heat, shape, quench (exile_core:smithing/quench), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:smithing/anvil
exile trial skill all 5
give @s tconstruct:tinkers_anvil 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Heat, shape, quench"}]
