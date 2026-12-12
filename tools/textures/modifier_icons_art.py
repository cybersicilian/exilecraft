"""Pixel maps for exile_tinkers' modifier icons (drawn by modifier_icons.py). One letter per material, at most 14x14
so the outline fits; `.` is clear. A lower-case letter is shaded by the light, an upper-case one is that material's
highlight, `#` is ink. An entry is its art, or (art, {letter: ramp}) where a letter means another ramp here."""

Art = str
Icon = "Art | tuple[Art, dict[str, str]]"

LETTERS = {  # letter -> palette.json ramp
    "a": "fluxite", "b": "bellbronze", "c": "copper", "d": "diamond", "e": "ember", "f": "foliage", "g": "gold",
    "h": "tiger_fur", "i": "iron", "j": "glimmer", "k": "blackened_iron", "l": "leather", "m": "silver", "n": "bone",
    "o": "rope", "q": "quartz", "r": "resonance", "s": "steel", "t": "stone", "u": "sapphire", "v": "ergot",
    "w": "wood", "x": "garnet", "y": "forgotten_metal", "z": "fired_clay",
}

INGOT = """
..iiiiiiii..
.iIIIIIIiii.
.iiiiiiiiii.
iiiiiiiiiiii
iiiiiiiiiiii
"""

GEM = """
..dddddd..
.dDDddddd.
dDDddddddd
dddddddddd
.dddddddd.
..dddddd..
...dddd...
....dd....
"""

