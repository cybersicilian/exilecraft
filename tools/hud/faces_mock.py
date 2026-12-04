# Pixel mock of the three HUD faces (slate, gauge, lamp) sharing one brass bezel and one layout:
# the limbs and four vital bars (health, stamina, mana, calories), thin secondary rows, the skill tape.
import sys, math
from pathlib import Path
from PIL import Image, ImageDraw
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'gui'))
from mcfont import Font
OUT=sys.argv[1]
def rgba(c, a=None):
    if isinstance(c,tuple): return c
    r,g,b=(c>>16)&255,(c>>8)&255,c&255
    al=(c>>24)&255 if a is None else a
    return (r,g,b,al if al else 255)
class Canvas:
    def __init__(s,w,h,bg):
        s.im=Image.new('RGBA',(w,h),bg); s.d=ImageDraw.Draw(s.im,'RGBA')
    def fill(s,x0,y0,x1,y1,c):
        if isinstance(c,int): c=rgba(c)
        if not(x1>x0 and y1>y0): return
        if c[3]>=255: s.d.rectangle([x0,y0,x1-1,y1-1],fill=c); return
        for j in range(y0,y1):
            for i in range(x0,x1):
                if 0<=i<s.im.width and 0<=j<s.im.height:
                    b=s.im.getpixel((i,j)); a=c[3]/255
                    s.im.putpixel((i,j),tuple(round(b[k]*(1-a)+c[k]*a) for k in range(3))+(255,))
    def px(s,x,y,c): s.fill(x,y,x+1,y+1,c)
    def line(s,x0,y0,x1,y1,c):
        n=max(abs(x1-x0),abs(y1-y0),1)
        for i in range(n+1):
            s.px(round(x0+(x1-x0)*i/n),round(y0+(y1-y0)*i/n),c)
OUTLINE=0xFF1E120A; BRASS=0xFFB8913E; BRASS_DARK=0xFF7A5A22; BRASS_HI=0xFFE8CC80
INSET=4; PAD=2; TIER_GAP=2; FIG_W=16; FIG_H=27; DROP_W=5; COL_X=FIG_W+2+DROP_W+2; COL_W=39; CONTENT_W=COL_X+COL_W; INNER_W=CONTENT_W+PAD*2
VIT_H=6; VIT_GAP=2; SEC_H=6; TAPE_H=8; BAR_X=7; BAR_W=COL_W-BAR_X; W=INNER_W+INSET*2
BOXES=[(5,0,6,6),(5,7,6,9),(1,7,3,9),(12,7,3,9),(5,17,3,10),(8,17,3,10)]
GLYPH={'heart':[".#.#.","#####","#####",".###.","..#.."],
       'stam':["...##","..##.",".####",".##..","##..."],
       'mana':["..#..",".###.","##.##",".###.","..#.."],
       'cal':[".###.","#####","#.#.#","#####",".###."],  # a loaf, scored
       'fire':["..#..",".##..",".###.","#####",".###."],
       'air':[".###.","#..##","#...#","#...#",".###."]}
def glyph(c,x,y,g,col):
    for j,row in enumerate(GLYPH[g]):
        for i,ch in enumerate(row):
            if ch=='#': c.px(x+i,y+j,col)
def mix(a,b,t):
    t=max(0,min(1,t)); A=rgba(a); B=rgba(b)
    return tuple(round(A[i]+(B[i]-A[i])*t) for i in range(3))+(255,)
