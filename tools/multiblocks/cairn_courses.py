"""Modular Ritual Cairn trim. One quarter turn repeats a side and its right-hand finial.
Coordinates are sixteenths relative to the course top at its center. The four-times
model scale keeps an eleven-block facade inside Minecraft's baked element bounds.
"""
import json
import sys
from pathlib import Path

RESOURCES = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources"
OUT = RESOURCES / "assets/exile_core/models/formed"
STONE, IRON, BRONZE, HORN, BLOOD, WINE = ("exile_core:formed/hearth/hb_" + k for k in
                                        ("basalt", "iron", "bronze", "horn", "blood", "wine"))
CONFIG = RESOURCES / "data/exile_core/exile/multiblocks/heartblood_circle.json"
GEMS = [layer["corners"].replace(":", ":block/") for layer in json.loads(CONFIG.read_text())["properties"]["foundations"]]


class Model:
    def __init__(self, scale=1):
        self.scale = scale
        self.elements = []
        self.textures = {"particle": STONE}

    def box(self, mat, x, y, z, w, h, d, sides="nsweud"):
        key = next((k for k, v in self.textures.items() if v == mat), "t" + str(len(self.textures)))
        self.textures[key] = mat
        def point(*p):
            return [round(8 + a / self.scale, 4) for a in p]
        faces = {}
        for name in ("north","south","west","east","up","down"):
            if name[0] not in sides:
                continue
            a, b = (d,h) if name in ("east","west") else (w,d) if name in ("up","down") else (w,h)
            faces[name] = {"texture":"#"+key, "uv":[0,0,min(a,16),min(b,16)]}
        self.elements.append({"from":point(x,y,z), "to":point(x+w,y+h,z+d), "faces":faces})

    def body(self):
        return {"textures":self.textures, "elements":self.elements}


def side(tier):
    m = Model(4)
    r = tier * 16 + 8
    gem = GEMS[tier-2]
    # Dark coping along the ledge. Leave a broad strip of the actual foundation visible.
    m.box(IRON, -r+5,-2,r-5, 2*r-5,2.45,5.9,"su")
    m.box(BRONZE, -r,-3,r+.08, 2*r,1.35,1,"sud")
    m.box(IRON, -r,-16,r+.05, 2*r,2,1,"sud")
    m.box(BRONZE, -r,-14.3,r+.1, 2*r,1,1.3,"su")
    # The face is a band of inset panels, with alternating copper and basalt teeth.
    for n in range(-tier+1,tier):
        x = n*16
        m.box(STONE,x-7.9,-13.3,r+.03,15.8,10.4,.65,"s")
        if n:
            m.box(IRON,x-7.5,-10,r+.7,15,4,.5,"sud")
            m.box(BRONZE,x-7.5,-8.65,r+1.21,15,1.3,.55,"su")
            if abs(n)%2==1:
                m.box(BRONZE,x-3,-11,r+1.8,6,6,1.25,"swedu")
                m.box(gem,x-2,-10,r+3.1,4,4,.6,"s")
    # Fluted corner, inset raw gem and a socket for the turning keystone.
    for sign in (-1,1):
        x = sign*(r-8)
        m.box(IRON,x-7.9,-13.4,r+.02,15.8,10.4,1.1,"swe")
        m.box(gem,x-5,-12,r+1.2,10,8,1,"swedu")
        for k in (-1,1):
            m.box(BRONZE,x+k*6-1,-15,r+1.3,2,13,1.45,"swedu")
    m.box(STONE,r-15,.5,r-15,14,1.5,14,"nsweu")
    m.box(BRONZE,r-14,2,r-14,12,1,12,"nsweu")
    m.box(IRON,r-13,3,r-13,10,1,10,"nsweu")
    for x,z in ((-5,-5),(3,3),(-5,3),(3,-5)):
        m.box(HORN,r-8+x,4,r-8+z,2,tier-1,2,"nsweu")
    # The central seal has one gilt stroke per layer, framed by two stepped wings.
    m.box(IRON,-8,-15,r+1.25,16,14,2,"sweud")
    m.box(BRONZE,-7,-14,r+3.3,14,12,1,"sweud")
    m.box(WINE,-6,-13,r+4.35,12,10,.75,"sweu")
    for i in range(tier):
        m.box(HORN,(i-(tier-1)*.5)*2.3-.65,-11,r+5.2,1.3,6,1,"sweu")
    for sign in [-1,1]:
        for j in range(tier-1):
            m.box(BRONZE,sign*(10+3*j)-1.4,-11+j,r+2.1,2.8,7-j,1.3,"sweud")
    return m


def models():
    for t in range(2,6):
        yield "ledge_"+str(t),side(t)
    # Each moving part has its own pivot and is baked only once.
    for t,gem in enumerate(GEMS,2):
        m = Model()
        for j,half in enumerate(({2:[3,4,3],3:[2,4,4,2],4:[1,3,4,3,1],5:[1,2,4,4,2,1]})[t]):
            y = -t-1+2*j
            m.box(gem,-half,y,-half,half*2,1.98,half*2)
        m.box(HORN,-4.25,-.55,-4.25,8.5,1.1,8.5)
        yield "keystone_"+str(t),m
    m = Model()
    m.box(BLOOD,-1.5,-1.5,-1.5,3,3,3)
    m.box(HORN,-.7,1.5,-.7,1.4,1.5,1.4)
    yield "ember",m
    m = Model()
    # Faceted stone at the waist of a filled or filling chalice.
    m.box(BLOOD,-1.53,-.64,-1.53,3.06,1.28,3.06)
    m.box(WINE,-1.2,.64,-1.2,2.4,.5,2.4)
    m.box(WINE,-1.2,-1.14,-1.2,2.4,.5,2.4)
    yield "pulse",m
    m = Model()
    m.box(BLOOD,-4,-.22,-4,8,.44,8)
    yield "meniscus",m
    m = Model()
    for x,z in ((-6,-1),(4,-1),(-1,-6),(-1,4)):
        m.box(BRONZE,x,-1,z,2,2,2)
        m.box(HORN,x+.4,1,z+.4,1.2,2,1.2)
    yield "orbit",m


if __name__ == "__main__":
    for name,m in models():
        path = OUT / ("heartblood_" + name + ".json")
        text = json.dumps(m.body(),separators=(",",":"))+"\n"
        if "--check" in sys.argv:
            if path.read_text()!=text:
                sys.exit("Regenerate " + path.name)
        else:
            path.write_text(text)
