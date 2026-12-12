#!/usr/bin/env python3
"""Draw the eight research kits, the incomplete kit and the Manifold lab (#3255).

One case silhouette (handle, body, clasp); each act's material is the accent
(clasp, studs, emblem). Pure stdlib PNG writer. Run from the repo root; --check
fails if a written file differs.
"""
import struct, sys, zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
MAN = ROOT / "mods/manifold/src/main/resources/assets/manifold"

def rgb(h): return tuple(int(h[i:i+2], 16) for i in (0, 2, 4)) + (255,)

# case body: steel ramp (outline, dark, mid, light); palette.json steel
BODY = {"o": rgb("1f2228"), "d": rgb("30343c"), "b": rgb("454b55"), "l": rgb("5f6672")}
# accent ramps (dark outline-ish, dark, mid, light) from palette.json materials
ACC = {
    "brass": ("5a4119", "99752f", "d2ae5c", "e8cc80"),
    "shardglass": ("1d4a52", "2f8f9c", "6fd6d8", "c4f6f2"),
    "bronze": ("4a2a12", "8a5a2a", "c08a48", "e6b878"),
    "steel": ("7a2410", "c8461c", "f2862a", "ffd35a"),   # steel plate lit by blaze
    "echo": ("0e2a30", "1d5a66", "2f8f9c", "9be8e0"),
    "starsteel": ("2b2350", "5a4cb0", "8f84e6", "d9d4ff"),
    "ender": ("0e3a2e", "1f7a5a", "3fc79a", "bff7e0"),
    "titanium": ("4a5058", "8a929c", "c4cad2", "f0f2f5"),
}
KITS = {"brass_kit": "brass", "shardglass_kit": "shardglass", "gearwork_kit": "bronze",
        "foundry_kit": "steel", "echo_kit": "echo", "star_kit": "starsteel",
        "seal_kit": "ender", "orbit_kit": "titanium"}
# emblem on the clasp, 3 wide x 3 tall: A light, a mid, k dark
EMBLEM = {
    "brass_kit": ["AaA", "aAa", "AaA"],        # cog
    "shardglass_kit": [".A.", "AaA", ".a."],   # shard
    "gearwork_kit": ["aAa", "AkA", "aAa"],     # gear hub
    "foundry_kit": [".A.", "AaA", "aka"],      # flame
    "echo_kit": ["A.A", ".a.", "A.A"],         # ripple
    "star_kit": [".A.", "AAA", ".A."],         # star
    "seal_kit": ["aAa", "AkA", "aAa"],         # eye
    "orbit_kit": ["AAA", "AkA", "AAA"],        # lens ring
}
BODY_ART = [
 "................",
 "....oooooooo....",
 "...odddddddlo...",
 "...od......do...",
 "...od......do...",
 ".oooooooooooooo.",
 ".olllllllllllbo.",
 ".olbbbbbbbbbbbo.",
 ".olbbbbbbbbbbdo.",
 ".olbbbbbbbbbbdo.",
 ".olbbbbbbbbbbdo.",
 ".olbbbbbbbbbbdo.",
 ".obbbbbbbbbbddo.",
 ".oddddddddddddo.",
 ".oooooooooooooo.",
 "................",
]

def png(path, px, w, h):
    raw = b"".join(b"\0" + b"".join(bytes(p) for p in px[y*w:(y+1)*w]) for y in range(h))
    def ch(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    data = b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) \
        + ch(b"IDAT", zlib.compress(raw, 9)) + ch(b"IEND", b"")
    return path, data

def kit(name, acc, emblem):
    o, d, m, l = (rgb(c) for c in ACC[acc]) if acc else (None,) * 4
    px = [(0, 0, 0, 0)] * 256
    for y, row in enumerate(BODY_ART):
        for x, c in enumerate(row):
            if c in BODY: px[y*16+x] = BODY[c]
    if acc:
        amap = {"A": l, "a": m, "k": o}
        for x in (2, 13):                       # corner studs
            for y in (6, 13): px[y*16+x] = m
        for y in range(7, 12):                  # clasp plate x5..10
            for x in range(5, 11):
                px[y*16+x] = o if y in (7, 11) or x in (5, 10) else d
        for y in range(5, 8): px[y*16+7] = m; px[y*16+8] = m   # strap over the lid
        for ey, row in enumerate(emblem):
            for ex, c in enumerate(row):
                if c in amap: px[(8+ey)*16+6+ex] = amap[c]
    else:                                       # incomplete: empty dark clasp slot
        for y in range(7, 12):
            for x in range(5, 11): px[y*16+x] = BODY["o"] if (x+y) % 2 else BODY["d"]
    return png(CORE / f"textures/item/{name}.png", px, 16, 16)

def tile(path, art, pal):
    px = [pal[c] for row in art for c in row]
    return png(path, px, 16, 16)

