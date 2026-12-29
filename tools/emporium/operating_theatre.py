"""Original pixel plates for Meatboy's clinical folio and the appendage model."""
from pathlib import Path
from random import Random
from math import cos, sin, pi
from PIL import Image, ImageDraw

BASE=Path(__file__).resolve().parents[2]/'mods'
GUI=BASE/'exile-legends/src/main/resources/assets/exile_legends/textures/gui'
BODY=BASE/'exile-core/src/main/resources/assets/exile_core/textures/entity'
INK='#462735'
GOLD='#d7a35b'
SEPIA='#885132'
TEAL='#184b47'
PALE='#ffedbd'
RED='#973539'

def diamond(d,x,y,r,col):
    d.polygon([(x,y-r),(x+r,y),(x,y+r),(x-r,y)],col)

def record():
    im=Image.new('RGBA',(480,280))
    d=ImageDraw.Draw(im)
    rng=Random(18436)
    for pad,col in [(0,'#251828'),(2,'#855034'),(3,'#f6cf80'),(5,'#472030'),(8,'#a5523e'),(9,'#ffd88e'),(10,'#d29962')]:
        d.rounded_rectangle((pad,pad,479-pad,279-pad),max(1,10-pad),col)
    for y in range(11,269):
        for x in range(11,469):
            edge=max(0,19-min(469-x,x-11,y-11,269-y))
            k=rng.randrange(-5,6)-edge+int(3*sin(x*.1)+2*sin(y*.2))
            d.point((x,y),(247+k,224+k,178+k))
    for x in range(12,468,4):
        for y in [6,273]: d.point((x,y),GOLD)
    for p,c in [(15,'#a56740'),(17,'#d1a063')]:
        d.rectangle((p,p,479-p,279-p),outline=c)
    for y in (16,263):
        for x in (16,463):
            diamond(d,x,y,9,INK)
            diamond(d,x,y,7,GOLD)
            diamond(d,x,y,5,RED)
            d.line((x-3,y,x+3,y),PALE);d.line((x,y-3,x,y+3),PALE)
    # Ruled enamel nameplate with clipped ends and gilded finials.
    for i,c in enumerate([INK,GOLD,TEAL]):
        d.polygon([(119+i,21+i),(361-i,21+i),(372-i,34),(361-i,47-i),(119+i,47-i),(108+i,34)],c)
    for x in [129,351]:
        diamond(d,x,34,5,GOLD)
        diamond(d,x,34,2,TEAL)
    for x in [100,380]:
        d.line((x-5,34,x+5,34),SEPIA)
        diamond(d,x,34,4,SEPIA)
    # Twin brass fish, the attending witnesses.
    for sign in (-1,1):
        def fish(points): return [(240+sign*(x+124),y) for x,y in points]
        d.polygon(fish([(38,39),(31,34),(36,29),(43,29),(52,34),(58,30),(58,38),(52,35),(45,39)]),TEAL)
        d.line(fish([(35,34),(41,31),(45,32),(49,34),(42,37),(38,37)]),GOLD,1)
        d.point(fish([(36,33)])[0],PALE)
        d.line(fish([(41,33),(44,34),(41,35)]),PALE,1)
        d.polygon(fish([(39,28),(45,26),(48,29)]),TEAL)
        d.polygon(fish([(39,40),(43,42),(46,39)]),TEAL)
    return im

