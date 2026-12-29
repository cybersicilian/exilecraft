"""Draw the Diary's transparent pixel glyphs and marginal pen sketches at GUI resolution."""
from pathlib import Path
from PIL import Image, ImageDraw

DEST = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/assets/exile_core/textures/gui/sprites/ledger/diary"
INK, RED, GOLD, PALE, TEAL = "#593922", "#9c3922", "#d49a41", "#f4e2b6", "#365b54"


def start(w=16, h=16):
    global canvas, pen
    canvas = Image.new("RGBA", (w, h))
    pen = ImageDraw.Draw(canvas)


def save(name):
    DEST.mkdir(parents=True, exist_ok=True)
    canvas.save(DEST / (name + ".png"))


def stroke(*xy, c=INK):
    pen.line(xy, fill=c)


def poly(c, *xy):
    pen.polygon(xy, fill=c, outline=INK)


def icons():
    for name in ("ready", "next", "done"):
        start()
        if name == "ready":
            poly(RED, 4,8,11,8,13,15,8,12,3,15)
            pen.ellipse((2,0,13,11), RED, INK)
            stroke(5,3,7,2,10,3,10,5,7,6,7,7,c=PALE)
            stroke(7,9,8,9,c=PALE)
        elif name == "next":
            poly(GOLD, 3,1,7,1,12,3,14,2,13,9,9,9,6,7,3,7)
            stroke(3,1,3,14,2,14,4,14)
            stroke(5,3,8,4,c=PALE)
        else:
            pen.ellipse((1,1,14,14), TEAL, INK)
            for y in (0,1):
                stroke(4,7+y,6,10+y,12,4+y,c=PALE)
        save(name)
    start()
    poly(PALE, 1,2,14,2,14,11,8,11,4,14,4,11,1,11)
    for y in (5,8):
        stroke(4,y,11-y//4,y,c=TEAL)
    save("voice")
    start()
    poly(TEAL, 1,7,7,1,7,5,11,5,14,8,14,13,11,10,7,9,7,12)
    save("reply")
    start()
    poly(RED, 7,15,2,7,2,4,5,1,10,1,13,4,13,7)
    pen.ellipse((5,3,10,8),PALE,INK)
    save("pin")
    start()
    poly(PALE, 1,3,14,3,14,14,1,14)
    pen.rectangle((2,4,13,6),RED)
    for x in (4,8,11):
        stroke(x,1,x,4)
        for y in (9,12):
            stroke(x,y,x+1,y)
    save("date")
    start()
    poly(TEAL, 4,10,6,5,11,1,15,0,13,6,10,7,11,8,6,11)
    stroke(1,15,11,4)
    stroke(6,8,10,4,c=PALE)
    save("quill")
    start()
    pen.ellipse((5,1,10,8),INK)
    poly(INK, 1,14,2,11,6,9,9,9,13,11,14,14)
    save("person")
    start()
    poly(GOLD, 7,0,9,5,15,7,10,9,7,15,5,10,0,8,5,5)
    stroke(7,5,7,9,c=PALE)
    save("hint")
    start()
    poly(PALE, 0,3,4,2,7,4,11,2,15,3,15,13,11,12,7,14,3,12,0,13)
    stroke(7,4,7,14)
    stroke(10,3,10,9,12,7,12,3,c=RED)
    save("book")
    start()
    poly(PALE, 0,1,10,1,10,10,5,10,2,13,2,10,0,10)
    stroke(2,8,5,3,8,8,c=RED)
    stroke(4,6,6,6,c=RED)
    poly(TEAL, 8,6,15,6,15,13,13,13,13,15,10,13,8,13)
    stroke(10,8,13,8,10,11,13,11,c=PALE)
    save("language")


# Trails of ink use a lighter second stroke and open corners like the Ledger's flourishes.
B, L, F = "#694527c8", "#8d533585", "#86603952"


def fir(x, y, h):
    stroke(x,y-h,x,y,c=B)
    for i in range(3,h-2,3):
        stroke(x-i//4,y-h+i+1,x,y-h+i-2,x+i//4+1,y-h+i+2,c=B)
        stroke(x-i//4+1,y-h+i+2,x,y-h+i,c=L)


def cottage(x, y, w, h):
    g = w//3
    pen.polygon([(x,y),(x,y-h),(x+g,y-h-g),(x+w-g,y-h-g),(x+w,y-h),(x+w,y)],"#e8d6adbc")
    stroke(x-2,y-h,x+g,y-h-g-1,x+w-g,y-h-g-1,x+w+2,y-h,x+2*g,y-h,x+g,y-h-g,c=B)
    for i in range(2,w-2*g,3):
        stroke(x+g+i,y-h-g,x+2*g+i-1,y-h,c=L)
    for a in (0,2*g,w):
        stroke(x+a,y-h,x+a,y,c=B)
    for i in range(2*g+2,w,2):
        stroke(x+i,y-h+2,x+i,y-1,c=F)
    stroke(x+g-2,y,x+g-2,y-h//2,x+g+1,y-h//2,x+g+1,y,c=B)
    stroke(x+g,y-h-2,x+g,y-h,c=B)
    stroke(x-3,y+1,x+w+3,y,c=L)


def scene():
    start(220,60)
    for i in range(2):
        stroke(4,41+i,28,34+i,42,35+i,62,21+i,82,29+i,91,24+i,97,26+i,120,13+i,138,24+i,151,19+i,176,34+i,192,31+i,215,40+i,c=F)
    for i in range(4,20,3):
        stroke(120+i,14+i//2,117+i,20+i//2,c=F)
    for x,y in [(43,16),(56,12),(65,9),(174,13),(183,10)]:
        stroke(x-3,y-1,x,y+1,x+3,y-1,c=L)
    pen.arc((73,14,95,36),210,326,fill=L)
    for x,h in [(26,17),(36,24),(48,15),(87,17),(97,23),(164,16),(177,25),(186,13),(196,18),(137,14)]:
        fir(x,41,h)
    cottage(45,40,22,8)
    cottage(66,43,29,12)
    cottage(132,40,20,9)
    cottage(148,43,23,9)
    # Windmill and the winding footpath between the fields.
    stroke(106,40,110,16,116,16,120,40,c=B)
    stroke(107,17,113,10,119,17,107,17,c=B)
    for a,b in [(1,1),(1,-1),(-1,-1),(-1,1)]:
        stroke(113,18,113+15*a,18+15*b,113+12*a,18+17*b,113+5*a,18+7*b,c=B)
        for k in range(6,15,2):
            stroke(113+k*a,18+k*b,113+(k-2)*a,18+(k+2)*b,c=L)
    stroke(111,39,111,34,114,34,114,39,c=B)
    stroke(0,48,18,45,33,41,50,43,76,45,99,40,124,39,139,42,157,45,188,42,205,44,218,47,c=B)
    stroke(116,41,125,43,121,46,98,52,92,58,c=L)
    stroke(118,41,131,43,129,46,116,52,114,56,c=L)
    for i in range(18):
        x=7+i*5
        stroke(x,50-i%3,x+10,48-i%3,c=F)
        stroke(x+124,50-i%3,x+132,47-i%3,c=F)
    for i in [16,23,30,37,44,167,177,187]:
        stroke(i,51,i,44,c=B)
        stroke(i,47,i+7,46,c=L)
    save("village")
    start(110,44)
    # Bent stalks of grain, with paired kernels and trailing awns.
    for x,y,dx,dy in [(10,39,40,-22),(19,40,56,-12),(28,41,34,-29)]:
        for i in range(31):
            a,b=x+dx*i//30,y+dy*i*i//900
            stroke(a,b,x+dx*(i+1)//30,y+dy*(i+1)**2//900,c=B)
        for i in range(6):
            a,b=x+dx+4*i,y+dy-i*2
            stroke(a,b,a+4,b-2,c=B)
            for j in (-1,1):
                u,v=a+4+j*2,b-2+j*5
                pen.polygon([(a,b),(a+1,b+j*3),(u,v),(a+4,b-1)],"#ba853964",outline=L)
                stroke(u,v,u+4,v-3,c=F)
    stroke(16,33,26,43,31,35,22,42,18,36,c=L)
    save("sprig")


if __name__ == "__main__":
    icons()
    scene()
