# From incendium:clocks/main (Exilecraft override, #2257). @s: a mob in #incendium:mobs_no_player, at @s.
execute if entity @s[tag=!in.checked] run function incendium:entity/mob/init
execute unless score @s in.eid matches 0..32767 run function incendium:technical/entity_id/check
execute if entity @s[tag=in.ticking_entity] run function incendium:entity/mob/main