def plates():
    atlas=Image.new('RGBA',(96*4,96*5))
    for n in range(20):
        im=Image.new('RGBA',(96,96))
        d=ImageDraw.Draw(im)
        rng=Random(n+71)
        for p,col in [(1,INK),(2,GOLD),(4,TEAL),(7,'#a77742'),(8,PALE),(10,'#e8c78e')]:
            d.ellipse((p,p,95-p,95-p),col)
        for i in range(72):
            t=i*pi/36
            x,y=int(48+42*cos(t)),int(48+42*sin(t))
            if i%9==0: diamond(d,x,y,2,GOLD)
            else: d.point((x,y),GOLD)
        for x in range(11,85):
            for y in range(11,85):
                if (x-47)**2+(y-47)**2<37**2 and rng.random()<.135:
                    d.point((x,y),'#d7b378' if (x+y)%3 else '#f5d99b')
        def poly(points,col):
            d.polygon(points,col,outline=INK,width=2)
        def dot(x,y,r,col,edge=INK):
            d.ellipse((x-r,y-r,x+r,y+r),col,outline=edge)
        def path(points,w,col):
            d.line(points,INK,w+3,joint='curve')
            d.line(points,col,w,joint='curve')
        if n in (0,1,2,3):
            # Optics on a curled nerve.
            color=['#198b81','#d69234','#926a9d','#bd4243'][n]
            path([(41,57),(40,68),(51,74),(61,71),(67,65)],4,'#b35942')
            d.ellipse((20,24,75,66),'#f9e6b6',outline=INK,width=2)
            for i in range(5):
                d.line((23+i,39+i*4,31+i,42+i*3,35,46),RED)
                d.line((71-i,37+i*5,59,44+i),RED)
            dot(48,44,19,color); dot(48,44,15,color,PALE)
            for k in range(18):
                t=k*pi/9
                d.line((48+10*cos(t),44+10*sin(t),48+14*cos(t),44+14*sin(t)),INK)
            dot(48,44,9,INK);dot(43,39,4,PALE,PALE);dot(52,49,1,PALE,PALE)
            for x in range(29,70,7):d.line((x,26+abs(48-x)//3,x-3,18+abs(48-x)//3),INK,2)
        elif 4<=n<=6:
            col,shade=[('#fff0ba','#ae6738'),('#bb96d6','#65438b'),('#df6562','#923044')][n-4]
            for side in [-1,1]:
                def pts(row):return [(48+side*x,y) for x,y in row]
                for j in range(6):
                    x=8+3*j
                    poly(pts([(3,51),(x,39),(x+5,29),(x+7,34),(x+8,50),(x+3,71-j*5),(x,55),(5,58)]),shade)
                    d.line(pts([(x+3,40),(x+3,61-j*4)]),col,2)
                poly(pts([(1,53),(12,32),(22,28),(29,21),(30,38),(20,46),(11,47),(5,58)]),col)
                for x in (11,16,21,26):dot(48+side*x,48-(x-5)//2,2,PALE)
            diamond(d,48,53,10,INK); diamond(d,48,53,7,RED);diamond(d,48,53,3,GOLD)
        elif 7<=n<=9:
            pts=[(25,26),(28,39),(22,51),(27,65),(43,72),(60,69),(69,55),(65,43),(55,39),(47,45),(49,52)]
            for i in range(10):
                path(pts[i:i+2],max(2,16-i),['#b74d36','#348778','#c79356'][n-7] if i%2==0 else INK)
                d.line(pts[i:i+2],GOLD,1)
            if n==7:poly([(43,51),(46,43),(52,38),(51,49),(57,44),(56,54),(49,59)],'#e75a26')
            else:dot(49,52,4,GOLD)
        elif n==10:
            pts=[(33,22),(33,36),(39,48),(35,63),(44,72),(59,72),(69,62),(68,50),(61,46),(55,51),(57,57)]
            for i in range(10):
                path(pts[i:i+2],max(3,20-2*i),'#94406c')
                d.line(pts[i:i+2],'#ee9390',2)
            for i,(x,y) in enumerate([(27,25),(27,34),(30,43),(32,51),(30,60),(34,69),(40,74),(50,75),(59,73),(67,65)]):
                dot(x,y,4 if i<6 else 3,'#ffbd91');dot(x,y,1,RED)
        elif n==11:
            poly([(32,74),(38,57),(25,46),(19,34),(22,23),(33,31),(42,45),(47,41),(46,34),(56,21),(69,20),(61,34),(63,46),(55,58),(48,61),(46,77)],'#c84938')
            d.line((26,30,30,40,39,48),GOLD,3);d.line((63,24,53,34,56,42,50,52),GOLD,3)
            dot(44,57,5,'#f19243')
        elif n in (12,13,17):
            col={12:'#88a849',13:'#268a86',17:'#d18965'}[n]
            path([(36,23),(53,36),(39,55),(49,62)],14,col)
            dot(53,36,9,col)
            for i in range(-2,3):
                x=50+9*i;y=75-abs(i)*4
                if n==13:poly([(42,55),(x-5,y),(x+4,y),(54,60)],col)
                else:path([(48,59),(x,y)],4,col);dot(x,y,4,'#f5aa4c')
        elif n==14:
            for i in range(12):
                t=i*pi/6
                path([(48,48),(48+27*cos(t),48+27*sin(t))],7,'#b77530')
            for r,c in [(25,GOLD),(21,TEAL),(13,GOLD),(7,INK),(4,PALE)]:dot(48,48,r,c)
        elif n==16:
            path([(37,71),(44,51),(36,41)],17,'#b96855')
            for i in range(5):path([(36+i*3,43),(21+i*10,29-abs(i-2)*2)],5,'#e89569')
            dot(41,43,10,'#cb795a')
        else:
            for x,y in [(35,25),(49,19),(61,26)]:path([(49,47),(x,y)],6,TEAL)
            poly([(48,75),(26,53),(23,39),(31,30),(42,32),(48,40),(55,31),(65,31),(74,39),(73,53)],'#af3244')
            d.line((27,43,35,38,41,40),'#ffaf7e',3)
            d.line((49,71,52,51,66,37),INK,2)
        atlas.alpha_composite(im,(n%4*96,n//4*96))
    return atlas

def bodies():
    im=Image.new("RGBA",(192,64))
    d=ImageDraw.Draw(im)
    for i,(iris,shades,tail) in enumerate([
        ('#f6c64a',['#774336','#b4814b','#edd08b','#ffedc0'],['#7e2731','#cb4927','#ffbb34']),
        ('#c974f7',['#372549','#673b81','#a680ce','#f6c8fe'],['#124541','#247569','#9ccc77']),
        ('#f96450',['#491d40','#8c294d','#d45262','#ffbe7a'],['#3e2338','#db9642','#ffda80'])]):
        u=64*i
        d.rectangle((u,0,u+63,63),INK)
        for j,row in enumerate(['01310','13231','01310']):
            for k,c in enumerate(row):d.point((u+1+k,1+j),[INK,PALE,'#150e24',iris][int(c)])
        d.rectangle((u,5,u+9,9),GOLD)
        for x in range(64):
            for y in range(10,50):
                c=shades[(x%8)//2] if y>=30 else shades[(y+x//5)%4]
                if y>=30 and x%8 in (0,4,7):c=shades[0]
                if y>=30 and y%7==0 and x%8 in (2,3):c=shades[3]
                if i==1 and y>=30 and (x+y*2)%13==0:c='#ffe8a3'
                d.point((u+x,y),c)
            for y in range(51,64):
                d.point((u+x,y),tail[2 if y>=59 else 0 if (x//16)%2 else 1 if y%4 else 2])
        d.rectangle((u+24,13,u+26,15),PALE)
    return im

if __name__=='__main__':
    GUI.mkdir(parents=True,exist_ok=True)
    BODY.mkdir(parents=True,exist_ok=True)
    record().save(GUI/'surgical_record.png')
    plates().save(GUI/'specimen_plates.png')
    bodies().save(BODY/'appendages.png')