ICONS: dict[str, "Icon"] = {
    # The forge's grades: the ingot, and a star for each upgrade over rough.
    "quality_rough": """
...ii...ii..
..iIIi.iIii.
.iIi##iiiii.
.iiii#iii#i.
ii#iiiii##ii
iiiii##iiiii
.iii.iii.ii.
""",
    "quality_fine": """
.....g......
....gGg.....
.....g......
............
""" + INGOT.lstrip("\n"),
    "quality_superior": """
...g....g...
..gGg..gGg..
...g....g...
............
""" + INGOT.lstrip("\n"),
    "quality_masterwork": ("""
.g....g....g
gGg..gGg..gGg
.g....g....g
............
""" + INGOT.lstrip("\n"), {"i": "electrum", "g": "brass"}),
    # The temper colours, each on what that temper is like: bent, keen, balanced, springy.
    "temper_soft": """
..iiii......
.iIIIiii....
.iIiiiiii...
.iiii.iiii..
.......iiii.
........iii.
........iIi.
........iii.
.........ii.
.........i..
""",
    "temper_straw": ("""
...........i
..........iI
.q.......iIi
qQq.....iIi.
.q.....iIi..
......iIi...
.....iIi....
....iIi..q..
...iii..qQq.
..ww.....q..
.ww.........
ww..........
""", {"i": "banana"}),
    "temper_bronze": ("""
..iiiiiiii..
..iIIIIIii..
..iiiiiiii..
..iiiiiiii..
.....ww.....
.....ww.....
.....ww.....
.....ww.....
.....ww.....
""", {"i": "bellbronze"}),
    "temper_blue": ("""
iiiiiiii
......iI
..iiiii.
Iii.....
..iiiii.
......iI
..iiiii.
Iii.....
..iiiii.
......iI
iiiiiiii
""", {"i": "sapphire"}),
    # Apotheosis rarities: the gem, and a pip for each step up.
    "rarity_uncommon": (GEM + "..........\n..........\n....g.....\n", {"d": "malachite", "g": "brass"}),
    "rarity_rare": (GEM + "..........\n..........\n...g..g...\n", {"d": "sapphire", "g": "brass"}),
    "rarity_epic": (GEM + "..........\n..........\n.g..g..g..\n", {"d": "fluxite", "g": "brass"}),
    "rarity_mythic": (GEM + "..........\n..........\ng..g..g..g\n", {"d": "prometheum", "g": "brass"}),
    # How the head sits, and how the trim was struck in.
    "fit_askew": """
........sss.
.....sssSSs.
..sssSSssss.
.sSSssssss..
.ssssssww...
.sss...ww...
......ww....
......ww....
.....ww.....
.....ww.....
....ww......
""",
    "fit_loose": """
..ssssssss..
..sSSSSSSs..
..ssssssss..
..sss..sss..
............
.....ww.....
....wwww....
.....ww.....
.....ww.....
.....ww.....
""",
    "inlay_askew": """
kkkkkkkkkkkk
kkkkkkkkgkkk
kkggkkgggggk
kkgGggkkkkgk
kgkkkkkkkkgk
kggkkkkkkggk
kkgkkkkkkgkk
kkgkkkkkkggk
kggkkggkkkgk
kgGgggkgGggk
kkkkkkkkgkkk
kkkkkkkkkkkk
""",
    "inlay_loose": """
kkkkkkkkkkkk
kkkkkkkkkkkk
kkgGkkkgGgkk
kkgkkkkkkgkk
kkgkkkkkkkkk
kkkkkkkkkkkk
kkkkkkkkkgkk
kkgkkkkkkgkk
kkgkkkkkkgkk
kkgGgkkggGkk
kkkkkkkkkkkk
kkkkkkkkkkkk
""",
    # Weapons' verbs.
    "smash": """
.....ww.....
.....ww.....
..ssssssss..
..sSSSSSSs..
..ssssssss..
..ssssssss..
............
t..........t
.t........t.
tttt#..#tttt
tTTtt##ttTTt
tttttttttttt
""",
    "thunderstrike": ("""
...mmmmmm...
.mmMMMmmmmm.
mmMMmmmmmmmm
.mmmmmmmmmm.
.....ggg....
....ggg.....
...gGggg....
.....ggg....
....gg......
....g.......
""", {"g": "banana"}),
    "shatter": ("""
....dd......
...dDd......
...dDdd..d..
..dDdd..dd..
..dDd..dDdd.
..ddd.dDddd.
...d..dDddd.
...dd.ddddd.
.d..d..ddd..
.dd....ddd..
.d..dd..d...
""", {"d": "froststeel"}),
    "withering": """
..kkkkkkkk..
.kKKkkkkkkk.
.kKkkkkkkkk.
.k##kkkk##k.
.k##kkkk##k.
.kkkk##kkkk.
..kkkkkkkk..
...kqkqkqk..
...kkkkkkk..
..v..v...v..
..v......v..
""",
    "denting": """
ss......ss
sSs....sss
sSssssssss
sSssssssss
.sskkssss.
.skkkksss.
.sskkssss.
.sSssskss.
.sSsskkks.
.ssssskss.
..ssssss..
""",
    "wrecking": """
........zzzz
........zzzz
....z.z..zzz
.kkkk...zzzz
kKKkkk.z.zzz
kKkkkkk...zz
kkkkkkk..zzz
kkkkkk.z.zzz
.kkkk...zzzz
....z.z..zzz
........zzzz
........zzzz
""",
    "displace": """
........y...
vv......yy..
vVyyyyyyyyy.
vv......yy..
........y...
............
...y........
..yy......vv
.yyyyyyyyyVv
..yy......vv
...y........
""",
    "marking": """
.....xx.....
...xxxxxx...
..xx.xx.xx..
.xx..xx..xx.
.x........x.
xxxx.xx.xxxx
xxxx.xx.xxxx
.x........x.
.xx..xx..xx.
..xx.xx.xx..
...xxxxxx...
.....xx.....
""",
    "serrated": """
ss..........
sSss........
.sSSss......
..sSSSss....
.s.sSSSSss..
...ssSSSSsss
..s..ssSSSSs
....s..sssss
..x....s....
.xXx........
.xxx........
..x.........
""",
    "rotbane": """
..........ss
..ff.....sSs
.fFFf...sSs.
fF##ff.sSs..
fffffffSs...
f##ff#sSs...
.ffffsSs....
..ffbSs.....
...bbs......
..wb.b......
.ww.........
""",
    "slagcutter": """
.........ss.
........sSs.
.......sSs..
......sSs...
.....sSs....
zzzzeSszzzzz
zZzzeezzZzzz
zzzz.zzzzzzz
zz.zz.zz.zzz
zZzzz.zzzZzz
zzzz.zzzzzzz
""",
    "ritual_edge": ("""
........sss.
......ssSSs.
.....sSSss..
....sSSs....
....sSs.....
....sSs.....
...bssb.....
..wbbb..e...
.ww.....e...
ww.....eEe..
w......eee..
""", {"e": "hide_glue"}),
    "tide_lunge": """
..........ss
.........sSs
........sSs.
.uu....sSs..
uUuu..sSs...
u..uusSs.uu.
....ubs.uUuu
.uu.bb.uu..u
uUuuw.uu....
u..uuuu.....
""",
    "uplift": """
...tttttt...
...tTTttt...
...tTtttt...
...tttttt...
............
.....aa.....
....aAAa....
...aa..aa...
............
.....aa.....
....aAAa....
...aa..aa...
""",
    # Moonhorn's Unmoored (#2290): the ringed horn strikes up at a stone with nothing under it.
    "unmoored": ("""
..........tt
.........tTt
..........t.
......n.....
.....nN.....
....unn.....
...nNnu.....
..nnnn......
.unnnu......
.nnnn.......
nnnu........
.nn.........
""", {"n": "moonhorn", "u": "ender"}),
    "tolling": """
.....bb.....
....bBbb....
...bBBbbb...
g..bBbbbb..g
.g.bBbbbb.g.
g..bBbbbb..g
..bbbbbbbb..
.bBBbbbbbbb.
.....kk.....
.....kk.....
""",
    "terra_beam": ("""
....ffff....
......fFff..
.......fFff.
ss......fFf.
sSs.....fFff
.sSs.....fFf
..sSs....fFf
...sSs..fFff
....sSb.fFf.
.....bbfFff.
....b.wFff..
.....ffw....
""", {"f": "terrasteel"}),
    "pixie_kin": """
jj......jj
jJjj..jjJj
jJJjjjjJJj
.jJjnnjJj.
..jjnnjj..
....xx....
..jjxxjj..
.jJjxxjJj.
.jjj..jjj.
""",
    # Bows, arrows, slings and guns.
    "broadhead": """
.......aaaaa
......aaAAAa
.......aAAaa
.......aAaaa
......waaa.a
.....ww.a...
....ww......
q..ww.......
qqww........
.qq.........
..qq........
""",
    "burrowing": """
tttttttt....
tTTttttt....
tTtttttt.s..
tttttttt.ss.
t#######.sSs
qwwwwwwwwsSS
t#######.sSs
tttttttt.ss.
ttttTTtt.s..
tTtttttt....
tttttttt....
""",
    "slinging": """
o..........o
.o........o.
.o........o.
..o......o..
..o......o..
...o.tt.o...
...otTTto...
...ltTttl...
...lttttl...
...lLlll....
....llll....
""",
    "thornshot": """
........xxxx
........xXXx
.......fxXxx
..f...ffxxxx
...f.ff.....
....ff.ff...
f..fff...f..
.ffff.......
..ff........
.ff.f.......
ff..........
""",
    "bandolier": """
ll..........
lLl.gg......
.lLlgGg.....
..lLlggg....
...lLl.gg...
....lLlgGg..
.....lLlggg.
......lLl.gg
.......lLlgGg
........lLlggg
.........lLl.
..........ll.
""",
    "opening_shot": ("""
e..ggggg....
.e.gGGGgcc..
eeegGgggcCcc
.e.gggggcccc
eeegggggcCcc
.e.gggggcc..
e..ggggg....
""", {"g": "brass"}),
    # Armour and the body.
    "aegis": """
.......s....
......sSs...
.....ssSss..
.......w....
gggggggw....
gGGgqqgw....
gGgqqqqww...
gGgqQqqggww.
ggggqqgg..ww
.gggqqg....n
.gggggg...nn
..gggg......
...gg.......
""",
    "sonic_ward": """
r...ssssssss
.r..sSSsssss
.rr.sSssrsss
..r.sSsrrrss
..r.ssssrsss
..r.ssssrsss
.rr.ssssssss
.r...ssssss.
r.....ssss..
.......ss...
""",
    "hushed": """
...nnnnnn...
..nNNnnnnn..
.nNn....nnn.
.nNn.nn..nn.
.nn..nnn.nnx
.nn..n..nxx.
..nn...nxx..
...nn.nxx...
...nnnxx....
....nxx.....
....xx......
...xx.......
""",
    "shrouded": """
....vvvv....
..vvVVvvvv..
..vV####vv..
.vv######vv.
.vv#q##q#vv.
.vv######vv.
..vv####vv..
.vvvv##vvvv.
vvVvvvvvvvvv
vVvvvvvvvvvv
vvvvvvvvvvvv
""",
    "veiled": """
..vvvvvvvv..
.vVVvvvvvvv.
vVvvvvvvvvvv
qvvvvvvvvvvq
.qqqu##uqqq.
..qqquuqqq..
....qqqq....
..v...v...v.
.v...v...v..
""",
    "abyssal_sight": """
...qqqqqq...
.qqqqqqqqqq.
qqqqyyyyqqqq
qqqyY##yyqqq
qqqyy##yyqqq
qqqqyyyyqqqq
.qqqqqqqqqq.
...qqqqqq...
............
.uu..uu..uu.
uUuuuUuuuUuu
""",
    "echolocation": """
....y.......
n....y...y..
nnn...y...y.
nNnn..y...y.
nNnnn.y...y.
nNnnn.y...y.
nNnn..y...y.
nnn...y...y.
n....y...y..
....y.......
""",
    "fur_lined": """
...hhhhh....
..hHHhhhh...
..hHhhhhh...
..hhhhhhh.hh
..hhhhhhhhhh
..hhhhhhhhh.
..hhhhhhhh..
...hhhhhh...
..qqqqqqqq..
.qQQqqQqqqq.
..qqqqqqqq..
""",
    "lead_lined": """
....kkkk....
...kk..kk...
...k....k...
..kkkkkkkk..
.kKKkkkkkkk.
.kKkkrrkkkk.
kkKkrRRrkkkk
kkkkrRRrkkkk
kkkkkrrkkkkk
kkkkkkkkkkkk
""",
    "moonwoven": """
....mmmm....
..mmMMm.....
.mMMm.......
.mMm....j...
mMMm...jJj..
mMm.....j...
mMMm........
.mMm......m.
.mMMmm..mmm.
..mmMMmmmm..
....mmmm....
""",
    # Tools, and what keeps them.
    "cling": """
....ssss....
..ssSSSSss..
.sSSs..sSs..
.sSs...sSs..
.ss....sSs..
tsttt..sSs..
tTTtt..sSs..
tTttt.oooo..
ttttt.oOOo..
tTttt..oo...
ttttt..oo...
""",
    "hardbite": """
.sssss......
sSSSSSss....
....ssSSs...
.....wwsSs..
....ww.sSs..
...ww...sSs.
..ww.vvvvSsv
.ww..vVVv#v#
ww...vVvv##v
w....vvvv#vv
.....vvvvvvv
""",
    "homeground": """
....tttt....
..ttTTtttt..
.tTTttttttt.
ttt######ttt
tt###ff###tt
tt###ff###tt
tt#ffFFff#tt
tt##ffff##tt
tt###ff###tt
tttttttttttt
""",
    "kindling": """
.....e......
....ee..e...
....eEe.e...
...eEEeee...
...eEEEee...
...eeEEEe...
.ww.eeee.ww.
..wwwwwwww..
.wWWwwwWWww.
ww........ww
""",
    "lightning_rod": ("""
.....cc....g
....cCCc..gg
.....cc..gg.
.....cc.gggg
.....cc...gg
.....cc..gg.
.....cc..g..
.....cc.....
...cccccc...
..cCCccccc..
""", {"g": "banana"}),
    "manaborne": """
.....rr.....
.....rr.....
....rrrr....
...rRRrrr...
...rRrrrr...
...rrrrrr...
....rrrr....
............
..ssssssss..
.sSSSSSSsss.
ssssssssssss
ssssssssssss
""",
    "retwined": """
...oooooo...
..oOOooooo..
.ooo....ooo.
.oo..oo..oo.
.oO.oOOo.oo.
.oo.oooo.oo.
.ooo....ooo.
..oOOooooo..
...oooooooo.
.........ooo
..........oo
""",
    "shrink_tight": """
..........ww
.........ww.
........ll..
.......lLll.
.u....llll..
.u....lLl...
uuu..llll...
uUu.llLl....
uuu.llll....
.u..ll......
..ww........
.ww.........
""",
    "weatherproof": """
.u....u....u
.u....u....u
............
....bbbb....
..bbBBbbbb..
.bBBbbbbbbb.
bbBbbbbbbbbb
b.bb.ww.bb.b
.....ww.....
.....ww.....
""",
    "call": """
...........b
..........bb
n.......bbBb
bbbbbbbbbBBb
bBBBBBBBBBBb
nbbbbbbbbbBb
...b...b.bbb
...bb.bb..bb
....bbb....b
""",
    "song": ("""
....gggggggg
....gGGggggg
....g......g
....g......g
....g......g
....g......g
....g......g
..ggg....ggg
.gGgg...gGgg
.gggg...gggg
..gg.....gg.
""", {"g": "brass"}),
    "socket": """
...ssssss...
..sSSsssss..
.sSsddddsss.
.sSdDDdddss.
.ssdDddddss.
.ssddddddss.
.ssddddddss.
.sssddddsss.
..ssssssss..
...ssssss...
""",
    # Piping (#2659): the Thrummother's queen's pipe, a reed flute whose note stills the hive.
    "piping": """
..........ww
.........wWw
........w#w.
.......wWw..
......w#w...
.....wWw....
....w#w.....
...wWw......
..w#w.......
.wWw........
www.........
""",
    # Schiller Sight: larvikite stone visor framing a glowing cyan schiller eye for deep cave vision.
    "schiller_sight": ("""
...llllllll...
..lLLlllllll..
.llllssssllll.
llllsSSSSsllll
llllsS##Ssllll
.llllssssllll.
..llll..llll..
""", {"l": "larvikite", "s": "schiller"}),
    # Gorgon's Glare: gilded marble eye with a vertical emerald serpent pupil and radiating stone serpents.
    "gorgons_glare": ("""
..f........f..
.fFf.gggg.fFf.
..f.gmMMmg.f..
...gmb#Bbmg...
...gmb#Bbmg...
...gmb#Bbmg...
..f.gmmmmg.f..
.fFf.gggg.fFf.
..f........f..
""", {"m": "marble", "b": "beryl", "f": "malachite"}),
    # Phalanx Cast: bronze hoplite javelin point driving straight through a gilded marble shield rim.
    "phalanx_cast": ("""
..........bb
.........bBb
....ggg.bBb.
...gmmmgBb..
..gm#bbBb...
..gmbBBbmg..
..gmbBb.mg..
...wWw.gmg..
..wWw.ggg...
.wWw........
www.........
""", {"b": "bronze", "m": "marble"}),
}
