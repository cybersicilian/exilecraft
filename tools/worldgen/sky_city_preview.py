"""Render a sky eyrie and a sky city without a game (docs/sky-cities.md, #3589).

    python3 tools/worldgen/sky_city_preview.py OUT_DIR [seed]

The isle and dock come from the real SkyIsle (javac, no Gradle; sky_city_preview/SkyIslePreview.java repeats
SkyIslePiece's block choice and jetty). The buildings are the real Japanese blueprint templates the town layout names.
Where each building stands is this script's own simple street, not TownPlan's (which needs the game): the hall in the
middle of the street's south side, the rest facing the street in turn. Drawn in flat colours with island_preview's
renderer. Writes eyrie.png, city.png (as generated: every building at its first stage) and city-grown.png (every stage).
"""
import gzip
import json
import struct
import subprocess
import sys
import tempfile
from pathlib import Path

import numpy as np

import island_preview as ip

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "datapacks/exile-world/data/exile_command"
SHAPE = ROOT / "mods/exile-command/src/main/java/com/cybersicilian/exile_command/role/growth/SkyIsle.java"
HARNESS = Path(__file__).resolve().parent / "sky_city_preview/SkyIslePreview.java"
MAIN = "com.cybersicilian.exile_command.role.growth.SkyIslePreview"
FLOOR = 420
# The sky settings of settlement_sky_hamlet.json and settlement_sky_hub.json: margin, radius, depth.
SIZES = {"hamlet": (12, 36, 16, 2, 0), "hub": (16, 64, 28, 99, 3)}
STREET, GAP, HALF_RUN = 3, 3, 34

# Flat colours by a block's name, first match wins; codes 1, 2 and 10..23 are the harness's isle and dock, 4 is water.
BASE = {1: (106, 170, 64), 2: (134, 96, 67), 4: (63, 118, 228), 10: (125, 125, 125), 11: (125, 125, 125),
        12: (136, 136, 137), 13: (125, 125, 125), 14: (125, 125, 125), 15: (108, 109, 102),
        20: (201, 178, 122), 21: (181, 158, 104), 22: (139, 120, 84), 23: (255, 196, 84)}
RULES = [("water", 4), ("thatch", (196, 170, 78)), ("paper", (236, 230, 210)), ("daub", (214, 200, 170)),
         ("timber_frame", (190, 170, 135)), ("leaves", (58, 104, 58)), ("spruce_log", (58, 37, 16)),
         ("spruce", (114, 84, 48)), ("log", (102, 81, 50)), ("oak", (162, 130, 78)), ("gravel_path", (150, 144, 136)),
         ("dirt_path", (148, 121, 65)), ("farmland", (81, 49, 26)), ("dirt", (134, 96, 67)),
         ("grass_block", (106, 170, 64)), ("grass", (92, 150, 58)), ("smooth_stone", (160, 160, 160)),
         ("stone_brick", (122, 122, 122)), ("cobble", (110, 110, 110)), ("stone", (125, 125, 125)),
         ("torch", (255, 196, 84)), ("candle", (255, 220, 150)), ("campfire", (230, 120, 40)),
         ("white_wool", (234, 236, 237)), ("red", (160, 39, 34)), ("blue", (53, 57, 157)), ("green", (84, 109, 27)),
         ("yellow", (248, 197, 39)), ("iron", (220, 220, 220)), ("chest", (150, 104, 38)),
         ("dandelion", (250, 220, 60)), ("poppy", (200, 40, 40)), ("daisy", (230, 230, 230)), ("bluet", (220, 230, 240))]
SKIP = ("air", "structure_void", "ladder", "door", "sign")


def nbt(path):
    b, p = gzip.open(path, "rb").read(), [0]

    def rd(fmt):
        v = struct.unpack_from(fmt, b, p[0])[0]
        p[0] += struct.calcsize(fmt)
        return v

    def text():
        n = rd(">H")
        p[0] += n
        return b[p[0] - n:p[0]].decode("utf8", "replace")

    def val(t):
        if t in (1, 2, 3, 4, 5, 6):
            return rd({1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}[t])
        if t == 7:
            n = rd(">i")
            p[0] += n
            return b[p[0] - n:p[0]]
        if t == 8:
            return text()
        if t == 9:
            et, n = rd(">b"), rd(">i")
            return [val(et) for _ in range(n)]
        if t == 10:
            d = {}
            while (tt := rd(">b")) != 0:
                k = text()
                d[k] = val(tt)
            return d
        n = rd(">i")
        return [rd(">i" if t == 11 else ">q") for _ in range(n)]

    t = rd(">b")
    text()
    return val(t)


class Palette:
    """Colour codes handed out as block names turn up."""

    def __init__(self):
        self.colours, self.codes, self.unknown = dict(BASE), {}, set()

    def code(self, name):
        short = name.split(":")[-1]
        if any(s in short for s in SKIP):
            return 0
        if name not in self.codes:
            colour = next((c for key, c in RULES if key in short), None)
            if colour is None:
                self.unknown.add(name)
                colour = (170, 150, 120)
            if isinstance(colour, int):
                self.codes[name] = colour
            else:
                self.codes[name] = 30 + len(self.colours)
                self.colours[self.codes[name]] = colour
        return self.codes[name]


def blueprint(style, name):
    """A blueprint's first variant: its stages' templates in order, its size and ground offset, and its door's side."""
    d = json.loads((DATA / f"command_blueprints/{style}/{name}.json").read_text())
    stages = d["variants"][0]["stages"]
    first = stages[0]
    return {"name": name, "size": first["size"], "ground": first["ground"],
            "stages": [DATA / "structure" / (s["structure"].split(":")[1] + ".nbt") for s in stages]}


