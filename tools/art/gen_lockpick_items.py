"""Lockpicking item art (#1431): iron, brass and steel locks and the lockpick, drawn by vanilla rules.
Usage: python3 tools/art/gen_lockpick_items.py mods/exile-core/src/main/resources/assets/exile_core/textures/item"""
import sys
from PIL import Image
OUT = sys.argv[1]
def hexc(h): return tuple(int(h[i:i+2],16) for i in (1,3,5)) + (255,)
RAMPS = {  # outline, dark, mid, light, highlight
 'iron':  ['#2d2d2d','#5e5e5e','#8e8e8e','#c2c2c2','#ececec'],
 'brass': ['#4a2c12','#8a5a22','#c08a3a','#e8c060','#fbe9a6'],
 'steel': ['#23282e','#4f5862','#7c8893','#aeb9c3','#dde5ec'],
}
def shade(mask, ramp, img, keep=lambda x,y: True):
    """Vanilla rules: 1px outline, light from the top left, a dark rim bottom right."""
    W=H=16
    inside=lambda x,y: 0<=x<W and 0<=y<H and (x,y) in mask
    for (x,y) in mask:
        if not keep(x,y): continue
        edge = any(not inside(x+dx,y+dy) for dx,dy in ((1,0),(-1,0),(0,1),(0,-1)))
        if edge: c=ramp[0]
        elif not inside(x-1,y-1) or not inside(x,y-2) or not inside(x-2,y): c=ramp[3]
        elif not inside(x+1,y+1) or not inside(x+2,y): c=ramp[1]
        else: c=ramp[2]
        img.putpixel((x,y), hexc(c))
def shackle(x0,x1,y0,y1,thick=2):
    m=set()
    for y in range(y0,y1+1):
        for x in range(x0,x1+1):
            inner = x0+thick<=x<=x1-thick and y>=y0+thick
            corner = (y==y0 and x in (x0,x1))
            if not inner and not corner: m.add((x,y))
    return m
def rect(x0,y0,x1,y1,round_=1):
    m=set()
    for y in range(y0,y1+1):
        for x in range(x0,x1+1):
            dx=min(x-x0,x1-x); dy=min(y-y0,y1-y)
            if dx+dy < round_: continue
            m.add((x,y))
    return m
def lock(name, body, sh, keyhole, extra=None):
    ramp=RAMPS[name]; img=Image.new('RGBA',(16,16),(0,0,0,0))
    shade(sh, RAMPS['steel'] if name!='iron' else ramp, img)   # hardened steel shackle on the better locks
    shade(body, ramp, img)
    if extra: extra(img, ramp)
    for (x,y) in keyhole: img.putpixel((x,y), hexc(ramp[0]))
    img.save(f'{OUT}/{name}_lock.png')
# Iron: a round warded lock with a heavy shackle and a round keyhole.
lock('iron', rect(2,6,13,14,3), shackle(3,12,0,7,3), {(7,9),(8,9),(7,10),(8,10),(7,11),(7,12)})
# Brass: a squared tumbler lock with four rivets and a slot keyway.
def rivets(img, ramp):
    for (x,y) in ((4,8),(11,8),(4,13),(11,13)): img.putpixel((x,y), hexc(ramp[4]))
lock('brass', rect(3,7,12,14,1), shackle(4,11,1,8,3), {(8,9),(8,10),(8,11),(7,11),(8,12)}, rivets)
# Steel: a tall tempered body banded across the middle, with a cross keyway.
def band(img, ramp):
    for x in range(4,12): img.putpixel((x,10), hexc(ramp[1])); img.putpixel((x,9), hexc(ramp[3]))
lock('steel', rect(3,6,12,15,1), shackle(4,11,0,7,3), {(7,12),(8,12),(9,12),(8,11),(8,13)}, band)
# The lockpick: a hooked pick on a cord-wrapped wooden handle, with the L of a tension wrench beside it.
img=Image.new('RGBA',(16,16),(0,0,0,0))
wood=['#3b2711','#6b4c24','#8f6939','#b38a52']; metal=RAMPS['steel']; cord='#c9b48a'
for i in range(5):   # handle, bottom left
    x,y=1+i,14-i
    img.putpixel((x,y),hexc(wood[2])); img.putpixel((x+1,y),hexc(wood[1])); img.putpixel((x,y-1),hexc(wood[3]))
for (x,y) in ((2,12),(4,10)): img.putpixel((x,y),hexc(cord)); img.putpixel((x+1,y+1),hexc(cord))
for i in range(7):   # the pick's shank
    x,y=6+i,9-i
    img.putpixel((x,y),hexc(metal[3])); img.putpixel((x+1,y),hexc(metal[1]))
img.putpixel((13,2),hexc(metal[4])); img.putpixel((13,1),hexc(metal[3])); img.putpixel((12,1),hexc(metal[0]))
for y in range(9,15): img.putpixel((10,y),hexc(metal[2])); img.putpixel((11,y),hexc(metal[0]))   # wrench
for x in range(10,15): img.putpixel((x,14),hexc(metal[3])); img.putpixel((x,15),hexc(metal[0]))
img.save(f'{OUT}/lockpick.png')
