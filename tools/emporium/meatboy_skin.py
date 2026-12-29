"""Pixel atlas for the four hands and their custodian. Coordinates match MeatboyModel."""
from pathlib import Path
from random import Random
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2] / 'mods/exile-legends/src/main/resources/assets/exile_legends/textures/entity/meatboy.png'

def skin():
    rng = Random(42)
    meat = ['#391624','#602031','#842740','#ab3a47','#ce5152','#ef806e','#ffb38e']
    ivory = ['#463c42','#84655d','#b9a38a','#dbc69e','#fff2c6']
    green = ['#142732','#214447','#2e6b67','#539887','#81c6ac']
    brass = ['#492638','#89502f','#c88a46','#ffcc74','#ffedb5']
    atlas=Image.new('RGBA',(128,128))
    d=ImageDraw.Draw(atlas)
    def rect(x,y,w,h,c):
        d.rectangle((x,y,x+w-1,y+h-1),fill=c)
    def shade(x,y,w,h,palette):
        for u in range(w):
            for v in range(h):
                i=len(palette)-2-rng.randrange(2)
                if palette==meat and (u+2*v+u//4)%9<2:i+=1
                if u in (0,w-1) or v==h-1:i-=2
                if v==0:i+=1
                d.point((x+u,y+v),fill=palette[max(0,min(len(palette)-1,i))])
    def box(x,y,w,h,z,palette):
        for i,j in [(0,z),(z,w),(z+w,z),(2*z+w,w)]:shade(x+i,y+z,j,h,palette)
        for i in [z,z+w]:shade(x+i,y,w,z,palette)
    box(0,0,12,10,10,meat)
    box(48,0,9,3,8,meat)
    box(80,0,5,5,1,brass)
    rect(0,11,44,2,green[0])
    rect(0,11,44,1,green[2])
    rect(82,2,3,3,green[3]);rect(82,2,2,1,'#deffff');rect(83,3,1,1,meat[0])
    # One heavy lid and one round eye with a bone rim.
    rect(11,14,5,3,meat[0]);rect(12,15,3,1,brass[3]);rect(13,15,1,1,brass[4])
    rect(17,13,4,5,meat[0]);rect(16,14,6,3,meat[0])
    rect(17,14,4,3,ivory[4]);rect(18,13,2,5,ivory[4])
    rect(18,14,2,3,green[2]);rect(18,15,1,2,meat[0]);rect(19,14,1,1,'white')
    rect(11,19,10,1,meat[0]);rect(57,8,7,2,meat[0])
    for i in [12,14,17,19]:rect(i,19,1,1,ivory[3])
    for i in [57,60,61,63]:rect(i,9,1,1,ivory[4])
    box(0,22,16,14,11,meat);box(88,22,13,6,6,meat)
    box(56,22,12,13,1,ivory)
    for x in (14,22):rect(x,33,2,6,ivory[3]);rect(x,35,2,2,brass[2])
    rect(57,31,12,2,green[1]);rect(61,31,4,2,brass[2])
    rect(62,24,2,6,meat[2]);rect(60,26,6,2,meat[2])
    for x in [0,32]:
        box(x,50,7,12,7,meat)
        rect(x,65,28,3,green[1]);rect(x,65,28,1,brass[2])
        rect(x+7,61,7,1,meat[0])
        for i in [8,11,13]:rect(x+i,60,1,3,ivory[3])
    box(64,50,6,5,7,green)
    box(94,50,4,10,4,meat)
    rect(94,61,16,2,brass[2])
    box(94,66,3,4,4,green)
    box(0,72,6,9,6,green)
    return atlas

if __name__ == '__main__':
    skin().save(OUT)