def lab():
    B = [rgb(c) for c in ("3e2c10", "5a4119", "7a5a22", "99752f", "b8913e", "d2ae5c", "e8cc80")]
    G = {"g": (190, 235, 240, 110), "G": (230, 250, 252, 170), "e": (60, 70, 80, 255)}
    side = []
    for y in range(16):
        r = []
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            c = B[0] if edge else B[5] if (y == 1 or x == 1) else B[2] if (y == 14 or x == 14) else B[3]
            if y in (6, 9) and 2 <= x <= 13: c = B[1]          # a recessed brass band
            if (x, y) in ((3, 12), (12, 12), (3, 3), (12, 3)): c = B[6]   # rivets
            r.append(c)
        side.append(r)
    top = [[B[0] if x in (0, 15) or y in (0, 15) else B[4] if x in (1, 14) or y in (1, 14) else B[3] for x in range(16)] for y in range(16)]
    glass = [[G["G"] if (x in (0, 15) or y in (0, 15)) else G["g"] for x in range(16)] for y in range(16)]
    for k in range(3, 8): glass[3][k] = G["G"]; glass[k][3] = G["G"]
    desk = [[rgb("454b55") if y < 2 else rgb("1f2228") if y in (2, 13) else rgb("30343c") for x in range(16)] for y in range(16)]
    # reading surface: parchment sheet with ink lines, seen through the glass
    sheet = [[B[0] if x in (0, 15) or y in (0, 15) else rgb("f3dbaa") for x in range(16)] for y in range(16)]
    for y in (4, 7, 10): 
        for x in range(3, 13): sheet[y][x] = rgb("774622")
    front = [row[:] for row in side]
    for y in range(4, 11):
        for x in range(3, 13): front[y][x] = rgb("1f2228") if (y in (4, 10) or x in (3, 12)) else rgb("2f8f9c") if y == 6 and x % 3 else rgb("30343c")
    T = MAN / "textures/block"
    out = []
    for n, g in (("lab_side", side), ("lab_front", front), ("lab_top", top), ("lab_glass", glass), ("lab_sheet", sheet), ("lab_bottom", desk)):
        out.append(png(T / f"{n}.png", [c for r in g for c in r], 16, 16))
    return out

MODEL_LAB = """{
  "textures": {
    "particle": "manifold:block/lab_side",
    "side": "manifold:block/lab_side",
    "front": "manifold:block/lab_front",
    "top": "manifold:block/lab_top",
    "bottom": "manifold:block/lab_bottom",
    "glass": "manifold:block/lab_glass",
    "sheet": "manifold:block/lab_sheet"
  },
  "elements": [
    {"name": "desk", "from": [0, 0, 0], "to": [16, 8, 16], "faces": {
      "north": {"uv": [0, 8, 16, 16], "texture": "#front"},
      "south": {"uv": [0, 8, 16, 16], "texture": "#side"},
      "east": {"uv": [0, 8, 16, 16], "texture": "#side"},
      "west": {"uv": [0, 8, 16, 16], "texture": "#side"},
      "up": {"uv": [0, 0, 16, 16], "texture": "#top"},
      "down": {"uv": [0, 0, 16, 16], "texture": "#bottom"}}},
    {"name": "sheet", "from": [2, 8, 2], "to": [14, 8.1, 14], "faces": {
      "up": {"uv": [2, 2, 14, 14], "texture": "#sheet"}}},
    {"name": "glass", "from": [1, 8, 1], "to": [15, 13, 15], "faces": {
      "north": {"uv": [1, 3, 15, 8], "texture": "#glass"},
      "south": {"uv": [1, 3, 15, 8], "texture": "#glass"},
      "east": {"uv": [1, 3, 15, 8], "texture": "#glass"},
      "west": {"uv": [1, 3, 15, 8], "texture": "#glass"},
      "up": {"uv": [1, 1, 15, 15], "texture": "#glass"}}}
  ]
}
"""

def main():
    files = [kit(n, a, EMBLEM[n]) for n, a in KITS.items()]
    files.append(kit("incomplete_research_kit", None, None))
    files += lab()
    texts = {MAN / "models/block/lab.json": MODEL_LAB}
    for n in [*KITS, "incomplete_research_kit"]:
        texts[CORE / f"models/item/{n}.json"] = '{\n  "parent": "minecraft:item/generated",\n  "textures": {\n    "layer0": "exile_core:item/%s"\n  }\n}\n' % n
    labmodel = MAN / "models/block/lab.json"
    bs = (MAN / "blockstates/lab.json").read_text().replace("manifold:block/consumer", "manifold:block/lab")
    texts[MAN / "blockstates/lab.json"] = bs
    texts[MAN / "models/item/lab.json"] = '{\n  "parent": "manifold:block/lab"\n}\n'
    bad = 0
    for p, data in files:
        if "--check" in sys.argv: bad += not (p.exists() and p.read_bytes() == data)
        else: p.write_bytes(data)
    for p, t in texts.items():
        if "--check" in sys.argv: bad += not (p.exists() and p.read_text() == t)
        else: p.write_text(t)
    sys.exit(1 if bad else 0)

main()
