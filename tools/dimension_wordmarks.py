"""Rebuild the dimension wordmarks with Pillow. Run from the repository root."""
from pathlib import Path
from random import Random
from math import sin, tau
from PIL import Image, ImageDraw, ImageFilter, ImageColor

OUT = Path('mods/exile-core/src/main/resources/assets/exile_core/textures/arrival')
# Seven rows per glyph, five bits per row.
FONT = dict(zip('ABCDEFGHIJKLMNOPQRSTUVWXYZ', [
    '0e11111f111111','1e11111e11111e','0f10101010100f','1e11111111111e',
    '1f10101e10101f','1f10101e101010','0f10101311110f','1111111f111111',
    '1f04040404041f','0702020212120c','11121418141211','1010101010101f',
    '111b1515111111','11191513111111','0e11111111110e','1e11111e101010',
    '0e11111115120d','1e11111e141211','0f10100e01011e','1f040404040404',
    '1111111111110e','11111111110a04','1111111515150a','11110a040a1111',
    '11110a04040404','1f01020408101f']))
# Dimension, lettering, sunlit edge / face / shadow / landmark, skyline
WORLDS = """
exile_wilderness:welkin The_Welkin fffad6 92dcff 4261ad ffc458 cloud
undergarden:undergarden The_Undergarden d6ffad 60d0a4 215269 f17bb7 cap
minecraft:overworld Overworld fff2a8 d8a26c 774335 86dc57 pine
minecraft:the_nether The_Nether fff596 ff8433 942039 ffcd42 flame
minecraft:the_end The_End ffffd4 c599ff 533d90 e4ff9c shard
exile_wilderness:core The_Core fff9b1 ffbd45 8b3526 ff6240 shard
exile_wilderness:fathom The_Fathom c6ffff 43cbec 164483 8afdd4 wave
exile_core:factory Factory_Halls fff0bb b6c6cf 495167 ffab40 stack
exile_frontier:dark_realm Dark_Realm ebdfff 9780d1 352659 f35385 spire
exile_frontier:glassmelt Glassmelt fffff2 ffa569 a83e56 92ffff shard
exile_frontier:long_noon Long_Noon fffac9 ffc368 a75432 fff07c sun
exile_frontier:stillwork Stillwork f2fffd 93d2c9 365473 d3ecff stack
exile_frontier:strikefields Strikefields fffbdb acc4ff 5949a5 ffdf57 bolt
exile_legends:delves The_Delves fff4c1 d5ac83 684959 5de4ed shard
exile_legends:emporium The_Emporium fffab6 ffd262 9b4b48 f46991 spire
exile_legends:house_of_boul House_of_Boul fff3c5 d06359 602039 ffbf65 spire
exile_scp:the_quiet The_Quiet ffffff b5c1c1 50536a e74045 pulse
aether:the_aether The_Aether ffffff ffe5a3 a46b49 93eaff cloud
twilightforest:twilight_forest Twilight_Forest fff9ba b899ef 563990 52d9bd pine
deeperdarker:otherside Otherside adfffa 31cccf 203568 70fff2 pulse
irons_spellbooks:pocket_dimension Pocket_Dimension fffed5 dca2ff 763591 ffd968 spire
neovitae:dungeon Dungeon fff6d9 aab2be 4f405c f16a3b spire
cyberspace:cyberspace_dimension Cyberspace dfffff 30fbea 264ca4 f073ff pulse
cyberspace:public_cyberspace_dimension Public_Cyberspace fffbff fd9aff 713bb7 49ffee pulse
minetorio:biter_dimension Biter_Dimension fff599 ccdc58 6a5632 e46c33 shard
rocketnautics:deep_space Deep_Space fcfaff 979dfb 393d97 69efff sun
fossilslegacy:prehistory Prehistory fff7b5 bacc66 6b4836 66d678 pine
create_abyss:abyss The_Abyss a7ffff 567ed8 251d5b ea8252 wave
the_sift:the_sift The_Sift fff4ca d9c1a1 604763 f4bc63 shard
rocketnautics:moon Moon ffffff cdd5df 586077 85aefa sun
"""
FRAMES = 24
SIZE = (320, 72)
INK = '#151423'


HEADER = 13
FRAME_HEIGHT = SIZE[1]+HEADER


