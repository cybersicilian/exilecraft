"""Original Ritual Cairn sprites. Run with --check to compare the packaged pixels.

One texel per GUI unit for the book and index. The facing page uses the same
16-pixel woodcuts at exactly triple size. No flattened labels or interaction states.
"""
import sys
from pathlib import Path
from random import Random

from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/plinth"


def folio():
    page = Image.new("RGBA", (320, 236))
    pen = ImageDraw.Draw(page)
    rng = Random(3712)

    def box(l, t, r, b, color, cut=0):
        pen.rectangle((l, t+cut, r, b-cut), "#"+color)
        for i in range(cut):
            for y in (t+i, b-i):
                pen.line((l+cut-i, y, r-cut+i, y), "#"+color)

    def dot(x, y, color):
        pen.point((x, y), "#"+color)

    def gem(x, y, n, colors):
        for i, col in enumerate(colors):
            radius = n-i
            for dy in range(-radius, radius+1):
                w = radius-abs(dy)
                box(x-w, y+dy, x+w, y+dy, col)

    dark, bronze, gold, gleam = '281824', '945125', 'df9c41', 'ffed9e'
    ruby = (dark, gold, '6a142b', 'd53036', 'ffb377')
    # A double board with gold tooling, a rounded back and a split ribbon.
    for inset, col in enumerate([dark, dark, '511527', '902639', 'b84240', '69182a', '741b2a', 'bb5a37', '41132a']):
        box(2+inset, 5+inset, 317-inset, 218-inset, col, 5-inset//2)
    for x in (5, 306):
        for y in range(35, 190, 5):
            box(x+2, y, x+2, y+2, 'df844e')
            dot(x+3, y+2, '481628')
    for x, col in enumerate([dark,'742031','b34337','c3573b','8e2831','6e1e2a','541429','481226']):
        box(152+x, 3, 152+x, 221, col)
        box(167-x, 3, 167-x, 221, col)
    for y in (4, 215):
        for i, col in enumerate([dark, bronze, gleam, gold, 'c07930', dark]):
            box(151, y+i, 168, y+i, col)
    # Build both page profiles from the fore edge to the binding.
    for right in (False, True):
        def at(x):
            return 319-x if right else x

        def strip(x, t, b, col):
            box(at(x), t, at(x), b, col)

        for x in range(11, 160):
            edge = min(x-11, 159-x)
            t = 10+sum(edge < n for n in (3, 9, 16, 28, 48, 65))
            b = 205+sum(edge < n for n in (3, 8, 16, 29))
            strip(x, t+2, b+4, dark)
            for i, col in enumerate(['78432d','d79f59','955735','fedb91','b57c49','f6cf88','915031','ffdf9d']):
                strip(x, t+3-i//3, b+2-i, col)
            if x < 15:
                continue
            margin = min(x-15, 159-x)
            paper = ['533126','a9693b','dfa960','f1c879','ffe59d','f4d68a','f9de9d','ffe5a7']
            ink = ['261728','785038','262034','161528','22203a','202039','1d1c34','1b1a30']
            strip(x, t, b-6, (ink if right else paper)[min(margin, 7)])
            for dy, col in enumerate(['957047','423047','242138'] if right else ['9a5930','fff4be','ffedb3']):
                if margin > 2:
                    dot(at(x), t+dy, col)
                    dot(at(x), b-6-dy, 'ad703c' if not right and not dy else col)
            for _ in range(4):
                y = rng.randrange(t+4, b-9)
                if margin < 6:
                    continue
                tone = rng.choice(('211f36','27233e') if right else ('f9db94','ffeab0'))
                box(at(x), y, at(x)+rng.randrange(3), y, tone)
        # Inlaid corner pieces and a little gold leaf along the gutters.
        for bottom in (False, True):
            def point(x, y, col):
                dot(at(x), 223-y if bottom else y, col)
            for y in range(5, 30):
                for x in range(2, 27):
                    slope = x+y
                    if slope < 12 or slope > 32 or (x>11 and y>14):
                        continue
                    line = min(x-2, y-5, 32-slope, max(11-x, 14-y))
                    point(x, y, [dark, gleam, gold, bronze, 'cf7c30'][min(line, 4)])
            gem(at(9), 211 if bottom else 12, 4, ruby)
            point(8, 11, 'fff4c3')
            for i in range(19):
                point(20+i, 21, '967044' if right else 'be8245')
                point(20, 21+i, '967044' if right else 'be8245')
            for i in range(6):
                point(21+i, 28-i, 'b18952' if right else 'ac6238')
                point(25+i, 21, 'efc875' if right else '964733')
            gem(at(23), 199 if bottom else 24, 2, (bronze, gold, gleam))
        for y in range(43, 183):
            dot(at(20), y, '534053' if right else 'eab971')
    for x in range(154, 166):
        dist = min(x-154, 165-x)
        stripcolor = [dark,'9e3434','e35842','932436','a52933','ab2835'][dist]
        box(x, 16, x, 234-dist, stripcolor)
        dot(x, 234-dist, dark)
    for y in (26, 105, 211):
        gem(160, y, 5, (dark, bronze, gleam, gold, '872233', 'fa7963'))
    for y in (44, 81, 133, 170):
        for i, col in enumerate((dark, bronze, gleam, gold, bronze, dark)):
            box(152, y+i, 167, y+i, col)
    # Initials, engraved stems and constellations outside the readable column.
    for x in (45, 131):
        gem(x, 30, 3, ('b8743e','92392b','de8142','fff0a6'))
    # Stippled quill dividers between the three leaves at the foot of the index.
    for x in (61, 102):
        gem(x, 183, 1, ('b37342','8f422d'))
    for x in range(44, 133):
        dot(x, 38, 'cc8a49')
    for x, y in ((183,46),(277,58),(186,81),(283,91),(177,67),(265,42),(197,39)):
        col = rng.choice(('67556a','a97849','a2886c'))
        box(x-1,y,x+1,y,col)
        box(x,y-2,x,y+2,col)
        dot(x,y,gleam)
    for x, y in ((182,56),(271,48),(179,89),(281,76),(190,94),(274,87),(281,41),(194,70),(275,99)):
        dot(x, y, 'cfad77')
    return page


# Each row runs left to right. Lowercase marks are shade, uppercase are lit.
# Transparent paper is '.', black keylines are added on the four exposed sides.
PALETTE = dict(zip("kdsSwWaAYyogGLlRrPHpVvuUtTbcCBnNfFX", """
211827 44364c 776676 b49a92 d8cbc0 fff5d9 844227 ce7437 ffd966 ffa635 e94428
286044 4e9944 9ada52 dff486 c62640 811935 ff83a0 ffdfbf f44d6f b49afa 664ba0
394386 748de3 248b9c 55e1cd 1c587e 40b2df a6efff 6892ac 345160 83a497 784431
b7794c ffffff""".split()))

CUTS = {
    "storm_sight": """
........YY.. y......YY... ....Y.YY..c. .c...YYY.... ...bCCCCCb.. ..CWWukkWWC.
.CWWUcYWkWWC bWSkYYYckSWb .bWCkkkuCCb. ...bYYCCb... ...YY.....c. ..YY....Y... .Y..........""",
    "featherfall": """
.........CCC ..Y....CCWWC ......CWWWCb .....CWWWcb. ....CW.Wcb.. ...CWWCcbcc.
..CWWCccb... .CWWCccbb... .CWCcbb..... .WCb..Y..... .Yb......... Y......c....""",
    "windstep": """
........YYY. .......YSAA. WW....YSAaa. .CWWW.AAaaa. ..CCWWSaasa. .W.CCYSASa..
..WWCYySaa.. ...CCYSAaa.. ...YYSAASA.. ..YSAaaaSa.. .YASaaaaaa.. .aaaaa..aa..""",
    "wolf_call": """
......cCCC... ....cCWW..... ...cCW....SS. .WWcC...WSsS. .WwSWwwwWSsS. .WsSwWWwwwSS.
..WWwWWwwSs.. .WWksWSkswS.. .WCTkWSTkSS.. .SwWWkkwWwS.. ..sWWkkwWS... ...SrRRrs.... .....Y.......""",
    "sunbreak": """
......Y...... ..y...Y...y.. ...Y.....Y... .....YYY..... ....YWWYy.... ...YWWYYyy...
YY.YWYYYyy.YY ...YYYyyyo... ....yyyyo.... ...bCooobCCC. .bCWWCCCWWWCb bCCCCcccccbbb""",
    "rime_bind": """
......C...... .C..C.C.C..C. ..C..CWC..C.. .CCC..W..CCC. ....C.W.C.... .C...CcC...C.
CCWWWCXCWWWCC .c...CcC...c. ....c.W.c.... .ccc..W..ccc. ..c..cWc..c.. .C..c.C.c..C. ......c......""",
    "tide_lung": """
.........CC. ...CCC..C..C ..CXXWC..CC. .cCWWcC..... .cWcbC..T...
...bb..TTT.. .T....TWTtt. .TT..TWTTtt. ..TTTWTTttb. c..TTTTttb.. cc....bb..c. .CCccccccc..""",
    "bloom": """
.....pp...... ....pPPPp.... .pPppPHPppPp. .PHPPRPRPHPp. .pPPRYYRPPpR. ..RRRYYRRRR..
...pPpRpPp... ...pppGppp.L. LG...LG..LLL. LLLG.LG.LLGg. .GLLGLGggg... ...ggGg...... ......g......""",
    "rain_song": """
.....WWW.... ....WCCCW... ..CCWCCcCb.. .CWWCCccbbb. CWWCCCccbbbc
CCccccbbbbbb .bbbbbbbbbb. ...C...C..C. ..Cc..Cc.Cc. .cb..cb..b.. ....c..c.... ...b..b.....""",
    "soul_stitch": """
..T...T....CW .TT..T....CWc .tTTtt...CWcb .TWWWT..CWcb. TWkWkWTcWcb.. tWkWkWtWcb...
.tWWWTWcb.... ..TtTWcb..... ..YcWcb..T... ...Ycb..Tt... ...bYY.Tt.... ..ab.YY...... .Ya.......T..""",
    "cinder_skin": """
.....o....... ....oo..o.... ....oyo.oo... .o.oyyo.oyo.. .ooyYYooyyo..
.oyYWWYYyyo.. oyYaaaaaYyyo. oyYaYYyaaoyo. oyYaYyyaaoyo. .oyaayaaaoy.. ..ooaaaaoo... ....oooo.....""",
    "night_veil": """
.....VVVV... ...VWWV..... ..VWWv...Y.. .UWWv....... .UWVv.....V. UWWVv...V...
UWWVvu...... UWWVVvu....V .UWWVVvuuuV. .uUWWVVVVVv. ..uuUWWWVv.. ....uuuuu...""",
    "heart_ward": """
......Y...... ....YYyYY.... ..YYyrrryYY.. .YyrRRrRRryY. .YpPpRRppRrY.
.YpPppppRRrY. .YpRpppRRrrY. .yyRRpRRrraY. ..yaRRRrraY.. ..ayarrraYa.. ....yaaaY.... .....yYY..... ......y......""",
    "iron_oath": """
.WWWWWWWWWw. .WwwSwWwWwS. .WSwwwwWwGS. .wWwwwWSGgS. .sssswwsssS. .kRksWWskRk.
.wSWswwsSwS. .WwwswwswwS. .wwwsSSswwS. .SwwsssswSs. ..SSSwwSSs.. LGgSSSSsswww GLGg....WwwS""",
    "tempest": """
....UUUU.... ...UCCCUu... ..CUCCUUuu.. .CUUUUuUuUU. CUUuUYWWuuuU
UUuuYYWuuuuu uuuYYWuuuuuu ..YYWW...C.. .YYYYYYY.c.. .c..YYW...c. ...YYW..c... ..YY...c.... .Y..........""",
    "cup": """
...WWYYYYyy... ..YHPpppppRy.. .YppRRRRRRrAy. AYyyyRRRRyyaAA
Y.YdpRRRrrsA.A A.YYdrRRrdaA.a .aaYYsrrdaaaa. ....AYYyya....
.....aYYa..... .....YpRa..... .....ArrA..... ......Ya......
....aYYyya.... ...YyyaaAAA...""",
    "frost_thorn": """
...........C. .........CCc. .....C..CWCc. ....C..CWCcb. ..C.C.CWCcb..
...CCCWCcb.C. ....CWCcbCC.. ...CWCcb..... .WWWCcbccC... ..WWCb...C... ...WWC......C ..ab.CC...... .ab..........""",
    "gale_nail": """
......WWWC... .CC..W...WC.. ....C...CCc.. ..WWWWWCCC... .c....C...WS. .....C..WWSs.
..CC...WWSs.. .C....WWSs... C.WWWWWWs.... c.....SWw.... .cccc.SSWw... ...b.Ss...... ....s........""",
    "bell_brand": """
.....YY..... ....YaaY.... ....YaaY.... ...YYYYYY... ..YWYYYyya.. ..YWYyyyaa..
C.YWYyyyaa.C c.YWYyyyaa.c ..Yyyyyyaa.. .aYYYyyyaaa. YYWWYYYYyyyy aaaaaaaaaaaa .....Ya.....""",
    "owl_eye": """
.Y.........Y. .AY..YYY..YA. .aAYYyyyYYAa. .faAYAAAYAaf. .YYYYaAaYYYY. YWYYYYaYWYYYY
YYkkYyaYYkkYy yYkkYyyyYkkYa .ayyyAYayyya. .ffaaayaafff. ..aYYaaaYYa.. ...ffYYYff... .....fff.....""",
    "deep_pick": """
...bWWWW.... ..bWCCCCW... .bWCCccWWY.. bWcccbWWYWY. cbbb.WWYWWWC
....WWYa.CWC ...WWYa..cWC ...aYa...cWC ..aYa....cCb .aYa.....cb. aYa......b.. aa..........""",
    "forked_sky": """
........YY... .......YW.... ...Y..YW..C.. .....YW...... ....YWWYYY... .Y.YYYYYY....
..YY...Y..... .YW...YYYYY.. YWYYY...YY... ...Y...YY...C ..Y...Y...... .Y....C......""",
    "red_briar": """
.....pPPpp... ...pPPppRRp.. ..pPpRrrpRR.. ..pRRppRpRr.. ..RpPpRrRRr.. ...RRppRRr...
.L...rrr..L.. .LG..LG..LLG. .LLG.Gg.GGg.. ..gg.Ggg..... ....LG.L..... ...GgLL...... ..Gg.........""",
    "hollow_bell": """
.....TT..... ....T..t.... ....T..t.... ...TVVVVt... ..TVVvvvvt.. ..TVWvvWvt..
..TVWvvWvt.. ..Tvvvvvvt.. .TVvvuuvvvt. TTtttttttttt ttttttttttbb .....Tt..... ....T..t....""",
    "rally": """
..Y......... .YWY..RRR... ..YpRRpppRR. ..YpRpYYYpRR ..YpRppYpppR ..YpRpYYYppR
..YpRppYpppR ..YpRpYYYpRR ..YpRrrrrR.. ..YrR....... ..Y.....Y... ..A......... ..a.........""",
    "white_ash": """
......W...... .Y...WW...Y.. .....WWw..... ..W..WWw..W.. .WWw.WWw.WWw.
.WWWwWWwWWWw. .wWWWwwWWWw.. ..wwWWWWww... .L..wwww..L.. .LG..LG..GL.. ..LLGLGGLL... ....gGg...... .....g.......""",
    "star_haste": """
.....YY..... .YY..YY..YY. .YYYyyyyYYy. ..yYYYYYYy.. ..YYa..aYY.. YYyY.YY.YyYY
YYyY.YY.YyYY ..YYa..aYY.. ..yYYYYYYy.. .YYyyyyyyYy. .ya..yy..ya. .....ya.....""",
    "star_speed": """
......CC.... ..C..CWWC... ......CC..c. ...CT...C... ....CT...C.. .....CT...C.
......CCT..C .CC....CCCTC CWCC...CCCCC .CC....CCCCc ..C...CCCcc. ....CCCCbb..""",
    "star_leap": """
.....LL..... ....LllL.... ...LllllL... ..LllLLllL.. .LlLLGGLLlL. .LLG....GLL.
.....LL..... ....LllL.... ...LllllL... ..LllLLllL.. .LlLLGGLLlL. .LLG....GLL.""",
    "star_guard": """
.....WW..... ...WWVVWW... .WWVVVVVVWW. .WVvvWWvvVW. .WVvVWWVvVW. .WWWWWWWWWW.
.WVvVWWVvVW. .WVvvWWvvVW. .UVvvVVvvVU. ..UVvvvvVU.. ...UVvvVU... ....UVVU.... .....UU.....""",
    "star_might": """
....RR...... .RR.pp.RR... .pp.pp.pp.RR .pp.RR.pp.pp .RR.rr.RR.pp .rr.rr.rr.RR
.pPPppppr.rr .pPpRRRRRRrr .ppRRpppRRrr ..pRRRppRRr. ...ppRRRRr.. ...RRRRRRr..""",
    "star_renewal": """
.....Y...... .pp..Y..pp.. pPPp.Y.pPPp. pPpppYpppppR ppPPpppppRRR ppPPpWWpRRRR
.pPWWWWWWRR. .RpWWWWWWRr. ..RpRWWRRr.. ...RppRRr... ....RRRr.... .....Rr.....""",
    "battle": """
WW.........WW WCW.......WCW .WCW.....WCW. ..WCW...WCW.. ...WCW.WCW... ....WCWCW....
.....WCW..... ..Y.WCWCW.Y.. ..YYCW.WCYY.. ...YY...YY... ..a.YY.YY.a.. .aa..Y.Y..aa. Y...........Y""",
    "peace": """
.W........... .WW......W... .WWW....WW... ..WWW..WWW... .WWWWW.WWW... ..WWWWWw..WW.
...wwWWWWWWkY .WWWWWWWWWWw. ..WWWWWWwww.L WWwwwwwww..LG .wwwwww..LGg. ...ww..LGg... ......g......""",
    "empty": """
...WWYYYYyy... ..YASSsdddda.. .YssddkkkkkAy. AYyyysdddyyaAA
Y.YddsdddssA.A A.YYdsddddaA.a .aaYYsdddaaaa. ....AYYyya....
.....aYYa..... .....Ywsa..... .....AdkA..... ......Ya......
....aYYyya.... ...YyyaaAAA...""",
}


def atlas():
    sheet = Image.new("RGBA", (96, 96))
    for index, (name, drawing) in enumerate(CUTS.items()):
        rows = drawing.split()
        width = max(map(len, rows))
        assert max(width, len(rows)) <= 14, name
        ox = (index % 6)*16 + (16-width)//2
        oy = (index // 6)*16 + (16-len(rows))//2
        ink = {(ox+x, oy+y): PALETTE[ch] for y, row in enumerate(rows)
               for x, ch in enumerate(row) if ch != "."}
        pen = ImageDraw.Draw(sheet)
        for x, y in ink:
            pen.line((x-1, y, x+1, y), "#211827")
            pen.line((x, y-1, x, y+1), "#211827")
        for pt, color in ink.items():
            pen.point(pt, "#"+color)
    return sheet


if __name__ == "__main__":
    if "--check" in sys.argv:
        client = OUT.parents[5] / "java/com/cybersicilian/exile_core/crafting/client/PlinthArt.java"
        source = client.read_text()
        for index, name in enumerate(CUTS):
            if name in ("cup", "empty"):
                if f"int {name.upper()} = {index};" not in source:
                    sys.exit(f"Check {name} in {client}")
                continue
            case = name.upper()
            if f"case {case} -> {index};" not in source:
                sys.exit(f"Atlas cell {index} must match {case} in {client}")
    for stem, sprite in (("folio", folio()), ("illuminations", atlas())):
        path = OUT / (stem+".png")
        if "--check" in sys.argv:
            with Image.open(path) as packaged:
                if packaged.size != sprite.size or packaged.convert("RGBA").tobytes() != sprite.tobytes():
                    sys.exit(f"Regenerate {path}")
        else:
            sprite.save(path)
        print(stem, sprite.size)