# ---------------- faces ----------------
class Slate:
    BG=0xFF2C3134; SPECK=0xFF353B3E; CHALK=0xFFE8E4D8; FAINT=(232,228,216,70); OCHRE=0xFFD06A40; WOOD=0xFF8B5A2B
    def plate(s,c,x,y,w,h):
        c.fill(x,y,x+w,y+h,s.BG)
        for j in range(h):
            for i in range(w):
                if ((x+i)*7+(y+j)*13)%17==0: c.px(x+i,y+j,s.SPECK)
    def figure(s,c,x,y,parts,arm,band,splint):
        for k,(bx,by,w,h) in enumerate(BOXES):
            px,py=x+bx,y+by; f=parts[k]
            if arm[k]:
                c.fill(px-1,py-1,px+w+1,py+h+1,BRASS)
            if 1-f>0.02:
                c.fill(px,py,px+w,py+h,(208,106,64,round(40+170*(1-f))))
            # chalk outline
            col=s.CHALK
            c.fill(px,py,px+w,py+1,col); c.fill(px,py+h-1,px+w,py+h,col); c.fill(px,py,px+1,py+h,col); c.fill(px+w-1,py,px+w,py+h,col)
            if f<=0.001: c.line(px,py,px+w-1,py+h-1,s.OCHRE); c.line(px+w-1,py,px,py+h-1,s.OCHRE)
            if k in band: c.fill(px,py+h//2-1,px+w,py+h//2+1,s.CHALK)
            if k in splint: c.fill(px+w//2,py-1,px+w//2+1,py+h+1,s.WOOD)
    def vital(s,c,x,y,f,colour,sig,g):
        ink=s.OCHRE if sig=='LOW' else s.CHALK; tint=ink if sig=='LOW' else mix(s.CHALK,colour,0.55)
        glyph(c,x,y,g,ink)
        bx=x+BAR_X; n=round((BAR_W-2)*f)
        c.fill(bx,y,bx+BAR_W,y+1,s.FAINT); c.fill(bx,y+VIT_H-1,bx+BAR_W,y+VIT_H,s.FAINT)
        c.fill(bx,y+1,bx+1,y+VIT_H-1,s.FAINT); c.fill(bx+BAR_W-1,y+1,bx+BAR_W,y+VIT_H-1,s.FAINT)
        for i in range(n):
            for j in range(1,VIT_H-1):
                if (i+j)%3: c.px(bx+1+i,y+j,tint)
        if n: c.fill(bx+n,y+1,bx+n+1,y+VIT_H-1,ink)
    def secondary(s,c,x,y,f,colour,sig,g):
        ink=s.OCHRE if sig=='LOW' else s.CHALK
        glyph(c,x,y,g,ink)
        n=round(32*f)
        for i in range(32):
            on=i<n; gap=((i*5)%7==0)
            col=ink if on and not gap else (s.FAINT if not on and i%2==0 else None)
            if col: c.fill(x+7+i,y+1,x+8+i,y+4 if on else y+3,col) if on else c.px(x+7+i,y+2,col)
        if sig=='READY':
            sx=x+7+n+2; c.px(sx,y+2,s.CHALK); c.px(sx-1,y+2,s.CHALK); c.px(sx+1,y+2,s.CHALK); c.px(sx,y+1,s.CHALK); c.px(sx,y+3,s.CHALK)
    def tape(s,c,x,y,w,f,lev):
        c.fill(x,y+5,x+w,y+6,s.CHALK)
        for t in range(11): c.fill(x+round((w-1)*t/10),y+4 if t%5 else y+3,x+round((w-1)*t/10)+1,y+5,s.CHALK)
        pointer(c,x+round((w-1)*f),y,BRASS_HI if lev else BRASS)
    def overlay(s,c,x,y,w,h,t): pass
class Gauge:
    BG=0xFFE2D9BF; EDGE=0xFFCFC3A2; INK=0xFF2A2018; RED=0xFFB0281E; GLASS=0xFFF1ECDD
    def plate(s,c,x,y,w,h):
        c.fill(x,y,x+w,y+h,s.EDGE); c.fill(x+1,y+1,x+w-1,y+h-1,s.BG)
    def figure(s,c,x,y,parts,arm,band,splint):
        SAGE=0x7A9A5A; OCHRE=0xC89A3A; RUST=0xB03A2A
        for k,(bx,by,w,h) in enumerate(BOXES):
            px,py=x+bx,y+by; f=parts[k]
            c.fill(px-1,py-1,px+w+1,py+h+1,0xFF9AA2AA if arm[k] else s.INK)
            col=(0x40,0x10,0x10,255) if f<=0.001 else (mix(OCHRE,SAGE,(f-.5)*2) if f>.5 else mix(RUST,OCHRE,f*2))
            c.fill(px,py,px+w,py+h,col)
            if k in band: c.fill(px,py+h//2-1,px+w,py+h//2+1,0xFFF0F0E8)
            if k in splint: c.fill(px+w//2,py,px+w//2+1,py+h,0xFF8B5A2B)
    def glass(s,c,bx,y,h,f,colour,sig):
        c.fill(bx,y,bx+BAR_W,y+h,s.INK); c.fill(bx+1,y+1,bx+BAR_W-1,y+h-1,s.GLASS)
        n=round((BAR_W-2)*f); liq=mix(colour,s.RED,0.5) if sig=='LOW' else colour
        if n: c.fill(bx+1,y+1,bx+1+n,y+h-1,liq); c.fill(bx+1,y+1,bx+1+n,y+2,mix(liq,0xFFFFFFFF,0.35))
        c.fill(bx-1,y,bx+1,y+h,BRASS); c.fill(bx+BAR_W-1,y,bx+BAR_W+1,y+h,BRASS)
        if sig=='READY': c.fill(bx+12,y+1,bx+15,y+2,(255,255,255,200))
    def vital(s,c,x,y,f,colour,sig,g):
        glyph(c,x,y,g,s.RED if sig=='LOW' else s.INK)
        s.glass(c,x+BAR_X,y,VIT_H,f,colour,sig)
        for t in (1,2,3): c.px(x+BAR_X+1+round((BAR_W-3)*t/4),y+1,s.INK)
    def secondary(s,c,x,y,f,colour,sig,g):
        glyph(c,x,y,g,s.RED if sig=='LOW' else s.INK)
        s.glass(c,x+BAR_X,y,5,f,colour,sig)
    def tape(s,c,x,y,w,f,lev):
        c.fill(x,y+5,x+w,y+6,s.INK)
        for t in range(11): c.fill(x+round((w-1)*t/10),y+4 if t%5 else y+3,x+round((w-1)*t/10)+1,y+5,s.INK)
        pointer(c,x+round((w-1)*f),y,BRASS_HI if lev else BRASS)
    def overlay(s,c,x,y,w,h,t):
        for i in range(10): c.line(x+w-3-i,y+1,x+w-2,y+2+i,(255,255,255,28))   # glass glare
class Lamp:
    BG=0xFF120A05; HI=0xFFFFB347; MID=0xFFB8741F; DIM=0xFF3A220C; OFF=0xFF201206
    def plate(s,c,x,y,w,h):
        c.fill(x,y,x+w,y+h,s.BG)
    def figure(s,c,x,y,parts,arm,band,splint):
        for k,(bx,by,w,h) in enumerate(BOXES):
            px,py=x+bx,y+by; f=parts[k]
            col=s.HI if f>0.66 else (s.MID if f>0.25 else (s.DIM if f>0.001 else 0xFFFF5030))
            c.fill(px,py,px+w,py+h,mix(s.OFF,col,0.35))
            c.fill(px,py,px+w,py+1,col); c.fill(px,py+h-1,px+w,py+h,col); c.fill(px,py,px+1,py+h,col); c.fill(px+w-1,py,px+w,py+h,col)
            if arm[k]:
                for (ax,ay) in ((px-1,py-1),(px+w,py-1),(px-1,py+h),(px+w,py+h)): c.px(ax,ay,s.HI)
            if k in band: c.fill(px,py+h//2,px+w,py+h//2+1,s.HI)
            if k in splint: c.fill(px+w//2,py,px+w//2+1,py+h,s.HI)
    def vital(s,c,x,y,f,colour,sig,g):
        glyph(c,x,y,g,s.HI)
        n=round(f*10)
        for k in range(10):
            sx=x+BAR_X+k*3; lit=k<n
            if lit: c.fill(sx-1,y-1,sx+3,y+VIT_H+1,(255,179,71,30))
            c.fill(sx,y,sx+2,y+VIT_H,s.HI if lit else s.OFF)
    def secondary(s,c,x,y,f,colour,sig,g):
        glyph(c,x,y,g,s.HI)
        n=round(16*f)
        for k in range(16):
            c.fill(x+7+k*2,y+1,x+8+k*2,y+4,s.HI if k<n else s.OFF)
    def tape(s,c,x,y,w,f,lev):
        c.fill(x,y+5,x+w,y+6,s.DIM); c.fill(x,y+5,x+round(w*f),y+6,s.MID)
        p=x+round((w-1)*f); c.fill(p-1,y+2,p+2,y+7,s.HI)
    def overlay(s,c,x,y,w,h,t):
        for j in range(0,h,2): c.fill(x,y+j,x+w,y+j+1,(0,0,0,70))
def pointer(c,x,y,col):
    c.fill(x-2,y,x+3,y+1,col); c.fill(x-1,y+1,x+2,y+2,col); c.fill(x,y+2,x+1,y+4,col); c.px(x-2,y,BRASS_DARK)
def plate(c,face,x0,y0,st):
    rows=st['rows']; n=len(rows); vit=st['vitals']
    vitH=len(vit)*(VIT_H+VIT_GAP)-VIT_GAP
    bodyH=max(FIG_H,vitH+(n*SEC_H+TIER_GAP if n else 0))
    h=PAD+bodyH+TIER_GAP+2+1+TAPE_H+PAD+INSET*2
    x=x0-W; y=y0-h
    c.fill(x,y,x+W,y+h,OUTLINE); c.fill(x+1,y+1,x+W-1,y+h-1,BRASS_DARK)
    c.fill(x+1,y+1,x+W-1,y+2,BRASS); c.fill(x+1,y+1,x+2,y+h-1,BRASS)
    c.fill(x+3,y+3,x+W-3,y+h-3,OUTLINE)
    for rx,ry in [(x+1,y+1),(x+W-3,y+1),(x+1,y+h-3),(x+W-3,y+h-3)]:
        c.fill(rx,ry,rx+2,ry+2,OUTLINE); c.px(rx,ry,BRASS_HI)
    ix,iy=x+INSET,y+INSET
    face.plate(c,ix,iy,INNER_W,h-INSET*2)
    px0,py0=ix,iy; ix,iy=ix+PAD,iy+PAD   # the content's top left
    face.figure(c,ix,iy+bodyH-FIG_H,st['parts'],st['armour'],st.get('band',()),st.get('splint',()))
    dy=iy
    for col in st.get('sick',()):
        cc=rgba(0xFF000000|col)
        c.fill(ix+FIG_W+2+1,dy,ix+FIG_W+2+4,dy+1,cc); c.fill(ix+FIG_W+2,dy+1,ix+FIG_W+2+5,dy+5,cc); c.fill(ix+FIG_W+3,dy+5,ix+FIG_W+6,dy+6,cc); c.px(ix+FIG_W+3,dy+2,0xFFFFFFFF); dy+=7
    cx=ix+COL_X
    vy=iy+bodyH-vitH
    for (f,col,sig,g) in vit:
        face.vital(c,cx,vy,f,col,sig,g); vy+=VIT_H+VIT_GAP
    ry=iy+bodyH-vitH-TIER_GAP-SEC_H+1
    for (f,col,sig,g) in rows:
        face.secondary(c,cx,ry,f,col,sig,g); ry-=SEC_H
    # brass rule, then the tape
    ty=iy+bodyH+TIER_GAP
    c.fill(px0-1,ty,px0+INNER_W+1,ty+1,BRASS_DARK); c.fill(px0-1,ty+1,px0+INNER_W+1,ty+2,OUTLINE)
    ty+=3
    c.fill(ix,ty,ix+8,ty+8,st['skillcol'])
    face.tape(c,ix+11,ty,CONTENT_W-11,st['skill'],st.get('lev',False))
    face.overlay(c,px0,py0,INNER_W,h-INSET*2,0)
    if st.get('bookmark'):
        bx=x+W-12; top=y
        c.fill(bx,top-7,bx+6,top+2,0xFF8A2A22); c.fill(bx,top-9,bx+2,top-7,0xFF8A2A22); c.fill(bx+4,top-9,bx+6,top-7,0xFF8A2A22); c.fill(bx+2,top-5,bx+4,top-3,0xFFFFD27A)
    return h
HEALTH,STAM,MANA,CAL=0xFFB8352B,0xFF7FA84A,0xFF8FC8FF,0xFFD9B44A
calm=dict(rows=[],vitals=[(1.0,HEALTH,None,'heart'),(1.0,STAM,'READY','stam'),(0.8,MANA,None,'mana'),(0.7,CAL,None,'cal')],parts=[1]*6,armour=[False]*6,skill=0.45,skillcol=(0x9A,0xA0,0xA8,255))
busy=dict(rows=[(1.0,0xFFE0902A,'READY','fire'),(0.35,0xFF6FA8D8,None,'air')],
          vitals=[(0.45,HEALTH,None,'heart'),(0.12,STAM,'LOW','stam'),(0.6,MANA,None,'mana'),(0.15,0xFFD08A2E,'LOW','cal')],
          parts=[1,0.55,0.9,0.0,0.25,1],armour=[True,True,True,True,False,False],band=(1,),splint=(3,),
          sick=(0x7AA040,0xB04030),skill=0.8,lev=True,skillcol=(0x9A,0xA0,0xA8,255),bookmark=True)
faces=[(('Chalk on slate','default'),Slate()),(('Dial glass','goggles'),Gauge()),(('Amber screen','lamp tag'),Lamp())]
states=[('Rested',),('Hurt, tired,','under water')]
font=Font(); sc=4; GAP=16; TOP=26; LEFT=72; LINE=10   # GUI pixels: a column per face, a row per state
cw=W+GAP; ch=80
sheet=Canvas(LEFT+cw*3-GAP+8,TOP+ch*2,(92,128,60,255))
ink=(240,230,200,255); faint=(200,214,170,255)
def centred(text,cx,y,col): font.draw(sheet.im,text,cx-font.width(text)//2,y,col,shadow=True)
for i,(name,f) in enumerate(faces):
    cx=LEFT+cw*i+W//2
    centred(name[0],cx,3,ink); centred(name[1],cx,3+LINE,faint)   # centred over its column
    for j,st in enumerate((calm,busy)):
        plate(sheet,f,LEFT+cw*i+W,TOP+ch*(j+1)-6,st)   # bottom-aligned in its row, clear of the bookmark above
for j,lines in enumerate(states):
    y=TOP+ch*j+ch//2-len(lines)*LINE//2
    for k,line in enumerate(lines): font.draw(sheet.im,line,6,y+k*LINE,ink,shadow=True)
sheet.im.resize((sheet.im.width*sc,sheet.im.height*sc),Image.NEAREST).save(OUT)
