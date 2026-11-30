"""Draws the overworld ring layout (rings and Voronoi cells only, not biomes) for a seed, matching RingLayout.java.

    python3 mods/exile-wilderness/tools/ring_map.py mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json 2027 rings.png
"""
import math, json, sys
from PIL import Image, ImageDraw
M=(1<<64)-1
def s64(v):
    v&=M
    return v-(1<<64) if v>>63 else v
def hsh(seed,x,z,salt):
    h=(seed ^ (x*0x9E3779B97F4A7C15) ^ (z*0xC2B2AE3D27D4EB4F) ^ (salt*0x165667B19E3779F9))&M
    h^=h>>33; h=(h*0xFF51AFD7ED558CCD)&M; h^=h>>33; h=(h*0xC4CEB9FE1A85EC53)&M; h^=h>>33
    return h
def unit(h): return (h>>11)*2.0**-53
cfg=json.load(open(sys.argv[1])); seed=int(sys.argv[2]); out=sys.argv[3]
S=cfg['cell_size']; W=cfg['warp']; rings=[r['outer'] for r in cfg['rings']]
def centre(cx,cz): return ((cx+0.1+0.8*unit(hsh(seed,cx,cz,1)))*S,(cz+0.1+0.8*unit(hsh(seed,cx,cz,2)))*S)
def fade(t): return t*t*(3-2*t)
def smooth(x,z,salt):
    L=160; fx=x/L; fz=z/L; ix=math.floor(fx); iz=math.floor(fz); tx=fade(fx-ix); tz=fade(fz-iz)
    a=unit(hsh(seed,ix,iz,salt)); b=unit(hsh(seed,ix+1,iz,salt)); c=unit(hsh(seed,ix,iz+1,salt)); d=unit(hsh(seed,ix+1,iz+1,salt))
    top=a+(b-a)*tx; bot=c+(d-c)*tx; return (top+(bot-top)*tz)*2-1
def cellAt(x,z):
    px=x+W*smooth(x,z,11); pz=z+W*smooth(x,z,13)
    bx=math.floor(math.floor(px)/S); bz=math.floor(math.floor(pz)/S)
    best=None;bd=1e30
    for dx in (-1,0,1):
        for dz in (-1,0,1):
            c=centre(bx+dx,bz+dz); d=(c[0]-px)**2+(c[1]-pz)**2
            if d<bd: bd=d;best=(bx+dx,bz+dz)
    return best
def ringOf(cell):
    c=centre(*cell); d=math.hypot(*c)+(unit(hsh(seed,cell[0],cell[1],3))-0.5)*S*0.9
    for k,o in enumerate(rings):
        if d<o: return k
    return len(rings)
cols=[(238,214,160),(140,190,110),(70,140,90),(120,140,170),(170,100,140),(90,90,90)]
# Draw a little past the last ring (or the world border), about 1,000 pixels across.
B=cfg.get('world_border',0); R=int(max(rings[-1],B)*1.08); step=max(4,2*R//1000); N=2*R//step
img=Image.new('RGB',(N,N)); px=img.load()
prev={}
for i in range(N):
    for j in range(N):
        x=-R+i*step; z=-R+j*step; c=cellAt(x,z)
        k=ringOf(c); col=cols[min(k,5)]
        h=unit(hsh(seed,c[0],c[1],99)); f=0.85+0.3*h
        px[i,j]=tuple(min(255,int(v*f)) for v in col)
d=ImageDraw.Draw(img)
for o in rings:
    r=o/step; d.ellipse([N/2-r,N/2-r,N/2+r,N/2+r],outline=(255,255,255))
if B:
    b=B/step; d.rectangle([N/2-b,N/2-b,N/2+b,N/2+b],outline=(220,60,60),width=2)
d.rectangle([N/2-3,N/2-3,N/2+3,N/2+3],fill=(200,40,40))
img.save(out); print('ok',N)