def inscription(light, mid, dark, accent):
    """A miniature carved lintel with block capitals and stepped end stops."""
    art = Image.new('RGBA',(320,HEADER))
    ink = ImageDraw.Draw(art)
    face = Image.new('L',art.size)
    pen = ImageDraw.Draw(face)
    x = 104
    for c in 'WELCOME TO':
        if c==' ':
            x += 5
            continue
        for j,row in enumerate(bytes.fromhex(FONT[c])):
            for k in range(5):
                if row & (16>>k):
                    a = x+2*k
                    b = 1+round(j*1.33)
                    pen.rectangle((a,b,a+1,b+1),255)
        x += 12
    border = face.filter(ImageFilter.MaxFilter(3))
    for dy,col,shape in ((2,INK,border),(1,INK,border),(0,INK,border),(1,dark,face)):
        art.paste(col,(0,dy,320,HEADER+dy),shape)
    for x in range(104,217):
        for y in range(1,11):
            if face.getpixel((x,y)):
                ink.point((x,y), '#fffde6' if not face.getpixel((x,y-1)) else light if y<6 else mid)
    for sign in (-1,1):
        a = 160+sign*63
        ink.polygon([(a-4,6),(a,2),(a+4,6),(a,10)],INK)
        ink.polygon([(a-2,6),(a,4),(a+2,6),(a,8)],accent)
        ink.line((a+sign*4,6,a+sign*15,6),dark,3)
        ink.line((a+sign*4,5,a+sign*12,5),light)
    return art