def town(style, layout, size):
    """The buildings a settlement of this size starts with (Settlements.Size): the hall, its starts, its cores."""
    _, _, _, starts, cores = SIZES[size]
    slots = json.loads((DATA / f"command_town_layouts/{style}/{layout}.json").read_text())["slots"]
    pick = lambda tier, n: [s["blueprint"].split("/")[-1] for s in slots if s["tier"] == tier][:n]
    return [blueprint(style, n) for n in pick("centre", 1) + pick("start", starts) + pick("core", cores)]


def lay(buildings):
    """Each building's corner (x, z) and whether it is turned about: rows facing lanes that run east and west."""
    lots, lane_z, i = [], 0, 0
    while i < len(buildings):
        rows = {+1: [0, 0], -1: [0, 0]}   # side of the lane -> how far west and east its row has run
        deep = {+1: 0, -1: 0}
        while i < len(buildings):
            b = buildings[i]
            w, _, d = b["size"]
            side = min(rows, key=lambda s: sum(rows[s]))
            run = rows[side]
            if sum(run) + w > 2 * HALF_RUN and sum(run) > 0:
                if all(sum(rows[s]) + w > 2 * HALF_RUN for s in rows):
                    break
                side = -side
                run = rows[side]
            east = run[1] <= run[0]
            x = run[1] + (GAP if run[1] else -w // 2) if east else -run[0] - GAP - w
            if not run[0] and not run[1]:
                run[0], run[1] = w // 2, w - w // 2
            elif east:
                run[1] = x + w
            else:
                run[0] = -x
            z = lane_z + STREET if side > 0 else lane_z - d
            lots.append((b, x, z, side < 0))
            deep[side] = max(deep[side], d)
            i += 1
        lots.append((None, -max(r[0] for r in rows.values()) - 2, lane_z, max(r[1] for r in rows.values()) + 2))
        lane_z += STREET + deep[+1] + GAP + max((b["size"][2] for b in buildings[i:]), default=0)
    return lots


def render(work, pal, style, layout, size, seed, stages, title, out):
    margin, least, depth, _, _ = SIZES[size]
    lots = lay(town(style, layout, size))
    xs, zs = [], []
    for b, x, z, far in lots:
        if b is None:
            xs += [x, far]
            zs += [z, z + STREET - 1]
        else:
            xs += [x, x + b["size"][0] - 1]
            zs += [z, z + b["size"][2] - 1]
    vox = work / f"{size}.vox"
    subprocess.run(["java", "-cp", str(work), MAIN, str(min(xs)), str(min(zs)), str(max(xs)), str(max(zs)), str(margin),
                    str(least), str(FLOOR), str(depth), str(seed), "6", str(vox)], check=True)
    raw = vox.read_bytes()
    cx, cz, a, b_, x0, y0, z0, w, h, d = struct.unpack(">10i", raw[:40])
    g = np.frombuffer(raw[40:], dtype=np.uint8).reshape(w, h, d).copy()
    for b, x, z, far in lots:
        if b is None:   # the street, worn into the isle's top
            g[x - x0:far - x0 + 1, FLOOR - 1 - y0, z - z0:z - z0 + STREET] = pal.code("minecraft:dirt_path")
            continue
        bw, _, bd = b["size"]
        for path in b["stages"][:stages]:
            t = nbt(path)
            names = [p["Name"] for p in t["palette"]]
            for bl in t["blocks"]:
                px, py, pz = bl["pos"]
                if far:
                    px, pz = bw - 1 - px, bd - 1 - pz
                gx, gy, gz = x + px - x0, FLOOR + b["ground"] + py - y0, z + pz - z0
                name = names[bl["state"]]
                if name.endswith(":air"):
                    if gy >= FLOOR - y0:
                        g[gx, gy, gz] = 0
                elif 0 <= gy < h and (code := pal.code(name)):
                    g[gx, gy, gz] = code
    idx = np.argwhere(g > 0)
    g = g[:, max(idx[:, 1].min() - 1, 0):idx[:, 1].max() + 2, :]
    ip.COLOURS = pal.colours
    views = [ip.render(g, az, el, 5, f"{title} (isle {2 * a} by {2 * b_}, seed {seed})" if n == 0 else "from below")
             for n, (az, el) in enumerate(((215, 32), (215, -16)))]
    from PIL import Image
    canvas = Image.new("RGB", (max(v.width for v in views), sum(v.height for v in views)), ip.SKY)
    y = 0
    for v in views:
        canvas.paste(v, (0, y))
        y += v.height
    canvas.save(out)
    print(out, canvas.size, flush=True)


def main(argv):
    if not argv:
        print(__doc__)
        return 2
    out, seed = Path(argv[0]), int(argv[1]) if len(argv) > 1 else 3589 << 33 | 77
    out.mkdir(parents=True, exist_ok=True)
    pal = Palette()
    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)
        subprocess.run(["javac", "-d", str(work), str(SHAPE), str(HARNESS)], check=True)
        render(work, pal, "japanese", "nogyo", "hamlet", seed, 1, "Sky eyrie, as generated", out / "eyrie.png")
        render(work, pal, "japanese", "trading", "hub", seed + 1, 1, "Sky city, as generated", out / "city.png")
        render(work, pal, "japanese", "trading", "hub", seed + 1, 99, "Sky city, grown", out / "city-grown.png")
    if pal.unknown:
        print("no colour for:", ", ".join(sorted(pal.unknown)))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
