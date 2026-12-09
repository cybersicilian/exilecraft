# From incendium:clocks/main (Exilecraft override, #2257). @s: an entity in #incendium:other, at @s.
execute if entity @s[tag=!in.checked] run function incendium:entity/other/init
execute if entity @s[tag=in.ticking_entity] run function incendium:entity/other/main
