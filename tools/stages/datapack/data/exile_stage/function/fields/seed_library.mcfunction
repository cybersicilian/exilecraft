# The seed library (exile_core:fields/seed_library), act 0
gamemode survival @s
advancement grant @s until exile_core:fields/packet
exile trial skill all 1
give @s exile_genomics:seed_packet 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The seed library"}]
