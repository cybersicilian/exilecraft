"""Woven textiles, illuminated shop glass and fittings for the Emporium. Coordinates in EmporiumFinery."""
from pathlib import Path
from random import Random
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2] / 'mods/exile-legends/src/main/resources/assets/exile_legends/textures/entity/emporium.png'
rng = Random(33271)
atlas = Image.new('RGBA', (256, 256))
pen = ImageDraw.Draw(atlas)
ink, bronze, gold, glint, cream = '#231429', '#784831', '#c78b44', '#f5c469', '#fff1b4'
def box(x,y,w,h,color):
    pen.rectangle((x,y,x+w-1,y+h-1),fill=color)
def line(points,color):
    pen.line(points,fill=color)
def diamond(x,y,r,color):
    pen.polygon([(x-r,y),(x,y-r),(x+r,y),(x,y+r)],fill=color)
def star(x,y,r):
    line([(x-r,y),(x+r,y)],glint)
    line([(x,y-r),(x,y+r)],glint)
    diamond(x,y,r//2,cream)
def edge(x,y,w,h,color):
    pen.rectangle((x,y,x+w-1,y+h-1),outline=color)
def dye(a,b,t):
    return tuple(int(int(a[i:i+2],16)*(1-t)+int(b[i:i+2],16)*t) for i in (0,2,4))

# A leaded window with a sleeping town, narrow houses and a gilt crescent.
for y in range(96):
    for x in range(240):
        t = min(1, .05 + .69*y/95 + .25*(1-abs(x-120)/120) + rng.uniform(-.04,.04))
        pen.point((x,y),fill=dye("120f35","48b9c9",t))
for _ in range(190):
    x,y = rng.randrange(240),rng.randrange(66)
    if rng.randrange(8) or x<3 or x>236 or y<3: pen.point((x,y),fill=rng.choice([cream,'#65cbdb','#997fce']))
    else: star(x,y,2)
for r,c in [(29,'#488bae'),(26,'#70aab9'),(23,'#a8cbbe'),(21,gold),(20,cream)]:
    pen.ellipse((120-r,36-r,120+r,36+r),fill=c)
pen.ellipse((111,11,146,46), fill='#357493')
star(130,31,5)
for x,y in [(66,23),(161,43),(40,37),(204,20),(105,11)]: star(x,y,3)
for layer in (0,1):
    x=-2
    while x<240:
        w=rng.randint(8,17)
        y=rng.randint(53,69)+layer*14
        if x<49 or x>177: y-=rng.randrange(10,26)
        c=rng.choice(['#2c3656','#294765','#303b63']) if not layer else rng.choice(['#37243c','#211b35','#241831'])
        roof = '#1b253f' if not layer else '#171226'
        peak=(x+w//2+rng.randrange(-5,6),y-rng.randrange(7,23))
        pen.polygon([(x-2,y),peak,(x+w+1,y)],fill=roof)
        line([(x-2,y),peak], '#7786a1' if not layer else '#8e5371')
        box(x,y,w,96-y,c)
        box(x+2,y-9,2,9,roof)
        for j in range(y+2,93,6):
            for i in range(x+2,x+w-1,4):
                box(i,j,2,3,rng.choice(['#f6974d', '#ffde83', '#72bcbe',roof,roof]))
        x+=w
for x in [7,30,57,83,155,181,208,231]:
    box(x,0,3,96,ink);box(x,0,1,96,bronze)
    for dx in (-1,1): line([(x,31),(x+dx*13,11)],ink)
    for y in (30,62,86):diamond(x+1,y,3,bronze);diamond(x+1,y,1,glint)
for sign in [-1,1]:
    pts=[(120+sign*i,4+int(64*(i/120)**3)) for i in range(121)]
    for x,y in pts:
        if x<240: box(x,0,1,y,ink)
    line(pts,gold);line([(x,y+2) for x,y in pts],bronze)
for y in (91,93):box(0,y,240,1,gold)
# Midnight silk lining. Brass rosettes in each velvet mount.
for i,base in enumerate(['#192438','#5d1927']):
    x=i*40
    box(x,96,40,40,base)
    edge(x,96,40,40,ink);edge(x+1,97,38,38,gold);edge(x+3,99,34,34,bronze)
    for s in [1,-1]:
        for t in [1,-1]:
            cx,cy=x+20+s*15,116+t*15
            diamond(cx,cy,3,bronze);diamond(cx,cy,1,glint)
            for n in range(3,9):
                pen.point((cx-s*n,cy-t*(9-n)),fill=gold)
# A long wine-red runner, with an eight-point compass repeated down its length.
for y in range(104):
    for x in range(48):
        pen.point((x,140+y),fill=rng.choice(['#722037','#7c2336','#82283a','#79243e']))
for i,c in enumerate((ink,bronze,glint,ink,'#123845','#123845','#123845',ink,gold,bronze)):
    edge(i,140+i,48-2*i,104-2*i,c)
for x in (5,42):
    for y in range(145,241,6): diamond(x,y,1,glint)
for y in (163,192,221):
    for r,c in ((13,bronze),(12,gold),(11,ink),(10,'#1c5056'),(7,'#142839')):
        diamond(24,y,r,c)
    for dx in (-5,5):
        for dy in (-5,5): diamond(24+dx,y+dy,1,glint)
    star(24,y,7);diamond(24,y,2,bronze);diamond(24,y,1,cream)
# Long silk valance with tassels.
for x in range(144):
    k=x%24
    h=14+int(6*(1-((k-11.5)/12)**2))
    box(84+x,96,1,h,['#6b1b36','#882643','#a63949','#6b1b36','#7b203b','#a63643'][k//4],)
    box(84+x,96+h-2,1,1,gold)
    box(84+x,96+h,1,1,bronze)
for x in range(96,228,24):
    star(x,106,4);box(x,116,1,6,glint);diamond(x,122,2,gold)
# Firefly flare and brass star.
for x,y,r in ((60,156,6),(76,156,6)):
    star(x,y,r)
for x in range(48,80):
    for y in range(169,201):
        t=max(0,1-((x-63.5)**2+(y-184.5)**2)**.5/16)
        pen.point((x,y),fill=(255,163,67,int(168*t*t)))
# Night sky in the eaves.
for y in range(128,256):
    for x in range(96,256):
        t=abs(y-192)/64
        pen.point((x,y),fill=dye("15142e","343068",min(1,t*.65+rng.random()*.1)))
for _ in range(170):
    x,y=rng.randint(100,251),rng.randint(132,251)
    if rng.random()<.12: star(x,y,2)
    else: pen.point((x,y),fill=rng.choice(['#afaeeb','#5271a9','#ffde94']))
# Clipped shoulders, brass grommet and a little red leather tab.
box(48,207,44,23,(0,0,0,0))
for n,c in enumerate(('#291421','#be8844','#f6d090','#522333','#361b2c')):
    l,r,t,b=48+n,91-n,207+n,229-n
    pen.polygon([(l+6,t),(r-6,t),(r,t+5),(r,b-2),(r-2,b),(l+2,b),(l,b-2),(l,t+5)],fill=c)
for x in [51,88]:
    diamond(x,226,2,'#a56837')
    diamond(x,226,1,'#f9d387')
diamond(69,209,2,'#d39e56')
diamond(69,209,1,'#241423')
pen.point((69,208),fill=cream)
# Thin silvered edges and a faint slant of lamplight on clear glass.
box(240,0,16,16,(118,203,232,12))
for y in (0,15):
    box(240,y,16,1,(170,216,237,78))
for x,y in [(242,4),(243,3),(244,2),(243,5),(244,4),(245,3),(252,12),(253,11)]:
    pen.point((x,y),fill=(188,241,255,92))

# Two interlocking runs of 4:1 staves. Wrap board IDs so grain crosses tile boundaries.
def parquet():
    wood = Image.new("RGB", (128,128))
    for y in range(128):
        for x in range(128):
            u,v = x+y, x-y
            horizontal = (u//8 - v//8) % 8 < 4
            if not horizontal:
                u,v = v-8,u
            row = v//8
            board = (u//8-row)//8
            along, across = (u-row*8)%64, v%8
            grain = Random(711 + 300*(row%16) + 100*(board%2) + 6000*horizontal)
            r,g,b = grain.choice([(127,72,42),(142,83,45),(105,53,32),(112,61,38),(153,94,52),(122,63,36)])
            streak = grain.randrange(16)
            delta = (-36 if along==0 or across==0 else 17 if across==1 or along==1 else -12 if across==7
                     else (across*streak + along//9)%15-7)
            delta += rng.randint(-4,4) - (0 if horizontal else 8)
            wood.putpixel((x,y),(r+delta,g+delta,b+delta//2))
    return wood

def parchment():
    import math
    fleck = Random(7831)
    sheet = Image.new("RGBA",(256,192))
    draw = ImageDraw.Draw(sheet)
    for y in range(192):
        join = fleck.randint(0,2)
        for x in range(256):
            dist = min(y,191-y,x-join,255-x-join)
            if dist < 3:
                continue
            edge = 80 * math.exp(-(dist-3)*.39)
            age = fleck.randrange(-5,6)+3*math.sin(.14*x+.08*y)+2*math.cos(.73*y)
            stain = 12*math.sin(x*.021)*math.cos(y*.042)
            value = int(age - edge + stain)
            draw.point((x,y),fill=(241+value,215+value,159+value,255))
    for y in [4,186]:
        for i,c in enumerate(['#693826','#a56037','#e8ae63','#ffdd91','#e6af6f','#9c5837','#512a20']):
            draw.line([(2,y+i-3),(253,y+i-3)],c)
        for x in [4,249]:
            draw.rectangle((x,y-3,x+2,y+3),'#a46a36')
            draw.line([(x,y-2),(x+2,y-2)],'#ffdc85')
    draw.rectangle((9,10,246,182),outline='#bb874e')
    for x in (12,243):
        for y in (13,179):
            draw.polygon([(x-3,y),(x,y-3),(x+3,y),(x,y+3)],fill='#8d472b')
            draw.point((x,y),'#ffe0a1')
    # Crimped sealing wax over two ribbons at the head of the instrument.
    for x in [217,224]:
        draw.polygon([(x-2,21),(x+3,21),(x+5,34),(x+1,31),(x-1,34)],fill='#7f2021')
    for r,c in [(10,'#5d2024'),(9,'#b03726'),(8,'#de5437'),(7,'#861c20'),(6,'#b62b24')]:
        draw.ellipse((221-r,20-r,221+r,20+r),fill=c)
    draw.line([(218,24),(218,16),(223,16),(224,17),(224,19),(219,20),(223,20),(225,21),(224,24),(218,24)],'#ffb16b')
    return sheet

def lens():
    charm=Image.new("RGBA",(32,32))
    draw=ImageDraw.Draw(charm)
    for x in (10,17):
        draw.polygon([(x,14),(x+6,14),(x+7,31),(x+3,27),(x,31)],fill="#3b1828")
        draw.polygon([(x+1,15),(x+5,15),(x+5,28),(x+3,25),(x+1,28)],fill="#b73346")
        draw.line([(x+2,15),(x+2,25)],"#f87044")
    for r,c in [(3,ink),(2,gold),(1,ink)]:
        draw.ellipse((16-r,4-r,16+r,4+r),fill=c)
    for r,c in [(11,ink),(10,bronze),(9,glint),(8,gold),(7,ink),(6,"#115370"),(5,"#189296"),(4,"#63cebc")]:
        draw.ellipse((16-r,15-r,16+r,15+r),fill=c)
    for x,y in [(13,13),(14,12),(15,11),(19,18),(18,19)]:
        draw.rectangle((x,y,x+1,y+1),fill="#e7fff6")
    for x,y in [(6,15),(26,15),(16,6),(16,24)]:
        draw.rectangle((x-1,y-1,x+1,y+1),fill=bronze)
        draw.point((x,y),cream)
    return charm

def anatomy():
    """Surgery altarpiece, a hanging organ and pickled specimens."""
    import math
    panel = Image.new("RGBA", (256, 256))
    d = ImageDraw.Draw(panel)
    def disk(x,y,r,c):
        d.ellipse((x-r,y-r,x+r,y+r), fill=c)
    def cord(points, colors, width):
        for i,c in enumerate(colors):
            d.line(points,fill=c,width=width-2*i,joint="curve")
    red = ["#2d0e25","#832540","#d04944","#ff936c"]
    blue = ["#121326","#134455","#238280","#80e8bc"]
    ivory = ["#24192a","#8c5843","#e1b77b","#fff1bd"]
    d.rectangle((0,0,255,143),fill="#0c1522",outline=bronze,width=3)
    for i in range(5):
        x=128+(i-2)*49
        for j,c in enumerate([bronze,gold,ink,"#24515a","#12323b"]):
            d.rounded_rectangle((x-24+j,5+j,x+24-j,140-j),radius=22-j,fill=c)
        for y in range(30,128,10):
            d.line((x-18,y,x+18,y),fill="#214148")
    for r,c in [(66,ink),(64,gold),(62,ink),(60,bronze),(58,"#10252e")]:
        disk(128,72,r,c)
    for i in range(64):
        t=math.tau*i/64
        def pt(r):return 128+round(r*math.cos(t)),72+round(r*math.sin(t))
        d.line([pt(46 if i%2 else 38),pt(62)],fill=bronze if i%4 else glint)
        if i%4==0:disk(*pt(63),1,cream)
    for s in [-1,1]:
        for x,y in [(29,81),(69,52),(49,108)]:
            adj=lambda a,b:(128+s*(x+a),y+b)
            cord([adj(0,40),adj(3,18),adj(-4,6),adj(0,-5),adj(7,-17),adj(6,-30)],red,7)
            cord([adj(-3,7),adj(-11,-1),adj(-10,-16)],blue,5)
            cord([adj(0,-5),adj(10,-8),adj(13,-15)],red,3)
        for i in range(7):
            y=31+i*13
            x=49-int((i-2)**2*1.5)
            cord([(128+s*6,y-4),(128+s*(x-12),y-2),(128+s*x,y+6),
                  (128+s*(x+1),y+10),(128+s*(x-7),y+17),(128+s*9,y+10)],ivory,7)
        for i in range(3):
            x=128+s*99
            y=36+i*38
            for r,c in [(17,ink),(15,gold),(14,bronze),(12,ink),(10,"#274b49")]:disk(x,y,r,c)
            d.line((x-7,y,x+7,y),fill=glint,width=3)
            d.line((x,y-7,x,y+7),fill=glint,width=3)
    for i in range(12):
        d.rounded_rectangle((121,9+i*11,135,20+i*11),radius=3,fill="#d6ac7a",outline=ink,width=2)
    for pts,pal in [([(51,191),(51,165),(57,153)],blue), ([(42,194),(32,175),(21,174)],red),
                    ([(49,198),(37,165),(40,149)],red), ([(53,188),(59,172),(70,165),(78,165)],red),
                    ([(46,187),(45,174),(59,159),(69,160)],blue)]:
        cord(pts,pal,11)
    d.polygon([(18,194),(29,176),(47,181),(62,176),(79,192),(75,224),(65,245),(43,235),(25,221)],fill=red[0])
    for x,y,r in [(36,199,19),(60,200,21),(47,215,16),(61,222,15),(62,233,10)]:
        for i,c in enumerate(["#48112e","#7c1937","#a22541","#cb3943","#e85550","#fc8964"]):
            if r>3*i: disk(x-i,y-i,r-i*3,c)
    for x,y in [(22,192),(60,187),(42,216),(61,223)]:
        d.line((x,y,x+4,y-3),fill="#ffdb99",width=2)
    cord([(47,180),(46,195),(54,204),(55,213),(64,228)],blue,7)
    cord([(49,197),(38,204),(32,215)],red,5)
    cord([(54,205),(67,198),(78,198)],blue,3)
    for x,y in [(150,192),(213,192)]:
        cord([(x,208),(x+5,223),(x-5,233),(x+4,240),(x,250)],red,7)
        for r,c in [(27,ink),(25,red[1]),(23,"#c45c5a"),(21,"#eab291"),(18,"#ffedc6")]:disk(x,y,r,c)
        for i in range(11):
            t=math.tau*i/11
            d.line([(x+int(r*math.cos(t+o)),y+int(r*math.sin(t+o))) for r,o in [(22,0),(17,.08),(13,-.02)]],fill="#c95b58")
        for r,c in [(14,ink),(12,blue[2] if x==150 else red[2]),(10,blue[3] if x==150 else glint),(8,ink)]:
            disk(x-2,y-1,r,c)
        disk(x-8,y-8,4,"#ffffea")
        disk(x+3,y+3,2,cream)
    return panel

if __name__ == '__main__':
    OUT.parent.mkdir(parents=True,exist_ok=True)
    atlas.save(OUT)
    paper = OUT.parents[1] / 'gui/boul_parchment.png'
    paper.parent.mkdir(exist_ok=True)
    parchment().save(paper)
    lens().save(OUT.parents[1] / "item/fine_print.png")
    parquet().save(OUT.with_name("parquet.png"))
    anatomy().save(OUT.with_name("anatomy.png"))
