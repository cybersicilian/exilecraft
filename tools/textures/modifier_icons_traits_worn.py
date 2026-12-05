"""Pixel maps for the Tinkers traits of armour, shields and food, and the mobs' faces of the disguises
(modifier_icons.py; same letters and rules as modifier_icons_art.py)."""
from modifier_icons_shapes import (BONE, BOOT, CROSS, DOWN, FLAME, HALF, HEART, HELM, LIFE, MOON, PLUS, SHIELD, SNOW, SWIRL, UP,
                                   WING, on)

WORN: dict[str, "str | tuple[str, dict[str, str]]"] = {
    # Protection: the shield, and what it answers.
    "airborn": on(SHIELD, (WING, 3, 3)),
    "consecrated": on(SHIELD, (CROSS, 3, 3)),
    "depth_protection": (on(SHIELD, (DOWN, 3, 3)), {"s": "deepslate", "g": "copper"}),
    "frostshield": (on(SHIELD, (SNOW, 2, 2)), {"q": "mineral_slurry", "s": "rainleaf_leaf"}),
    "nightmare_protection": (on(SHIELD, (MOON, 3, 3)), {"s": "ergot"}),
    "recurrent_protection": (on(SHIELD, (SWIRL, 2, 3)), {"s": "copper", "g": "quartz"}),
    "scorch_protection": (on(SHIELD, (FLAME, 3, 3)), {"s": "blackened_iron"}),
    "tempered_protection": (on(SHIELD, ("""
.....e
....eE
...eE.
w.eE..
.wE...
w.w...
""", 3, 3)), {"s": "cinderite"}),
    "vital_protection": on(SHIELD, (HALF, 3, 4)),
    "warded": (on(SHIELD, (LIFE, 3, 4)), {"s": "manasteel"}),
    "stalwart": (on(SHIELD, ("""
i......i
Ii....iI
.Ii..iI.
..Iiii..
...ii...
.giiiig.
..g..g..
""", 2, 2)), {"s": "blackened_iron"}),
    "piercing_guard": on(SHIELD, ("""
n..........n..
nnnnnnnnnnnnNn
n..........n..
""", -1, 4)),
    "fortified": (on(SHIELD, (PLUS, 3, 3)), {"s": "fur_tint", "g": "prometheum"}),
    "loyal": """
.zz......zz.
zzzz....zzzz
zZzzzzzzzzzz
zzzZZzzzzzzz
zz.zzzzzz.zz
.z.z#zz#z.z.
...zzzzzz...
...znnnnz...
...nn##nn...
....nnnn....
....xxxx....
...xxgxxx...
""",
    "forming": ("""
zzz......zzz
zZZz....zzzz
zZzzzzzzzzzz
zzzzzzzzzzzz
.zzZZzzzzzz.
..zZzzzzzz..
..zZzzzzzz..
..zzzzzzzz..
..zz.zz.zz..
..z..zz..z..
.....z......
..z......z..
""", {"z": "raw_clay"}),
    # Life.
    "dragonheart": (on("""
..xxx..xxx..
.xXXxxxxxxx.
xXx#xxx#xxxx
xx#x#x#x#xxx
xxxxxxxxxxxx
.x#xxx#xxxx.
..x#x#x#xx..
...xxxxxx...
....x#xx....
.....xx.....
"""), {"x": "energite"}),
    "gold_guard": on(HEART, (HELM, 3, 2)),
    "rebuff": (on(HEART, (UP, 3, 1)), {"g": "iron"}),
    "restore": (on(HEART, ("""
nnn....
.nNn...
..nNn..
...nNn.
....nnn
""", 2, 2)), {}),
    # Moving.
    "dragonfall": (on("""
mm........mm
mMmm....mmMm
mMMmm..mmMMm
.mMMm##mMMm.
.mmMmmmmMmm.
..mmm##mmm..
....m##m....
""", ("""
..s..
..s..
sssss
.sSs.
..s..
""", 4, 8)), {"m": "ergot", "s": "bone"}),
    "dreambound": on("""
....mmm.....
...mm.......
..mm........
..mm...g....
..mm..ggg...
..mmm.gGg...
...mmmm.....
............
...qqq.qq...
.qqqQqqqqqq.
qqQQqqqqqqqq
qqqqqqqqqqqq
"""),
    "entangled": (on(BOOT, ("""
ff.......
.fFf..f..
...fFfff.
..fFfff..
ffFf.....
""", 0, 4)), {"f": "ender"}),
    "entwined": ("""
.ff......ff.
.fFf....fFf.
..fFf..xXx..
...fFfxXx...
....fxXx....
....xXff....
...xXxfFf...
..xXx..fFf..
.xXx....fFf.
.xXf....xXx.
..fFf..xXx..
...fff.xx...
""", {"f": "ender", "x": "malachite"}),
    "rugged": on("""
.llllll....
.lLllll....
.lLllll....
.lLlllll...
.lLlllllll.
.lllllllll.
kkkkkkkkkkk
kk.kk.kk.kk
""", ("""
.n.....n.....
nnn.e.nnn.e..
nnneeennneEee
eeEEeeeeEEeee
""", -1, 9)),
    "skyfall": ("""
....uuuu....
..uuUUuuuu..
.uUUuuuuuuu.
uUUuuuuuuuuu
uuuuuuuuuuuu
u.u.u..u.u.u
.o..o..o..o.
..o.o..o.o..
...oo..oo...
....wwww....
....wWww....
....wwww....
""", {"u": "rainleaf"}),
    "turtles_grace": ("""
.....ff.....
....fFff....
....f##f....
.ff.zzzz.ff.
fFfzZZzzzfff
ff.zZ##zz.ff
...z#zz#z...
...zz##zz...
...zzzzzz...
.ffzzzzzzff.
.fff.zz.fff.
.ff..ff..ff.
""", {"z": "horn"}),
    "flamestance": ("""
...g..g..g..
....gggg....
.g.gGGgg.g..
...gGggg....
.g.gggggee..
....gg.eEe..
.......eEee.
.f.f..eEEee.
.f.f..eEEee.
.fff...eee..
tttTTttttttt
tTTtttttttTt
""", {"t": "sandstone", "g": "sunwort"}),
    # Fire and blasts.
    "fireborn": """
.....e......
....ee......
....eEe.....
.e..eEe..e..
.ee.eEEe.ee.
.eEeEEEeeEe.
eeEEEEEEEEee
eE##EEE##Eee
eE##EEE##Eee
eeEEEEEEEEee
.eeE####Eee.
..eeeeeeee..
""",
    "self_destructive": on("""
...ssssss...
..sSSssssss.
.sSSsssssss.
.sSssssssss.
.sssssssssss
.ss######sss
.ss#ssss#sss
.ss......sss
.ss......sss
""", ("""
.....e.
....eEe
....ee.
...o...
..oo...
""", 6, 0)),
    # Bodies and cures.
    "balm_of_sssss": ("""
....wwww....
...wWWwww...
..qqqqqqqq..
.qfFFffffff.
.qfk.kk.kfq.
.qffkxxkffq.
.qfk.kk.kfq.
.qfFffffffq.
.qffffffffq.
..qqqqqqqq..
""", {"f": "flickerroot"}),
    "boon_of_sssss": ("""
.gggggggggg.
..gggggggg..
..nnnnnnnn..
.nNk.kk.knn.
.nNkkxxkknn.
.nnk.kk.knn.
.nNnnnnnnnn.
.nnnnnnnnnn.
..nnnnnnnn..
..gggggggg..
.gggggggggg.
""", {"g": "brass"}),
    "chrysophilite": ("""
.....g......
....gGg.....
.....g......
..tttttttt..
.tTTTtttttt.
.tTggttttgt.
ttgGgtttgGgt
tttggttttgtt
ttgttttggttt
tttttgGgtttt
.ttgttggttt.
..tttttttt..
""", {}),
    "shell_gut": ("""
...zzzzzz...
..zZZzznnzz.
.zZznnzznnz.
.zZnnnzzzznz
zzznn##zzzzz
zZzznn##zznz
zzzzzznnzznz
.nzzzzzzzzz.
.nnzzzzzznz.
..nnqqzzzz..
...qqqq.....
....q.q.....
""", {"z": "tiger_fur", "q": "quartz"}),
    "shulker_box": ("""
.aaaaaaaaaa.
aAAAaaaaaaaa
aAaaaaaaaaaa
aaaaaaaaaaaa
aaa######aaa
####jjjj####
#jjjJJjjjjj#
aaa#jjjj#aaa
aAaa####aaaa
aaaaaaaaaaaa
.aaaaaaaaaa.
""", {"a": "strange_matter"}),
    "slow_bones": (on(BONE, (SNOW, 0, 0)), {"q": "froststeel"}),
    "strong_bones": on(BONE, ("""
.qqqq.
iqQqqi
iiiiii
iIiiii
.iIii.
.iiii.
""", 0, 0)),
    # Food.
    "savory": ("""
.........gg.
.......ggGGg
.....ggGGggg
...ggGGggggg
.ggGGggggggg
gggggggggggg
gGGgg##ggggg
gGg####gg#gg
gggg##gggggg
gg##gggg##gg
gggggggg##gg
gggggggggggg
""", {"g": "banana"}),
    "scrumptious": ("""
...wwwwww...
....qqqq....
..zzzzzzzz..
.zgGGgggggz.
zzgGgggggggz
zggGggggggg.
zgggggggggz.
zgg.ggg.ggz.
.zgzzgzzgz..
..zzzzgzz...
......gz....
......g.....
""", {"z": "fired_clay", "g": "topaz"}),
    "tasty": ("""
....zzzzz...
..zzZZZzzzz.
.zZZzzzzzzzz
.zZzzxxzzzzz
zzzzxXXxzzzz
zzzzxXxxzzzz
.zzzzxxzzzz.
..zzzzzzzz..
...zzzzz....
..nn........
nnNn........
nNn.........
.n..........
""", {"z": "cinderite", "x": "agar"}),
}

