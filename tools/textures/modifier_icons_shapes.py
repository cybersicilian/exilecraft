"""Shapes the trait icons share (modifier_icons_traits*.py): a thing drawn large, and the small marks set on it, so a
shield always means protection, an arrow a projectile, a pick mining and a sword a blow."""


def on(base: str, *marks: "tuple[str, int, int]") -> str:
    """The base with each mark painted at (x, y) and a pixel of the base cleared round it, so its outline shows."""
    grid = {(x, y): ch for y, row in enumerate(base.strip("\n").split("\n")) for x, ch in enumerate(row) if ch != "."}
    for art, dx, dy in marks:
        mark = {(x + dx, y + dy): ch for y, row in enumerate(art.strip("\n").split("\n"))
                for x, ch in enumerate(row) if ch != "."}
        for x, y in mark:
            for p in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
                grid.pop(p, None)
        grid |= mark
    left, top = min(x for x, _ in grid), min(y for _, y in grid)
    w, h = max(x for x, _ in grid), max(y for _, y in grid)
    return "\n".join("".join(grid.get((x, y), ".") for x in range(left, w + 1)) for y in range(top, h + 1))


SHIELD = """
ssssssssssss
sSSSSSSSSSss
sSssssssssss
sSssssssssss
sSssssssssss
sSssssssssss
sSssssssssss
sSssssssssss
.sssssssssss
.ssssssssss.
..ssssssss..
...ssssss...
.....ss.....
"""

ARROW = """
........ssss
.......sSSSs
........SSSs
........wSSs
.......ww.ss
......ww....
.....ww.....
....ww......
n..ww.......
nnww........
.nnn........
nnnnn.......
..nn........
"""

SWORD = """
..........ss
.........sSs
........sSs.
.......sSs..
......sSs...
.....sSs....
b...sSs.....
bb.sSs......
.bbss.......
..bb........
.wwbb.......
ww..bb......
"""

PICK = """
..ssssss....
.sSSSSSSss..
..sss.ssSSs.
......wwsSss
.....ww..sSs
....ww...sSs
...ww....sSs
..ww......s.
.ww.........
ww..........
"""

BOOT = """
.llllll....
.lLllll....
.lLllll....
.nnnnnn....
.lLllll....
.lLllll....
.lLlllll...
.lLlllllll.
.lllllllll.
kkkkkkkkkkk
kkkkkkkkkkk
"""

SLIME = """
.....f......
....ff......
....fff.....
...fFfff....
..fFFffff...
.fFFfffffff.
.fFfffffffff
ffffffffffff
ffffffffffff
ffffffffffff
.ffffffffff.
..ffffffff..
"""

PEARL = """
...yyyyy...
.yyYYYyyyy.
.yYYyyyyyy.
yYYyyyyyyyy
yYyyyyyyyyy
yyyyyyyyyyy
yyyyyyyyyyy
.yyyyyyyyy.
.yyyyyyyyy.
...yyyyy...
"""

BONE = """
.........nn.
........nNnn
........nnNn
.......nNnn.
......nNn...
.....nNn....
....nNn.....
...nNn......
.nnNn.......
nNnn........
nnNn........
.nn.........
"""

HEART = """
..xxx..xxx..
.xXXxxxxxxx.
xXXxxxxxxxxx
xXxxxxxxxxxx
xxxxxxxxxxxx
.xxxxxxxxxx.
..xxxxxxxx..
...xxxxxx...
....xxxx....
.....xx.....
"""

BOTTLE = """
....ww....
...mmmm...
....mm....
....mm....
..mmmmmm..
.mffffffm.
.mfFFfffm.
.mfFffffm.
.mffffffm.
..mmmmmm..
"""

# The small marks.
FLAME = """
..e..
.ee..
.eEe.
eEEee
eEEee
.eee.
"""
SNOW = """
...q...
.q.q.q.
..qqq..
qqqQqqq
..qqq..
.q.q.q.
...q...
"""
MOON = """
.mmm.
mm...
mm...
mm...
mm..m
.mmm.
"""
LIFE = """
xx.xx
xXxxx
xxxxx
.xxx.
..x..
"""
HALF = """
xx.kk
xXxkk
xxxkk
.xxk.
..x..
"""
DOWN = """
GG..GG
.GGGG.
..GG..
GG..GG
.GGGG.
..GG..
"""
UP = """
..gg..
.gggg.
gggggg
..gg..
..gg..
..gg..
"""
SWIRL = """
..ggg.g
.gg.ggg
gg..ggg
g......
gg...gg
.gg.gg.
..ggg..
"""
CROSS = """
..g..
..g..
ggGgg
..g..
..g..
..g..
"""
CLOUD = """
...qq..
.qqQqq.
qqQqqqq
qqqqqqq
qqqqqqq
"""
BOLT = """
...gg
..gg.
.gggg
..gg.
.gg..
.g...
"""
SKULL = """
.nnn.
nnnnn
n#n#n
nnnnn
.n#n.
"""
WING = """
q.....
qq..q.
qQqqq.
.qQqqq
..qqq.
...q..
"""
LEAF = """
....ff
..fffF
.ffFff
.fFff.
.fff..
f.....
"""
DROP = """
..u..
.uuu.
.uUu.
uUuuu
uuuuu
.uuu.
"""
SPARK = """
..q..
..q..
qqQqq
..q..
..q..
"""
CHEVRONS = """
G..G..
GG.GG.
.GG.GG
GG.GG.
G..G..
"""
PLUS = """
..gg..
..gg..
gggggg
gggggg
..gg..
..gg..
"""
RIGHT = """
...g..
...gg.
gggggg
gggggg
...gg.
...g..
"""
WINGS = """
m.....m
mm...mm
mMm.mMm
mmmmmmm
.m.m.m.
"""
HELM = """
.gggg.
gGgggg
gGgggg
g####g
gg##gg
.g##g.
"""
