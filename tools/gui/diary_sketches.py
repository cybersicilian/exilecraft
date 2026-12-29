"""Original Diary marginalia. One unit is one Ledger pixel. Keep silhouettes clear at native scale."""
from math import cos, sin, pi
from pathlib import Path
from random import Random
from PIL import Image, ImageDraw

DEST = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/sprites/ledger/diary/sketch"
K, B, L, F = "#493322ea", "#784729d0", "#92532690", "#81563053"
P, W, H, A, R, G = "#eddcb9d8", "#fff0cddd", "#c98d42a0", "#86644878", "#a34229c4", "#466b62bb"


def line(*xy, c=K):
    pen.line(xy, fill=c)


def poly(fill, *xy, edge=K):
    pen.polygon(xy, fill=fill, outline=edge)


def oval(x, y, rx, ry, fill=None, edge=K):
    pen.ellipse((x-rx,y-ry,x+rx,y+ry), fill, edge)


def ring(x, y, rx, ry, start=0, end=360, c=K):
    pen.arc((x-rx,y-ry,x+rx,y+ry), start, end, c)


def shade(x, y, w, h=3):
    for _ in range(w):
        a=x+rng.randrange(-w,w)
        b=y+rng.randrange(-h,h+1)
        line(a,b,min(x+w,a+rng.randrange(3,17)),b,c=rng.choice((F,F,L)))


def sparkle(x,y,s=3):
    line(x-s,y,x+s,y,c=L)
    line(x,y-s,x,y+s,c=B)


def wheat(x,y,sign=1):
    line(x,y,x+sign*13,y-9,x+sign*35,y-25,c=B)
    for i in range(6):
        a,b=x+sign*(12+4*i),y-8-i*3
        for j in (-1,1):
            u,v=a+sign*(4+j*3),b-2+j*4
            poly(H,a,b,a+sign,b+j*3,u,v,a+sign*4,b-1,edge=L)
            line(u,v,u+4*sign,v-3,c=F)


def steam(x,y):
    line(x,y,x+2,y-4,x-2,y-10,x,y-14,c=L)
    line(x+4,y-4,x+2,y-9,x+5,y-14,c=F)


def cup(x,y):
    oval(x+10,y-9,5,5,None,B)
    oval(x+10,y-9,3,3,None,B)
    poly(P,x-10,y-16,x+10,y-16,x+7,y,x-6,y)
    oval(x,y-16,10,3,W)
    oval(x,y-15,8,1,B,B)
    for i in range(5):
        line(x+8-i,y-12,x+5-i,y-2,c=L)
    line(x-8,y-9,x+7,y-8,c=G)
    steam(x,y-20)


def pie():
    shade(93,47,70)
    wheat(60,49,-1)
    cup(145,43)
    poly(A,43,31,123,31,117,45,105,49,63,49,51,45)
    for x in range(51,117,3):
        line(x,42,x+3,46,c=B)
    oval(83,32,42,12,H)
    oval(83,30,40,11,P)
    oval(83,29,36,10,H,B)
    for x in range(-38,39,4):
        y=30+int(11*(1-(x/40)**2)**.5)
        line(83+x,y-2,84+x,y+1,86+x,y,c=B)
    for i in range(5):
        x=66+8*i
        line(x,26,x+3,29,x+2,31,c=B)
        line(x+1,25,x+4,28,c=W)
    for i in range(42):
        pen.point((rng.randrange(57,108),rng.randrange(25,36)),L)
    for x in (69,82,95):
        steam(x,19)
    poly(P,116,51,130,47,159,45,151,49,131,50)
    poly(B,102,54,104,51,121,49,120,53)
    line(106,52,113,51,c=W)