# The disguises: the mob's face.
FACES: dict[str, "str | tuple[str, dict[str, str]]"] = {
    "blaze_disguise": ("""
gggggggggg
gGGggggggg
gGgggggggg
gggggggggg
gg##gg##gg
gg##gg##gg
gggggggggg
ggg####ggg
gggggggggg
.gg.gg.gg.
""", {"g": "brass"}),
    "spider_disguise": ("""
kkkkkkkkkk
kKKkkkkkkk
kKxkkkkxkk
kkkkkkkkkk
kxxkkkkxxk
kxxkkkkxxk
kkkkkkkkkk
kkkkkkkkkk
.kkkkkkkk.
..nk..kn..
""", {"k": "cast_iron"}),
    "cave_spider_disguise": ("""
.kkkkkk.
kKKkkkkk
kxkkkkxk
kkkkkkkk
kxxkkxxk
kkkkkkkk
.kkkkkk.
..n..n..
..f..f..
..f..f..
""", {"k": "fuel", "f": "sulfuric_acid"}),
    "creeper_disguise": ("""
ffffffffff
fFFfffffff
fFffffffff
f###ff###f
f###ff###f
fff####fff
ff######ff
ff######ff
ff##ff##ff
ffffffffff
""", {"f": "malachite"}),
    "drowned_disguise": ("""
ffffffffff
fFFfffffff
fFffffffff
ffffffffff
fuufffuuff
fuufffuuff
ffffffffff
fff####fff
ff#ffff#ff
ffffffffff
""", {"f": "verdigris", "u": "resonance"}),
    "enderman_disguise": ("""
kkkkkkkkkk
kKKkkkkkkk
kKkkkkkkkk
kkkkkkkkkk
kkkkkkkkkk
jJjkkkkjJj
kkkkkkkkkk
kkkkkkkkkk
kkkkkkkkkk
kkkkkkkkkk
""", {"k": "carbon"}),
    "husk_disguise": ("""
zzzzzzzzzz
zZZzzzzzzz
zZzzzzzzzz
zzzzzzzzzz
z##zzzz##z
z##zzzz##z
zzzz##zzzz
zzz####zzz
zzzzzzzzzz
zz.zzzz.zz
""", {"z": "sandstone"}),
    "piglin_disguise": ("""
..zzzzzzzz..
zzzZZzzzzzzz
zZzZzzzzzzzz
zzzzzzzzzzzz
.zz##zz##zz.
..zzxxxxzz..
..zxXxxxxz..
..zx#xx#xz..
..nxxxxxxn..
..nzzzzzzn..
""", {"z": "agar", "x": "fired_clay"}),
    "piglin_brute_disguise": ("""
..ggzzzzzz..
zzgGggzzzzzz
zZzZzggzzzzz
zzzzzzzggzzz
.zz##zz##zz.
..zzxxxxzz..
..zxXxxxxz..
..zx#xx#xz..
.nnxxxxxxnn.
.nzzzzzzzzn.
""", {"z": "agar", "x": "fired_clay", "g": "blackened_iron"}),
    "zombified_piglin_disguise": ("""
..zzzzzffn..
zzzZZzzfffnn
zZzZzzzzffnf
zzzzzzzzzfff
.zz##zz#nff.
..zzxxxxnn..
..zxXxxxxf..
..zx#xx#xf..
..nxxxxxxn..
..nzzzzffn..
""", {"z": "agar", "x": "fired_clay", "f": "sulfuric_acid"}),
    "skeleton_disguise": """
nnnnnnnnnn
nNNnnnnnnn
nNnnnnnnnn
nnnnnnnnnn
n##nnnn##n
n##nnnn##n
nnnn##nnnn
nnnnnnnnnn
n########n
nnnnnnnnnn
""",
    "stray_disguise": ("""
kkkkkkkkkk
kKKkkkkkkk
kknnnnnnkk
knNnnnnnnk
kn##nn##nk
kn##nn##nk
knnn##nnnk
knnnnnnnnk
kn######nk
kknnnnnnkk
""", {"n": "mineral_slurry", "k": "rainleaf_leaf"}),
    "wither_skeleton_disguise": ("""
kkkkkkkkkk
kKKkkkkkkk
kKkkkkkkkk
kkkkkkkkkk
###kkkk###
k##kkkk##k
kk#k##k#kk
kkkkkkkkkk
kn#n#n#n#k
.k#k#k#k#.
.kkkkkkkk.
""", {"k": "duratium"}),
    "zombie_disguise": ("""
ffffffffff
fFFfffffff
fFffffffff
ffffffffff
f##ffff##f
f##ffff##f
ffff##ffff
ffffffffff
fff####fff
ffffffffff
""", {"f": "foliage"}),
}