def sculpt(im, mask, letters, world, colors, rng):
    """Build the stationary geology, vegetation and joinery before animation."""
    light,mid,dark,accent = colors
    draw = ImageDraw.Draw(im)
    face = mask.load()
    for i,(x,y) in enumerate(letters):
        def tile(a,b,w,h,col):
            draw.rectangle((x+a,y+b,x+a+w-1,y+b+h-1),col)

        if world=='welkin':
            # Cantilevered turf and a tapering keel of rock on each floating slab.
            for j in range(11):
                w = max(1,9-j+rng.randrange(2))
                a = 8-w+(i%3-1)*j//4
                tile(a-1,32+j,2*w+2,2,INK)
                tile(a,32+j,w,1,'#84624d' if j<5 else '#536285')
                tile(a+w,32+j,w,1,'#48394b')
                if j%3==0:
                    tile(a+1,32+j,2,1,'#d8a975')
            for a in range(17):
                if face[x+a,y]:
                    tile(a,-1,1,rng.randint(3,6),'#478851')
                    tile(a,-2,1,3,'#98d956')
                    tile(a,-2,1,1,'#f7ffae')
            if i in (0,3,6):
                tile(6,-9,2,7,'#623b35')
                for k,w in enumerate((9,7,4)):
                    tile(7-w//2,-11-k*2,w,3,('#337066','#50ae69','#c3eb60')[k])
            else:
                tile(4,-5,1,3,'#80b746')
                tile(3,-6,3,2,accent)
            tile(6,45,3,2,'#9b7b60')
        elif world=='undergarden':
            for a in range(17):
                if face[x+a,y]:
                    h = rng.randint(2,6)
                    tile(a,-2,1,h+2,'#357342')
                    tile(a,-3,1,h,'#83bf44')
                    tile(a,-3,1,2,'#d6f57c')
            for a in (1,13):
                h = rng.randrange(7,16)
                for j in range(h):
                    v = a+round(1.5*sin(j*.54+i))
                    tile(v,27+j,2,1,'#305c3a')
                    tile(v,27+j,1,1,'#80b646')
                    if j%4==1:
                        tile(v+(-2 if j%8==1 else 1),27+j,3,2,'#bbe562')
            for j in range(12):
                a = round(7+7*sin(i+j*.16))
                if face[x+a,y+2*j]:
                    tile(a,2*j,2,2,'#4c942c')
                    if j%2==0:
                        tile(a-1,2*j,3,1,'#d0f576')
        elif world=='the_nether':
            # Broken cooling plates with a bright rim on the hot side.
            for j in range(30):
                for a in range(17):
                    if not face[x+a,y+j]:
                        continue
                    v = (j+(a//3+i)%3)//6
                    u = (a+v*3)//7
                    value = (u*5+v*3+i)%4
                    col = ('#766877','#937d80','#b39689','#817080')[value]
                    if (j+(a//3+i)%3)%6==0:
                        col = '#493442'
                    if not face[x+a,y+j-1]:
                        col = '#ffc695'
                    elif not face[x+a-1,y+j]:
                        col = '#ffc284'
                    elif not face[x+a,y+j+1]:
                        col = '#ff6426'
                    tile(a,j,1,1,col)
            for a in (2,8,14):
                if face[x+a,y]:
                    h = rng.randrange(1,5)
                    tile(a-1,-h,3,h,'#55404a')
                    tile(a-1,-h,3,1,'#e99867')
        elif world in ('factory','stillwork','cyberspace_dimension','public_cyberspace_dimension'):
            for a in (0,12):
                for b in (0,26):
                    if face[x+a+2,y+b+2]:
                        tile(a-1,b-1,7,6,dark)
                        tile(a,b,5,4,mid)
                        tile(a+1,b+1,2,2,light)
                        tile(a+2,b+2,2,1,INK)
        elif world in ('the_end','delves','dark_realm','core','glassmelt','strikefields'):
            for a in (2,14):
                if face[x+a,y]:
                    h = rng.randrange(3,9)
                    draw.polygon([(x+a-3,y+1),(x+a+1,y-h),(x+a+2,y+1)],mid)
                    draw.line((x+a-3,y+1,x+a+1,y-h),light)
                    tile(a,1,2,3,accent)
        elif world in ('fathom','abyss','otherside'):
            for a in (2,8,14):
                if face[x+a,y+29]:
                    h = rng.randrange(5,13)
                    for j in range(h):
                        tile(a+round(2*sin(i+j*.5)),29+j,2,1,accent if j==h-1 else mid)
        elif world in ('overworld','prehistory','twilight_forest','biter_dimension'):
            for a in range(17):
                if face[x+a,y]:
                    h = rng.randrange(1,5)
                    tile(a,-h,1,h+1,accent)
                    tile(a,-h,1,1,light)
        elif world in ('house_of_boul','emporium','dungeon','pocket_dimension','long_noon'):
            for b in (0,28):
                for a in (2,8,14):
                    if face[x+a,y+b]:
                        tile(a-3,b-1,7,4,dark)
                        tile(a-3,b-1,7,2,light)
                        tile(a-1,b,3,2,accent)
        else:
            for j in range(8):
                a,b = rng.randrange(16),rng.randrange(29)
                if face[x+a,y+b] and face[x+a+1,y+b+1]:
                    tile(a,b,2,2,dark)
                    tile(a,b,2,1,light)

def logo(key, name, light, mid, dark, accent, motif):
    rng = Random(key)
    light, mid, dark, accent = ['#'+x for x in (light, mid, dark, accent)]
    world = key.split(":")[1]
    mask = Image.new('L', SIZE)
    pen = ImageDraw.Draw(mask)
    x = left = (320 - 19*len(name) + 10*name.count("_") + 2)//2
    letters = []
    for c in name.upper():
        if c == '_':
            x += 9
            continue
        y = 20 + round(5*((x+7-160)/(160-left))**2)
        if world=='welkin':
            y += (0,-3,1,-2,0,1,-3,0,-2)[len(letters)]
        elif world=='undergarden':
            y += rng.randrange(-1,2)
        letters.append((x,y))
        for j, row in enumerate(bytes.fromhex(FONT[c])):
            for i in range(5):
                if row & (16 >> i):
                    a, b = x+i*3, y+j*4
                    pen.rectangle((a,b,a+4,b+5),255)
        x += 19

    im = Image.new('RGBA', SIZE)
    edge = mask.filter(ImageFilter.MaxFilter(7))
    for dy, color in [(9,INK),(5,INK),(0,INK),(7,dark),(3,tuple(int(v*.65) for v in ImageColor.getrgb(dark)))]:
        im.paste(color,(0,dy,320,72+dy),edge if color==INK else mask)
    pixels = mask.load()
    interior = mask.filter(ImageFilter.MinFilter(3))
    rgb = [ImageColor.getrgb(v) for v in (light,mid,dark)]
    for x in range(left,320-left):
        for y in range(16,56):
            if not pixels[x,y]:
                continue
            tone = min(1,max(0,(y-20)/31+rng.uniform(-.12,.12)))
            a,b = (rgb[:2] if tone<.5 else rgb[1:])
            col = tuple(round(u+(v-u)*(tone*2%1 if tone<1 else 1)) for u,v in zip(a,b))
            if not pixels[x,y-1] or not pixels[x-1,y]:
                col = ImageColor.getrgb(light)
            elif not pixels[x,y+1] or not pixels[x+1,y]:
                col = tuple(int(v*.74) for v in col)
            im.putpixel((x,y),col+(255,))

    d = ImageDraw.Draw(im)
    def box(x,y,w,h,color):
        if min(w,h) < 1: return
        d.rectangle((x,y,x+w-1,y+h-1),color)

    def landmark(x,y,h):
        if motif in ('sun','cloud'):
            for r,col in [(8,INK),(7,accent),(5,light)]:
                d.ellipse((x-r,y-r-5,x+r,y+r-5),col)
            for dx,dy,w in [(-14,-3,10),(-9,-6,11),(4,-4,7),(-12,-1,26)]:
                box(x+dx,y+dy,w,2,light if motif=='cloud' else dark)
        elif motif in ('spire','stack'):
            box(x-4,y-h,9,h+1,INK)
            box(x-3,y-h+1,4,h-1,dark)
            box(x-2,y-h+3,2,3,accent)
            if motif=='spire':
                d.polygon([(x-6,y-h+1),(x,y-h-7),(x+6,y-h+1)],accent)
            else:
                box(x-5,y-h,11,2,accent)
                box(x-2,y-h-4,5,2,mid)
        elif motif in ('pulse','bolt'):
            s = 1 if motif=='pulse' else -1
            for width,col in [(5,INK),(2,accent)]:
                d.line([(x-10,y),(x-4,y),(x-2*s,y-h),(x+2*s,y-4),(x+6,y-9),(x+9,y)],col,width)
        elif motif=='wave':
            for i in range(11):
                box(x-9+i,y-i,6,3,accent)
            box(x+1,y-11,7,3,light)
            box(x+6,y-9,3,3,light)
        else:
            for dx,k in [(-6,h-5),(6,h-3),(0,h)]:
                u = x+dx
                lean = dx if motif=='shard' else 0
                for j in range(k):
                    w = (j%5+1 if motif=='pine' else min(4,j+1))
                    v = u+round(lean*(1-j/k))
                    box(v-w,y-k+j,2*w+1,1,INK)
                    box(v-w+1,y-k+j,w,1,accent)
                    box(v+1,y-k+j,w-1,1,dark)
    # Retain the static extrusion separately so scenery can pass behind it.
    sculpt(im,mask,letters,world,(light,mid,dark,accent),rng)
    caption = inscription(light,mid,dark,accent)
    base = im
    sheet = Image.new("RGBA", (SIZE[0], FRAME_HEIGHT*FRAMES))
    floor = {x:max(y for y in range(72) if base.getpixel((x,y))[3])
             for x in range(left,320-left) if any(base.getpixel((x,y))[3] for y in range(72))}


    strokes = {x:max(y for y in range(56) if pixels[x,y]) for x in floor if any(pixels[x,y] for y in range(56))}

    def glow(x,y,r,color):
        for radius,alpha in ((r,35),(r//2,85)):
            halo = Image.new('RGBA',(2*radius+1,)*2)
            ImageDraw.Draw(halo).ellipse((0,0,2*radius,2*radius),ImageColor.getrgb(color)+(alpha,))
            im.alpha_composite(halo,(x-radius,y-radius))
        box(x-1,y-1,3,3,color)
        box(x,y,1,1,'#ffffff')

    def cloud(x,y,w):
        for dx,dy,length,col in [(0,0,w,dark),(1,-2,w-2,mid),(4,-4,w-9,light),
                                 (w//4,-7,w//2,light),(w//3,-9,w//3,light)]:
            box(x+dx,y+dy,length,3,col)

    def sky(t):
        # A high bank disappears behind the extrusion. Low wisps cover its foot.
        for j in range(-1,6):
            x = left-57+round(67*(j+t))
            w = min(44,x-left+57,354-left-x)
            if w>10:
                cloud(x,26,w)
                if w>24:
                    cloud(x+9,21,w-9)
        im.alpha_composite(base)
        for j in range(-1,5):
            x = left-52+round(103*(j+t))
            w = min(40,x-left+52,360-left-x)
            if w<9:
                continue
            y = 51+round(3*sin(x*.08))
            cloud(x,y,w)
            box(x-6,y-1,w+11,1,light)
            box(x+5,y+4,w//2,1,mid)
            box(x+9,y-5,w//2,1,'#ffffff')

    def garden(t):
        for i,(x,y) in enumerate(letters):
            # Find an actual patch of stone on the cap or middle crossbar.
            a = min((v for v in range(x,x+17) if pixels[v,y]),key=lambda v:abs(v-x-(4+i*7%10)))
            u = .5+.5*sin(tau*(t+i*.37))
            for j in range(4):
                b = a+j-2
                if pixels[b,y]:
                    box(b,y,1,1+round(3*u+j%2),'#84df79')
            if i%3==1:
                continue
            h = 2+round((8+i%4)*u)
            r = 2+round(5*u)
            top = y-h
            box(a-2,top,5,h+1,INK)
            box(a-1,top,3,h+1,mid)
            box(a-1,top,1,h,light)
            for k in range(3):
                box(a-1-k,y+k,2,1,light)
                box(a+1+k,y+k,2,1,mid)
            box(a-r-1,top-1,2*r+3,4,INK)
            box(a-r,top+1,2*r+1,1,'#ffca95')
            for k in range(r//2+1):
                box(a-r+k,top-k,2*(r-k)+1,1,accent)
            box(a-r+2,top-r//2,3,1,light)
            if r>4:
                box(a+2,top-1,2,2,light)
            if u>.65:
                glow(a+2,top-round(3+20*(u-.65)),4,accent)
        for x in range(left+3,317-left,13):
            if x in strokes and strokes[x]>=45:
                length = 4+round(2*sin(tau*t+x))
                box(x,strokes[x],1,length,mid)
                box(x-1,strokes[x]+length,3,2,light)

    def fissures(t):
        # Route each fracture along a solid stem, including the centred T.
        for i,(x,y) in enumerate(letters):
            candidates = [a for a in range(x+2,x+15) if all(
                pixels[a+dx,b] for dx in (-2,2) for b in range(y,y+30))]
            if not candidates:
                continue
            a = candidates[i%len(candidates)]
            u = (t+i*.37)%1
            points = [(a+dx,y+k) for k,dx in
                      [(0,0),(4,1),(8,-1),(11,0),(15,1),(19,-1),(23,1),(26,0),(29,0)]]
            d.line(points,'#6c211d',3)
            d.line(points,'#fe5714',1)
            for k in range(30):
                j = next(n for n,p in enumerate(points) if p[1]>=y+k)
                v,q = points[max(0,j-1)]
                dest,end = points[j]
                b = v+round((dest-v)*(y+k-q)/max(1,end-q))
                heat = (u-k/42)%1
                if heat<.35:
                    box(b,y+k,1,1,light if heat<.13 else accent)
                if k in (4,15,25):
                    for branch in range(1,7):
                        bx = b+branch*(1 if a<x+8 else -1)
                        by = y+k-branch//2
                        if not pixels[bx,by]:
                            break
                        box(bx,by,1,1,accent if heat<.35 else '#a3381c')
            length = round(2+6*min(1,u/.7)) if u<.75 else 2
            box(a-1,y+30,3,length,'#ff641a')
            box(a,y+29,1,length+1,accent)
            tip = y+30+length if u<.75 else y+38+round(14*((u-.75)/.25)**2)
            if tip<72:
                glow(a,tip,4,'#ff8022')

    def inlay(t):
        # Clip material motion to the face. The original rim and counters stay open.
        layer = Image.new('RGBA',SIZE)
        brush = ImageDraw.Draw(layer)
        phase = tau*t
        for i,(x,y) in enumerate(letters):
            u = (t+i*.381966)%1
            if world in ('fathom','abyss'):
                for a in range(x,x+17):
                    b = y+17+round(3*sin(a*.16+phase))
                    brush.line((a,b,a,y+29),mid,1)
                    brush.point((a,b),light)
                    if (a+i)%8==0:
                        brush.point((a,y+29-round(12*u)),accent)
            elif world in ('core','glassmelt','delves','dark_realm'):
                for k in range(2):
                    a = x+2+k*12
                    path = [(a,y),(a+1,y+9),(a-1,y+15),(a+1,y+19),(a,y+29)]
                    brush.line(path,dark,2)
                    brush.line(path,accent if u<.6 else mid)
                    brush.line((a,y+round(u*26),a,y+round(u*26)+3),light)
            elif world in ('overworld','twilight_forest','prehistory','biter_dimension'):
                for a in range(x,x+17):
                    h = 3+round(2*sin(a*.9+phase))
                    brush.line((a,y,a,y+h),accent)
                    brush.point((a,y+h+1),dark)
                brush.line((x+2,y,x+2,y+8+round(5*sin(phase+i))),accent,2)
            elif world in ('factory','stillwork','dungeon','emporium','house_of_boul'):
                for b in (y+3,y+26):
                    brush.line((x,b,x+16,b),dark)
                    a = x+round(16*u)
                    brush.line((a-2,b,a+2,b),accent,2)
                    for a in (x+2,x+14):
                        brush.point((a,b),light)
            elif world in ('the_quiet','otherside','strikefields') or motif=='pulse':
                b = y+round(28*u)
                brush.line((x,b,x+16,b),accent,2)
                brush.line((x+2,y+1,x+2,b),accent)
                brush.line((x+14,y+28,x+14,b),light)
            elif world in ('long_noon','the_sift'):
                for j in range(9):
                    a = x+(j*7)%17
                    b = y+round(28*((u+j*.17)%1))
                    brush.line((a,b,a+2,b),light,2)
            else:
                for j in range(3):
                    b = y+round(26*((u+j/3)%1))
                    a = x+2+6*j
                    brush.line((a-1,b,a+1,b),light)
                    brush.line((a,b-1,a,b+1),accent)
        # Preserve a pixel of bevel around each stroke.
        layer.putalpha(Image.composite(layer.getchannel('A'),Image.new('L',SIZE),interior).point(
            lambda value: round(value*.72)))
        im.alpha_composite(layer)

    def scenery(t):
        phase = tau*t
        if world=='welkin':
            sky(t)
            return
        for side in (() if world=='undergarden' else (-1,1)):
            x = 160+side*(150-left)
            bob = round(2*sin(phase+side))
            if motif=='wave':
                x += 2*bob
            landmark(x,21+(bob if motif=='wave' else 0),
                     (13 if side<0 else 10)+(bob if motif=='flame' else 0))
            if world=='stillwork':
                end = (x-side*18+round(8*sin(phase+side*.63)),16+round(3*sin(phase+side*.63)**2))
                d.line([(x-side*18,1),end],light,2)
                glow(*end,5,'#ffbf60')
            elif world=='factory':
                for j in range(3):
                    u = (t+j/3+side*.11)%1
                    box(x-2+round(8*u),round(9-10*u),3+round(4*u+j),3,mid)
            elif world=='strikefields':
                glow(x-side*(12+frame*2),16+bob,4,accent)
                if (frame+side*5)%12 in (0,1,4):
                    a = x-side*28
                    d.line([(a,0),(a-6,9),(a+2,9),(a-5,21)],light,3)
                    glow(a-5,20,8,accent)
            elif world=='house_of_boul':
                for j in range(14):
                    box(x+j*side,3+round(2*sin(phase-j*.5)),1,6-j//5,mid)
            elif world=='dungeon':
                box(x-side*19,12,3,9,dark)
                glow(x-side*19+bob,10,7,accent)
                box(x-side*19+bob,round(10-10*((t+.21*side)%1)),2,3,light)
            elif world=='biter_dimension':
                for j in range(4):
                    a = x-side*(19+j*8)
                    h = 5+round(3*sin(phase+j+side*.4))
                    d.polygon([(a,20),(a+6,20),(a+3,20-h)],accent)

        if world=='the_nether':
            fissures(t)
        if world in ('fathom','abyss'):
            for a in range(left+5,315-left):
                y = 17+round(2*sin(a*.17+phase*(1 if world=='fathom' else -1)))
                box(a,y,1,3,mid)
                box(a,y,1,1,light)
        if world=='otherside':
            for j in range(19):
                h = 2+round(11*(.5+.5*sin(phase+j*.53))**3)
                box(left+22+7*j,19-h,3,h,mid)
                box(left+22+7*j,18-h,3,2,light)
        if world=='the_quiet':
            for a in range(left+24,296-left):
                distance = abs(a-160)
                peak = max(0,1-abs(distance-(120-left)*t)/18)
                y = 14+round(6*peak*sin(a*.65))
                box(a,y,1,2,accent)
        if world=='moon':
            a = 160+round(32*sin(phase))
            box(112+frame*4,3,3,2,light)
            d.ellipse((a-7,3,a+7,17),accent)
            d.ellipse((a-3,2,a+9,16),INK)
        if world=='prehistory':
            for j in range(3):
                x = left+round((320-2*left)*((t+j/3)%1))
                y = 10+j*3
                h = round(4*sin(phase*3+j))
                d.line([(x-8,y-h),(x,y),(x+8,y-h)],accent,2)

        for i in range(16):
            u = (t+i*.381966)%1
            a = left+round((i+.5)*(320-2*left)/16)
            b = round(19-20*u)
            sway = round(4*sin(phase+i))
            if world=='undergarden':
                # Spores lift from the caps and fade at the top of the canopy.
                a += sway
                b = round(24-26*u)
                if .08<u<.87:
                    glow(a,b,4+round(3*sin(u*3.14)),accent if i%3 else light)
                else:
                    box(a,b,1,1,light)
            elif world in ('overworld','twilight_forest'):
                if world=='overworld':
                    box(a+sway,19-b,2+abs(sway),2,accent if i%2 else '#efb845')
                else:
                    glow(a+sway,11+round(6*sin(phase+2*i)),2+abs(sway),light)
            elif world in ('the_nether','glassmelt','core'):
                if world=='glassmelt':
                    d.line([(a,18-b),(a+sway,14-b)],accent,2)
                elif world=='core':
                    glow(a,17-round(5+5*sin(phase+i)),4,accent)
                else:
                    box(a+sway,b,1,2,accent)
            elif world in ('the_end','dark_realm','pocket_dimension'):
                x = 160+round((136-left)*sin(phase+i*2.4))
                y = 11+round(7*sin(phase*(2 if world=='pocket_dimension' else 1)+i*2.4+1.57))
                if world=='dark_realm':
                    x,y = a+sway,19-b
                d.rectangle((x-2,y-2,x+2,y+2),outline=accent if i%2 else mid)
            elif world in ('abyss','fathom'):
                r = 1+i%3
                if world=='abyss':
                    b = 19-b
                d.ellipse((a+sway-r,b-r,a+sway+r,b+r),outline=accent)
            elif world=='long_noon':
                box(left+round((320-2*left)*u),8+i%11,4+i%7,1,mid)
            elif world in ('delves','emporium','the_sift'):
                if world=='the_sift':
                    box(a+sway,19-b,2,2,light if i%2 else mid)
                elif world=='delves':
                    x = min(floor,key=lambda v:abs(v-a))
                    box(x,floor[x]+round(14*u*u),2,3,accent)
                else:
                    w = 1+abs(sway)
                    box(a-w//2,14-round(10*4*u*(1-u)),w,6,mid)
                    box(a-w//2,14-round(10*4*u*(1-u)),1,5,light)
            elif world=='the_aether':
                for j in range(5):
                    box(a+j+sway,19-b-j,2,1+j//2,light)
            elif motif=='pulse' and world.startswith(('cyberspace','public_')):
                y = 5+4*(i%4)
                x = left+round((320-2*left)*(u if world.startswith('public') else 1-u))
                box(x,y,9,1,mid)
                box(x,y-1,3,3,light)
            elif world=='deep_space':
                x = left+round((320-2*left)*u)
                d.line([(x,3+i%13),(x+8,6+i%13)],mid)
                box(x+8,6+i%13,2,2,light)

    for frame in range(FRAMES):
        im = Image.new('RGBA',SIZE) if world=='welkin' else base.copy()
        d = ImageDraw.Draw(im)
        if world=='undergarden':
            garden(frame/FRAMES)
        elif world not in ('welkin','the_nether'):
            inlay(frame/FRAMES)
        scenery(frame/FRAMES)
        sheet.paste(caption,(0,frame*FRAME_HEIGHT))
        sheet.paste(im,(0,frame*FRAME_HEIGHT+HEADER))
    return sheet


if __name__ == '__main__':
    for line in WORLDS.strip().splitlines():
        fields = line.split()
        path = OUT / (fields[0].replace(':','/')+'.png')
        path.parent.mkdir(parents=True,exist_ok=True)
        logo(*fields).save(path)