def door(x,y,w,h):
    poly(H,x,y,x,y-h,x+w,y-h,x+w,y)
    for i in range(3,w-1,5):
        line(x+i,y-h+1,x+i,y-1,c=B)
        line(x+i+2,y-h+2,x+i+2,y-h+6,c=L)
    for a in (y-h+5,y-5):
        line(x,a,x+w//3,a,c=K)
        line(x+1,a+1,x+w//3-2,a+1,c=K)
    oval(x+w-5,y-h//2,2,2,R)
    line(x-3,y,x-3,y-h-3,x+w+3,y-h-3,x+w+3,y,c=B)
    line(x-2,y-h-2,x+w+2,y-h-2,c=L)


def sack(x,y):
    poly(P,x-11,y,x-13,y-6,x-11,y-16,x-4,y-23,x-7,y-26,x+6,y-26,x+3,y-23,x+10,y-15,x+12,y-4,x+9,y)
    for i in range(4):
        line(x+7,y-14+i*3,x+4,y-9+i*2,c=L)
    line(x-5,y-23,x+5,y-24,x+9,y-21,c=R)
    line(x-5,y-22,x+4,y-23,c=R)
    line(x-4,y-6,x+2,y-16,c=B)
    for i in range(3):
        line(x-3+i*2,y-10-i*3,x-6+i*2,y-12-i*3,c=B)
        line(x-3+i*2,y-10-i*3,x+i*2,y-10-i*3,c=B)


def doors():
    shade(95,52,76)
    for y in (12,20,28,36,44):
        for x in range(18+y%3*6,167,19):
            line(x,y,x+14,y,x+14,y-5,c=F)
    door(39,50,31,41)
    poly(P,46,14,62,14,62,25,46,25)
    line(54,14,54,25,c=B)
    line(46,20,62,20,c=B)
    door(108,50,21,17)
    line(88,29,154,29,150,32,89,32,88,29,c=K)
    line(89,30,151,30,c=B)
    sack(112,28)
    for x in [94,134,145]:
        oval(x,22,5,6,P)
        line(x-3,16,x+3,16,c=G)
        line(x-2,18,x-3,22,c=W)
    sack(84,52)
    for y in [53,56]:
        line(28,y,68,y-1,75,y,c=L)
    line(160,5,160,47,137,47,c=L)


def shell():
    shade(98,50,66)
    poly(P,22,43,65,28,152,28,173,40,130,55,83,51,58,56)
    for d in [0,3,6]:
        line(27+d,43,58,53-d,88,48-d,129,52-d,165-d,40,c=G if d==3 else L)
    for x in range(32,61,4):
        line(x,46+(x-32)//3,x-5,48+(x-32)//3,c=B)
    for i in range(11):
        x=96+round(42*sin((i-5)*.26))
        y=31-round(20*cos((i-5)*.26))
        oval(x,y,7,7,P,B)
        poly(P,x-5,y,x+5,y,102,48,90,48,edge=P)
    for i in range(-5,6):
        x=96+round(42*sin(i*.26))
        y=31-round(20*cos(i*.26))
        line(96+i,47,x,y-5,c=B)
        line(97+i,45,x+2,y-3,c=L)
    ring(96,25,46,24,4,175)
    for a in range(3):
        ring(96,28,37-a*4,16-a*2,8,172,L)
    for _ in range(85):
        x=rng.randint(76,116)
        y=37-rng.randrange(1,12-abs(x-96)//2)
        oval(x,y,1,1,W,rng.choice([W,L,P]))
    for x,y in [(37,37),(52,32),(146,42),(155,35)]:
        poly(W,x-3,y,x,y-4,x+4,y-1,x+1,y+2,edge=B)
    sparkle(130,9)
    sparkle(60,12,2)


def forge():
    shade(96,49,70)
    poly(H,65,35,108,35,112,51,104,54,70,53,63,50)
    for x in range(67,105,4):
        line(x,41,x+1,51,c=B)
    poly(A,29,17,62,17,62,13,126,13,126,23,105,25,96,32,112,38,111,41,59,41,60,38,76,32,66,26,48,25,34,21)
    line(30,18,57,20,61,17,123,17,c=W)
    line(65,21,120,21,c=K)
    for x in range(77,99,3):
        line(x,24,x-7,36,c=B)
    line(72,40,106,40,c=K)
    poly(H,112,47,158,11,161,14,116,51)
    poly(A,134,10,145,3,162,23,151,32,142,22)
    line(136,11,142,8,158,26,c=W)
    line(142,15,151,8,c=B)
    for i in [0,3,6]:
        line(141+i,19+i,148+i,12+i,c=B)
    for x,y in [(127,10),(119,5),(129,33),(43,34)]:
        sparkle(x,y)
    for x,y in [(42,48),(53,53),(49,44)]:
        line(x,y,x+7,y-9,x+9,y-8,x+5,y-11,c=K)


def water():
    for i in range(38):
        x=rng.randint(9,159)
        y=rng.randrange(44,58)
        line(x,y,x+rng.randrange(3,22),y,c=rng.choice([G,F,L]))
    for x,d in [(20,1),(174,-1)]:
        for i in range(4):
            a=x+i*d*4
            h=rng.randrange(15,39)
            line(a,48,a-d*5,48-h,c=B)
            line(a,48,a+6*d,32,c=G)
            if i%2==0:
                oval(a-d*5,45-h,1,5,H,B)


def fish():
    water()
    poly(G,40,15,67,25,83,17,96,15,107,8,112,16,127,20,148,28,150,33,134,39,113,41,96,48,96,40,75,36,65,31,40,41,47,27)
    poly(P,67,29,109,31,132,34,147,32,132,38,100,39,80,35,edge=L)
    for x in range(71,122,5):
        for y in range(22+(x%3),32,4):
            ring(x,y,3,2,270,85,B)
    for y in range(19,38,4):
        line(45,y,63,28,c=B)
    ring(136,27,12,12,115,214)
    ring(139,27,12,12,119,216,B)
    poly(H,112,30,96,34,103,40,edge=B)
    oval(136,26,3,3,W)
    oval(137,26,1,1,K)
    line(142,32,149,30)
    line(151,5,151,31,155,31,156,27,c=B)
    oval(151,15,3,6,P)
    pen.pieslice((148,9,154,21),180,360,R,B)
    for x,y in [(54,9),(127,10),(132,5)]:
        oval(x,y,2,2,None,L)


def bell():
    shade(97,52,79)
    for x,y in [(20,21),(30,13),(155,22),(174,16)]:
        line(x-5,y-2,x,y,x+4,y-3,c=B)
    for x in (54,128):
        poly(H,x,51,x,8,x+8,8,x+8,52)
        line(x+3,14,x+3,49,c=L)
        line(x+6,31,x+6,50,c=B)
    poly(H,42,6,149,6,149,12,42,12)
    line(46,9,110,9,c=L)
    for x in [58,132]:
        oval(x,9,1,1,K)
    poly(A,62,23,73,13,80,13,62,30)
    poly(A,128,23,117,13,110,13,128,30)
    oval(95,15,4,5,P)
    poly(H,71,41,78,34,81,23,87,17,103,17,109,23,112,34,119,41,118,44,72,44)
    for x in range(98,106,2):
        line(x,19,x+6,36,c=B)
    line(89,20,85,25,82,35,c=W)
    line(77,37,114,37,c=B)
    oval(95,43,24,3,A)
    oval(95,46,4,4,K)
    line(120,12,120,46,124,51,c=B)
    for x,start in [(72,125),(118,315)]:
        for r in [5,9]:
            ring(x,34,r,r,start,start+89,B)


def chalk():
    shade(90,52,66)
    door(65,51,51,33)
    for y in range(18,51,7):
        for x in (41,120):
            line(x,y,x+19,y,c=L)
            line(x+y%3*5,y,x+y%3*5,y+6,c=F)
    poly(A,48,4,136,4,136,16,48,16)
    pen.rectangle((53,6,131,14),fill=B)
    # Chalk marks, a little sun over the hills and a house with smoke curling from its chimney.
    line(55,13,62,8,68,13,72,10,75,13,c=W)
    oval(67,8,1,1,W,W)
    line(79,10,84,7,89,10,88,10,88,13,80,13,80,10,c=W)
    line(83,13,83,11,85,11,85,13,c=W)
    line(87,8,87,6,90,6,c=W)
    for x in (96,102,109):
        line(x,13,x,7,x-2,10,x+2,10,x,7,c=W)
        line(x-2,12,x+2,12,c=W)
    line(114,9,117,10,119,8,122,10,127,7,c=W)
    for x in (77,98):
        poly(P,x,22,x+8,22,x+8,30,x,30)
        line(x+4,22,x+4,30,c=B)
        line(x,26,x+8,26,c=B)
    poly(W,119,49,153,36,157,42,121,55)
    oval(120,52,2,3,P)
    for x,y in [(130,54),(145,49),(138,53),(159,45),(136,50)]:
        oval(x,y,2,1,W,L)
    wheat(50,51,-1)


def sheep():
    shade(98,52,77)
    for x in [67,80,102,116]:
        poly(A,x,37,x+5,37,x+3,51,x,51)
        line(x,49,x+3,49)
    for x,y in [(62,27),(69,19),(78,15),(89,14),(98,15),(109,17),(116,23),(111,34),(103,39),(92,41),(81,39),(72,39),(63,35)]:
        oval(x,y,8,6,P,B)
    oval(89,28,29,13,P,P)
    for i in range(16):
        x,y=rng.randrange(69,109),rng.randrange(20,38)
        ring(x,y,4,3,30,190,L)
    poly(A,108,19,98,21,92,26,101,27,109,23)
    poly(A,123,19,137,22,142,27,132,27,123,24)
    oval(116,27,12,12,A)
    for x in [108,114,121]:
        oval(x,17,5,4,W,B)
    for x in (110,122):
        oval(x,26,1,1,K)
    line(113,32,116,34,119,32)
    line(116,34,116,36,c=B)
    ring(151,14,8,9,172,370)
    line(159,14,153,54,151,54,157,14,c=B)
    for x in (23,34,48,136):
        line(x,45,x+5,50,x+7,39,c=G)
        line(x+5,50,x+12,44,c=G)


def night():
    oval(143,14,10,10,H,B)
    oval(147,11,9,9,P,P)
    for x,y in [(24,18),(42,31),(62,15),(156,29),(36,8),(125,22),(171,19),(54,37)]:
        sparkle(x,y,2)
    shade(92,53,72)


def lantern():
    night()
    ring(92,11,10,8,170,370)
    poly(A,66,21,76,16,79,10,105,10,109,16,118,21,118,24,66,24)
    for x in range(81,104,4):
        line(x,12,x,15)
    poly(P,71,24,113,24,108,49,76,49)
    for x,d in [(74,1),(110,-1),(81,1),(103,-1)]:
        line(x,25,x+d*4,48,c=B)
    poly(H,92,46,87,43,86,39,91,34,92,29,98,39,97,44,edge=R)
    line(91,44,93,39,94,44,c=W)
    poly(A,72,48,112,48,117,53,67,53)
    for x in (51,60,69,121,135):
        line(x,42,x-4,46,c=L)


def pick():
    shade(90,51,71)
    for a,b in [(29,47),(56,49),(85,47),(121,51),(140,46)]:
        poly(A,a-12,b,a-7,b-7,a+2,b-10,a+10,b-6,a+11,b,a+3,b+3)
        line(a-7,b-7,a+2,b-5,a+10,b-6,c=B)
        line(a+2,b-5,a+3,b+3,c=B)
        for x in range(a+5,a+10,2):
            line(x,b-5,x+1,b-1,c=B)
    poly(H,46,49,117,7,121,12,51,55)
    line(48,50,118,9,c=W)
    poly(A,69,5,94,6,110,10,121,18,131,29,137,40,119,26,100,16,85,10)
    line(78,7,94,8,111,14,125,24,c=W)
    poly(H,100,16,107,7,116,11,109,21)
    for x in (58,62,66):
        line(x,43,x+4,49,c=B)
    for x,y in [(147,19),(43,28),(79,18)]:
        sparkle(x,y)


def quill():
    shade(95,50,66)
    poly(P,32,44,51,11,91,15,128,11,145,45,89,52)
    line(34,41,88,48,142,42,c=B)
    line(91,15,88,48,c=B)
    for y in range(18,40,4):
        x=56-(y-18)//2
        line(x,y,x+10,y+1,x+11,y,x+14,y+2,82,y+3,c=L)
        line(96,y+3,124,y,c=L)
    line(103,31,100,39,108,37,101,38,113,29,113,35,120,32,c=R)
    poly(G,127,47,125,39,132,35,131,31,146,31,145,35,152,39,150,47)
    oval(139,31,8,2,P)
    oval(139,31,5,1,K)
    poly(P,134,29,130,16,120,8,110,6,97,4,104,11,110,17,120,18,116,21,127,24)
    line(102,6,126,21,139,32,c=B)
    for i in range(5):
        line(109+i*4,8+i*2,114+i*4,14+i*2,c=L)


def boat():
    water()
    poly(H,41,35,94,40,154,31,141,45,66,49,50,45)
    line(49,39,86,44,147,36,c=B)
    line(95,39,95,3,96,3,96,38)
    poly(P,91,7,90,35,52,31)
    poly(P,99,6,111,22,137,30,100,34)
    for x in range(57,84,4):
        line(x,30,x+7,27,c=L)
    line(103,31,105,19,116,27,c=L)
    poly(R,95,2,114,5,95,9)
    for x,y in [(43,12),(137,11),(151,16)]:
        line(x-4,y-2,x,y,x+4,y-3,c=B)


def stars():
    night()
    oval(88,33,45,19,P)
    oval(88,32,41,17,H,B)
    oval(88,32,36,14,"#435755cf",K)
    pts=[(66,35),(73,31),(77,25),(84,31),(96,30),(105,34),(102,40),(93,39),(96,30)]
    pen.line(pts,fill=W)
    for x,y in pts:
        oval(x,y,1,1,W,W)
    for i in range(27):
        pen.point((rng.randint(63,112),rng.randint(26,38)),W)
    oval(139,38,6,7,P)
    line(137,44,130,55,133,55,141,44)


def bird():
    shade(90,50,56)
    steam(125,21)
    poly(A,52,46,140,46,145,51,48,51)
    line(81,36,78,46,86,46)
    line(102,37,104,46,112,46)
    poly(H,74,32,45,16,42,21,59,37,72,38,84,43,102,42,113,35,120,25,131,22,117,17,104,13,93,25,75,24)
    oval(108,18,10,10,H)
    oval(111,16,3,3,W)
    oval(112,16,1,1,K)
    poly(P,61,27,79,29,92,24,100,29,91,37,78,36)
    for r in (2,6):
        oval(87,31,r,r,None,B)
    for a in range(0,360,45):
        x,y=cos(a*pi/180),sin(a*pi/180)
        line(87+int(4*x),31+int(4*y),87+int(8*x),31+int(8*y),c=B)
    for i in (0,1):
        line(65,32+i*3,48,21+i*4,c=B)
    ring(108,9,6,5,180,360)
    for x,y in [(33,26),(145,29),(154,22)]:
        sparkle(x,y)


def bread():
    shade(92,51,65)
    cup(141,44)
    oval(77,33,41,16,H)
    ring(77,30,39,14,180,355,W)
    for x in range(53,112,13):
        poly(P,x,31,x+3,23,x+9,20,x+4,27,edge=B)
    for _ in range(42):
        x=rng.randrange(49,103)
        y=rng.randrange(35,44)
        line(x,y,x+3,y-2,c=L)
    for x in [91,100]:
        oval(x,40,14,12,H)
        oval(x,40,11,10,P,B)
        for i in range(11):
            pen.point((rng.randint(x-8,x+8),rng.randrange(34,47)),L)
    wheat(63,53,-1)


def pod():
    shade(96,51,72)
    poly(A,39,25,54,11,129,11,149,25,149,41,133,50,53,50,39,42)
    poly(P,46,26,57,15,126,15,141,26,137,34,50,34)
    poly(G,55,26,60,19,124,19,134,26,131,29,57,29)
    for x in (61,68,75,82,89,96):
        line(x,22,x+2,27,c=W)
    for x in (52,124):
        poly(H,x,14,x+7,14,x+7,48,x,48)
        for y in (18,38,44):
            oval(x+3,y,1,1,B)
    for x in range(65,92,4):
        line(x,38,x+1,45,c=B)
    line(106,42,118,42,c=R)
    for x,y in [(25,29),(157,12),(164,28)]:
        sparkle(x,y)


def road():
    for x in (15,113):
        line(x,33,x+18,18,x+25,25,x+42,11,x+64,32,c=L)
        for i in range(6):
            line(x+39+i*3,15+i*3,x+43+i*3,23+i*3,c=F)
    line(14,39,54,33,111,30,172,38,c=B)
    line(68,57,106,45,118,40,99,36,104,31,c=B)
    line(112,58,133,45,135,39,108,35,107,31,c=L)
    for i in range(7):
        line(147+i*4,47-i,147+i*4,36-i//2,c=B)
    line(144,42,175,36,c=B)
    poly(H,66,7,70,5,73,52,67,52)
    poly(P,42,18,47,13,85,11,85,20,47,23)
    poly(H,54,25,91,24,97,28,91,33,54,34)
    line(60,17,80,15,c=B)
    line(62,30,86,28,c=B)
    shade(65,53,20)


def window():
    night()
    for y in range(9,50,8):
        x=48+y%3*5
        line(x,y-6,x,y,139,y,139,y-6,c=F)
    poly(A,70,47,70,17,81,7,103,7,114,17,114,47)
    poly(G,75,47,75,19,84,11,100,11,109,19,109,47)
    line(92,10,92,47)
    line(75,26,109,26)
    poly(P,65,46,119,46,116,51,67,51)
    poly(W,96,34,103,34,103,45,96,45)
    poly(H,99,33,95,29,100,20,104,29,edge=R)
    for x in [80,88,107]:
        line(x,15,x-4,22,c=P)


def ingots():
    shade(94,50,64)
    for x,y in [(28,36),(81,37),(58,23)]:
        poly(A,x,y,x+13,y-8,x+53,y-8,x+55,y+2,x+43,y+11,x-2,y+11)
        poly(P,x,y,x+13,y-8,x+53,y-8,x+40,y)
        line(x+40,y,x+43,y+11)
        line(x+4,y+2,x+39,y+2,c=W)
        for i in range(5):
            line(x+44+i*2,y-i,x+45+i*2,y+7-i,c=B)
    for x,y in [(37,15),(48,22),(118,12),(130,19),(152,32)]:
        sparkle(x,y)


def render(scene):
    global canvas, pen, rng
    canvas=Image.new("RGBA",(192,60))
    pen=ImageDraw.Draw(canvas)
    rng=Random(scene.__name__)
    scene()
    return canvas


SCENES=(pie, doors, shell, forge, fish, bell, chalk, sheep, lantern, pick, quill, boat, stars, bird, bread, pod, road, window, ingots)
if __name__ == "__main__":
    DEST.mkdir(parents=True,exist_ok=True)
    for scene in SCENES:
        render(scene).save(DEST / (scene.__name__ + ".png"))
