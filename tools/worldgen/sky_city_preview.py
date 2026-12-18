"""Render a sky eyrie and a sky city without a game (docs/sky-cities.md, #3589).

    python3 tools/worldgen/sky_city_preview.py OUT_DIR [seed]

The isles, bridges and dock come from the real SkyCluster, SkyIsle and SkyBridge (javac, no Gradle;
sky_city_preview/SkyIslePreview.java repeats the pieces' block choice and jetty). The buildings are the real blueprint templates the town layout names, a different style for each picture.
Where each building stands before the cluster spreads them is this script's own simple street, not TownPlan's (which
needs the game): the hall in the middle of the street's south side, the rest facing the street in turn. Drawn in flat colours with island_preview's
renderer. Writes eyrie.png (as generated) and one grown city for each form the isles are set out in: city-cluster.png,
city-ring.png, city-spine.png, city-stair.png.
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
GROWTH = ROOT / "mods/exile-command/src/main/java/com/cybersicilian/exile_command/role/growth"
SHAPES = [GROWTH / f"{n}.java" for n in ("SkyIsle", "SkyBridge", "SkyCluster", "SkyWorks", "SkyRelief")]
# Wayworks' land model, which shapes the isles' tops in the game
SHAPES += [ROOT / "mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/wayworks" / f"{n}.java"
           for n in ("Relief", "ReliefSeed", "ReliefLand")]
HARNESS = Path(__file__).resolve().parent / "sky_city_preview/SkyIslePreview.java"
MAIN = "com.cybersicilian.exile_command.role.growth.SkyIslePreview"
FLOOR = 420
# The sky settings of settlement_sky_hamlet.json and settlement_sky_hub.json: margin, radius, depth; then how many
# start and core buildings the size opens with, and its gardens.
SIZES = {"hamlet": (5, 20, 14, 2, 0, 1), "hub": (6, 26, 26, 99, 3, 3)}
STREET, GAP, HALF_RUN = 3, 3, 34
FORMS = ("cluster", "ring", "spine", "stair")   # SkyCluster.Form, in its order
CITIES = (("CLUSTER", "japanese", "trading"), ("RING", "byzantines", "tradingvillage"),
          ("SPINE", "seljuk", "trading_village_seljuks"), ("STAIR", "indian", "palace"))

# Flat colours by a block's name, first match wins; codes 1, 2 and 10..23 are the harness's isle and dock, 4 is water.
BASE = {1: (106, 170, 64), 2: (134, 96, 67), 4: (63, 118, 228), 10: (125, 125, 125), 11: (125, 125, 125),
        12: (136, 136, 137), 13: (125, 125, 125), 14: (125, 125, 125), 15: (108, 109, 102),
        20: (201, 178, 122), 21: (181, 158, 104), 22: (139, 120, 84), 23: (255, 196, 84)}
RULES = [("water", 4), ("sandstone", (216, 203, 155)), ("terracotta", (152, 94, 67)), ("mud", (137, 103, 79)),
         ("marble", (228, 226, 220)), ("tile", (170, 80, 60)), ("brick", (150, 97, 83)), ("glass", (190, 220, 230)),
         ("clay", (160, 166, 179)), ("bamboo", (120, 150, 60)), ("birch", (196, 179, 123)), ("jungle", (160, 115, 80)),
         ("acacia", (168, 90, 50)), ("dark_oak", (66, 43, 20)), ("plank", (162, 130, 78)), ("wool", (220, 220, 220)),
         ("carpet", (180, 60, 60)), ("gold", (246, 208, 61)), ("quartz", (235, 229, 222)), ("calcite", (223, 224, 220)),
         ("andesite", (136, 136, 137)), ("diorite", (188, 188, 188)), ("granite", (149, 103, 85)), ("thatch", (196, 170, 78)), ("paper", (236, 230, 210)), ("daub", (214, 200, 170)),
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
    _, _, _, starts, cores, _ = SIZES[size]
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
        lane_z += STREET + deep[+1] + GAP + max((b["size"][2] for b in buildings[i:]), default=0)
    return lots


def render(work, pal, style, layout, size, seed, stages, title, out, form="-"):
    margin, hall, depth, _, _, gardens = SIZES[size]
    lots = [lot for lot in lay(town(style, layout, size)) if lot[0] is not None]   # the bridges are its streets
    rects = [v for b, x, z, _ in lots for v in (x, z, x + b["size"][0] - 1, z + b["size"][2] - 1)]
    vox = work / f"{size}.vox"
    subprocess.run(["java", "-cp", str(work), MAIN, str(margin), str(hall), str(depth), str(FLOOR), str(seed), "6",
                    str(vox), str(gardens), form] + [str(v) for v in rects], check=True)
    raw = vox.read_bytes()
    x0, y0, z0, w, h, d, n, drawn, isles, _ = struct.unpack(">10i", raw[:40])
    moves = [struct.unpack(">3i", raw[40 + 12 * i:52 + 12 * i]) for i in range(n)]
    g = np.frombuffer(raw[40 + 12 * n:], dtype=np.uint8).reshape(w, h, d).copy()
    for (b, x, z, far), (dx, dy, dz) in zip(lots, moves):
        bw, _, bd = b["size"]
        floor = FLOOR + dy
        for path in b["stages"][:stages]:
            t = nbt(path)
            names = [p["Name"] for p in t["palette"]]
            for bl in t["blocks"]:
                px, py, pz = bl["pos"]
                if far:
                    px, pz = bw - 1 - px, bd - 1 - pz
                gx, gy, gz = x + dx + px - x0, floor + b["ground"] + py - y0, z + dz + pz - z0
                name = names[bl["state"]]
                if name.endswith(":air"):
                    if gy >= floor - y0:
                        g[gx, gy, gz] = 0
                elif 0 <= gy < h and 0 <= gx < w and 0 <= gz < d and (code := pal.code(name)):
                    g[gx, gy, gz] = code
    idx = np.argwhere(g > 0)
    g = g[:, max(idx[:, 1].min() - 1, 0):idx[:, 1].max() + 2, :]
    ip.COLOURS = pal.colours
    scale = 5 if max(w, d) < 200 else 4 if max(w, d) < 320 else 3
    views = [ip.render(g, az, el, scale, f"{title}: {FORMS[drawn]}, {style} buildings, {isles} isles (seed {seed})" if v == 0 else "from below")
             for v, (az, el) in enumerate(((215, 32), (215, -16)))]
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
        subprocess.run(["javac", "-d", str(work)] + [str(p) for p in SHAPES] + [str(HARNESS)], check=True)
        render(work, pal, "japanese", "nogyo", "hamlet", seed, 1, "Sky eyrie, as generated", out / "eyrie.png")
        for k, (form, style, layout) in enumerate(CITIES):
            render(work, pal, style, layout, "hub", seed + 1 + k, 99, "Sky city, grown", out / f"city-{form.lower()}.png", form)
    if pal.unknown:
        print("no colour for:", ", ".join(sorted(pal.unknown)))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
