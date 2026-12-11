# The Selenarch falls (Act 9's boss) (extra, act 9)
function exile_stage:act/9
exile flag set boss/sapper_leviathan
exile flag set boss/crane_foreman
exile flag set boss/iron_harrier
execute in rocketnautics:moon run tp @s ~ 200 ~
effect give @s minecraft:slow_falling 60
exile boss selenarch trial
