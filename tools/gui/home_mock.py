#!/usr/bin/env python3
"""Pixel mocks of the Ledger's Home page (docs/houses.md; ledger/client/HomePage, HomePlan and HomeRoomPage): a house
with a bedroom open, the same house shaded by aesthetics, a first shelter, and furniture tooltips. The rooms are scored
here as RoomScore scores them, from the real furniture table, with the Realtor's verdicts made up, and drawn with the mod's sprites and Minecraft's font.

Usage: python3 tools/gui/home_mock.py [docs/media/gui]   # writes home-{bedroom,aesthetics,shelter,tooltips}-mock.png
"""
import io
import json
import sys
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/textures"))
from block_preview import view  # noqa: E402
from mcfont import CLIENT_JAR, Font  # noqa: E402

EXILE = ROOT / "mods/exile-core/src/main/resources"
SPRITES = EXILE / "assets/exile_core/textures/gui/sprites/ledger"
LANG = json.loads((EXILE / "assets/exile_core/lang/en_us.json").read_text())
JAR = zipfile.ZipFile(CLIENT_JAR)
NAMES = json.loads(JAR.read("assets/minecraft/lang/en_us.json"))
FONT = Font()
SCALE = 2

INK, FADED, RED, GOLD, RESONANT = 0x3A2A1A, 0x8C785A, 0x8A2A1A, 0xA8781A, 0x3F7FB8
PAPER, SHADE, EDGE, BRASS = 0xEADCB8, 0xD9C79E, 0xC8B488, 0xB8913E
WALL, GLASS, DOOR = 0x54402C, 0x9CC4CC, 0x9C7748
QUALITY_INK, LOOKS_INK = 0xC0803A, 0x5C88B8
WASH = {"bedroom": 0xCBB7CB, "kitchen": 0xE2B98E, "workshop": 0xB7B9BB, "storehouse": 0xCDB58E, "study": 0xA6BBCF}
AESTHETIC = {"decor", "decoration", "plant", "picture", "rug", "banner", "carving", "trophy", "fish_mount", "fossil", "photo", "candle"}
USES = {"seat": "oak_stairs", "table": "table", "storage": "chest", "shelf": "bookshelf", "lamp": "lantern"}
LOOKS = {"picture": "painting", "plant": "flower_pot", "rug": "red_carpet", "banner": "white_banner",
         "trophy": "skeleton_skull", "decor": "decorated_pot", "decoration": "chiseled_stone_bricks"}
LX, RX, TOP, BOTTOM, W = 29, 323, 34, 327, 266   # LedgerBook.layout(640, 360)
CELL, CELL_H = 33, 40                             # HomeRoomPage


def rgba(c, a=255):
    return (c >> 16 & 255, c >> 8 & 255, c & 255, a)


def tr(key, *args):
    s = LANG.get(key, key)
    for a in args:
        s = s.replace("%s", str(a), 1)
    return s.replace("%%", "%")


def ledger(key, *args):
    return tr("exile_core.ledger." + key, *args)


def num(v, places=1):
    if places == 1:
        return f"{v:.1f}"
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return s


# ---- Item icons -------------------------------------------------------------------------------------------------

def texture(name):
    name = name.split(":")[-1]
    img = Image.open(io.BytesIO(JAR.read(f"assets/minecraft/textures/{name}.png"))).convert("RGBA")
    return img


def model(name):
    """A vanilla block model with its parents' elements and textures."""
    m, textures, elements = json.loads(JAR.read(f"assets/minecraft/models/{name.split(':')[-1]}.json")), {}, None
    while True:
        textures = {**m.get("textures", {}), **textures}
        elements = elements or m.get("elements")
        if "parent" not in m:
            break
        m = json.loads(JAR.read(f"assets/minecraft/models/{m['parent'].split(':')[-1]}.json"))
    resolved = {}
    for k, v in textures.items():
        while v.startswith("#") and v[1:] in textures:
            v = textures[v[1:]]
        if not v.startswith("#"):
            resolved["#" + k] = texture(v)
    return {"elements": elements}, resolved


def box(frm, to, uv, size=64):
    """One entity-style box: uv maps face -> pixel rect on a size x size sheet."""
    return {"from": frm, "to": to, "faces": {f: {"texture": "#t", "uv": [c * 16 / size for c in r]} for f, r in uv.items()}}


ENTITY = {   # drawn in game by block entity renderers, so stood in for here
    "chest": ("entity/chest/normal", [
        box([1, 0, 1], [15, 10, 15], {"north": (14, 43, 28, 33), "west": (0, 43, 14, 33)}),
        box([1, 9, 1], [15, 14, 15], {"north": (14, 19, 28, 14), "west": (0, 19, 14, 14), "up": (14, 0, 28, 14)}),
        box([7, 7, 0], [9, 11, 1], {"north": (1, 5, 3, 1), "west": (0, 5, 1, 1), "up": (1, 0, 3, 1)})]),
    "red_bed": ("entity/bed/red", [
        box([0, 3, -8], [16, 9, 24], {"up": (6, 6, 22, 38), "west": (0, 6, 6, 38), "north": (6, 0, 22, 6)})]),
    "skeleton_skull": ("entity/skeleton/skeleton", [
        box([4, 4, 4], [12, 12, 12], {"north": (8, 8, 16, 16), "west": (0, 8, 8, 16), "up": (8, 0, 16, 8)})]),
    "white_banner": ("entity/banner_base", [
        box([2, -6, 7], [14, 18, 8], {"north": (1, 1, 21, 41), "west": (0, 1, 1, 41), "up": (1, 0, 21, 1)}),
        box([7, -10, 8], [9, 20, 9], {"north": (44, 2, 46, 44), "west": (44, 2, 46, 44), "up": (44, 0, 46, 2)})]),
    "decorated_pot": ("entity/decorated_pot/decorated_pot_side", [
        box([1, 0, 1], [15, 16, 15], {"north": (0, 16, 16, 0), "west": (0, 16, 16, 0), "up": (2, 2, 14, 14)})]),
}
ICONS = {}


def item(name):
    """A 16x16 item icon, kept at the mock's scale."""
    if name in ICONS:
        return ICONS[name]
    px = 16 * SCALE
    base = {"potted_fern": "flower_pot"}.get(name, name)
    entry = f"assets/minecraft/models/item/{base}.json"
    spec = json.loads(JAR.read(entry)) if entry in JAR.namelist() else {"parent": f"block/{base}"}
    layer = spec.get("textures", {}).get("layer0")
    if name == "table":   # Handcrafted's oak table, near enough
        plank = texture("block/oak_planks")
        legs = [([x, 0, z], [x + 3, 13, z + 3]) for x in (1, 12) for z in (1, 12)]
        faces = {f: {"texture": "#t"} for f in ("north", "west", "up")}
        img = view({"elements": [{"from": a, "to": b, "faces": faces} for a, b in [([0, 13, 0], [16, 16, 16])] + legs]},
                   {"#t": plank}, yaw=-135, pitch=30, px=0.62 * SCALE, size=px)
    elif name in ENTITY:
        path, elements = ENTITY[name]
        tex = texture(path)
        size = 16 if "pot_side" in path else 64
        if size == 16:
            for e in elements:
                for f in e["faces"].values():
                    f["uv"] = [c * 4 if c <= 4 else c for c in f["uv"]]
        if tex.height < tex.width:   # a 64x32 skin
            square = Image.new("RGBA", (tex.width, tex.width))
            square.paste(tex)
            tex = square
        img = view({"elements": elements}, {"#t": tex}, yaw=-135, pitch=30, px=0.62 * SCALE if name != "red_bed" else 0.5 * SCALE, size=px)
        if name == "white_banner":
            img = view({"elements": elements}, {"#t": tex}, yaw=-160, pitch=10, px=0.5 * SCALE, size=px)
    elif layer:
        img = texture(layer).resize((px, px), Image.NEAREST)
    else:
        m, textures = model(spec["parent"])
        img = view(m, textures, yaw=-135, pitch=30, px=0.62 * SCALE, size=px)
    ICONS[name] = img
    return img


# ---- Scoring (RoomScore) ----------------------------------------------------------------------------------------

def furniture():
    rows = {}
    for f in sorted((EXILE / "data/exile_core/exile/furniture").glob("*.json")):
        rows.update({k: v for k, v in json.loads(f.read_text()).items() if isinstance(v, dict)})
    return rows


ROWS = furniture()


def row_of(name):
    tag = {"red_bed": "#minecraft:beds", "oak_stairs": "#minecraft:wooden_stairs", "red_carpet": "#minecraft:wool_carpets",
           "white_banner": "#minecraft:banners", "potted_fern": "#minecraft:flower_pots", "flower_pot": "minecraft:flower_pot"}
    return ROWS[tag.get(name, "minecraft:" + name)]


GRADES = {"bare": 0, "plain": 3, "pleasant": 6, "handsome": 10, "beautiful": 15, "splendid": 20}


class Room:
    def __init__(self, kind, cells, pieces, doors, windows, storey=0, lamps=None, bare=0.0, litter=0, seen=None):
        self.seen = seen   # what the Realtor made of it: grade, praise, fault, and whether it has changed since
        self.kind, self.cells, self.pieces, self.doors, self.windows, self.storey = kind, cells, pieces, doors, windows, storey
        by = {}
        for x, z, name in pieces:
            r = row_of(name)
            by.setdefault(r["category"], []).append((r["value"], name))
        self.lamps = len(by.get("lamp", [])) + len(windows) if lamps is None else lamps
        self.floor = len(cells)
        self.size, self.light = min(1.25, 0.5 + self.floor / 48), min(1, 0.6 + 0.1 * self.lamps)
        self.finish, self.litter = 1 - 0.4 * bare, litter
        self.problems = [] if self.lamps else ["no_light"]
        self.parts, quality, looks = [], 0, GRADES[seen[0]] if seen else 0
        for cat, vs in by.items():
            vs.sort(key=lambda v: -v[0])
            value = sum(v * 0.5 ** k for k, (v, _) in enumerate(vs))
            nxt = vs[0][0] - value / 2
            scale = self.size * self.light * (self.finish if cat in AESTHETIC else 1)
            self.parts.append((cat, len(vs), value * scale, nxt * scale, vs[0][1]))
            if cat not in AESTHETIC:
                quality += value
        self.parts.sort(key=lambda p: (-p[2], p[0]))
        quality *= self.size * self.light
        off = min(looks, 2 * litter)
        self.quality, self.looks = max(0, quality - (2 * litter - off)), looks - off
        self.score = 0 if self.problems else self.quality + self.looks
        self.tier = 0 if self.score <= 0 else int(min(5, 1 + self.score // 12))
        self.share = 0.0

    def name(self):
        return tr("exile_core.room." + self.kind)


class House:
    def __init__(self, width, depth, rooms, front, half=70.0, top=3.0):
        self.width, self.depth, self.rooms, self.front = width, depth, rooms, front
        seen = {}
        for r in sorted((r for r in rooms if r.score > 0), key=lambda r: -r.score):
            seen[r.kind] = seen.get(r.kind, 0) + 1
            r.share = {1: 1.0, 2: 0.25}.get(seen[r.kind], 0.0)
        self.score = sum(r.share * r.score for r in rooms)
        self.mult = 1 + (top - 1) * self.score / (self.score + half)


# ---- Drawing ----------------------------------------------------------------------------------------------------

class Page:
    def __init__(self, w=640, h=360, ground=(0x35, 0x4A, 0x2C, 255)):
        self.im = Image.new("RGBA", (w * SCALE, h * SCALE), ground)
        self.w, self.h = w, h

    def fill(self, x0, y0, x1, y1, c, a=255):
        if x1 <= x0 or y1 <= y0:
            return
        self.im.alpha_composite(Image.new("RGBA", ((x1 - x0) * SCALE, (y1 - y0) * SCALE), rgba(c, a)), (x0 * SCALE, y0 * SCALE))

    def sprite(self, name, x, y, w=None, h=None, tint=None):
        img = Image.open(SPRITES / f"{name}.png").convert("RGBA")
        meta = SPRITES / f"{name}.png.mcmeta"
        w, h = w or img.width, h or img.height
        scaling = json.loads(meta.read_text())["gui"]["scaling"] if meta.exists() else {"type": "stretch"}
        if scaling["type"] == "nine_slice":
            img = nine(img, w, h, scaling["border"])
        elif scaling["type"] == "tile":
            tiled = Image.new("RGBA", (w, h))
            for ty in range(0, h, img.height):
                for tx in range(0, w, img.width):
                    tiled.paste(img, (tx, ty))
            img = tiled
        if tint:
            bands = [b.point(lambda v, f=f: min(255, int(v * f))) for b, f in zip(img.split()[:3], tint)]
            img = Image.merge("RGBA", bands + [img.split()[3]])
        self.im.alpha_composite(img.resize((w * SCALE, h * SCALE), Image.NEAREST), (x * SCALE, y * SCALE))

    def item(self, name, x, y, size=16, alpha=1.0):
        img = item(name)
        if size != 16:
            img = img.resize((size * SCALE, size * SCALE), Image.LANCZOS)
        if alpha < 1:
            img = img.copy()
            img.putalpha(img.split()[3].point(lambda v: int(v * alpha)))
        self.im.alpha_composite(img, (x * SCALE, y * SCALE))

    def text(self, s, x, y, c, shadow=False, big=1.0):
        layer = Image.new("RGBA", (FONT.width(s) + 8, 14))
        FONT.draw(layer, s, 2, 3, rgba(c), shadow)
        k = SCALE * big
        layer = layer.resize((round(layer.width * k), round(layer.height * k)), Image.NEAREST)
        self.im.alpha_composite(layer, (round(x * SCALE - 2 * k), round(y * SCALE - 3 * k)))

    def right(self, s, x, y, c):
        self.text(s, x - FONT.width(s), y, c)

    def outline(self, x0, y0, x1, y1, c, a=255):
        for r in ((x0, y0, x1, y0 + 1), (x0, y1 - 1, x1, y1), (x0, y0 + 1, x0 + 1, y1 - 1), (x1 - 1, y0 + 1, x1, y1 - 1)):
            self.fill(*r, c, a)

    def tooltip(self, lines, x, y):
        """Vanilla's tooltip; a line is a list of (text, colour) and ('sprite', name) pieces."""
        def width(line):
            return sum(9 if p[0] == "sprite" else FONT.width(p[0]) + 1 for p in line)
        w = max(width(line) for line in lines) + 1
        h = 8 if len(lines) == 1 else 10 * len(lines)
        x = min(x, self.w - w - 8)
        self.fill(x - 3, y - 4, x + w + 3, y + h + 4, 0x100010, 0xF0)
        self.fill(x - 4, y - 3, x + w + 4, y + h + 3, 0x100010, 0xF0)
        self.outline(x - 3, y - 3, x + w + 3, y + h + 3, 0x38109A, 0xA0)
        for n, line in enumerate(lines):
            tx, ty = x, y + n * 10 + (2 if n else 0)
            for p in line:
                if p[0] == "sprite":
                    self.sprite(p[1], tx, ty, 8, 8)
                    tx += 9
                else:
                    self.text(p[0], tx, ty, p[1], shadow=True)
                    tx += FONT.width(p[0]) + 1

    def cursor(self, x, y):
        for i in range(9):
            self.fill(x, y + i, x + 1 + min(i, 6) * (i < 8), y + i + 1, 0x000000)
        for i in range(1, 8):
            self.fill(x + 1, y + i, x + max(1, min(i, 5)), y + i + 1, 0xFFFFFF)


def nine(img, w, h, border):
    b = border if isinstance(border, dict) else {k: border for k in ("left", "right", "top", "bottom")}
    l, r, t, bo = min(b["left"], w // 2), min(b["right"], w // 2), min(b["top"], h // 2), min(b["bottom"], h // 2)
    out = Image.new("RGBA", (w, h))
    xs = [(0, l, 0, l), (b["left"], img.width - b["right"], l, w - r), (img.width - r, img.width, w - r, w)]
    ys = [(0, t, 0, t), (b["top"], img.height - b["bottom"], t, h - bo), (img.height - bo, img.height, h - bo, h)]
    for sx0, sx1, dx0, dx1 in xs:
        for sy0, sy1, dy0, dy1 in ys:
            if dx1 <= dx0 or dy1 <= dy0 or sx1 <= sx0 or sy1 <= sy0:
                continue
            part = img.crop((sx0, sy0, sx1, sy1))
            for ty in range(dy0, dy1, part.height):
                for tx in range(dx0, dx1, part.width):
                    out.paste(part.crop((0, 0, min(part.width, dx1 - tx), min(part.height, dy1 - ty))), (tx, ty))
    return out


def book(p):
    """LedgerBook: the cover, its tabs and the open chapter's slips."""
    p.fill(0, 0, p.w, p.h, 0x100A06, 0xB0)
    chapters = [("diary", 0x8A2A22), ("self", 0x5A3A7A), ("home", 0x7A4A2A), ("skills", 0x9A6A2A), ("world", 0x2A4A6A),
                ("nature", 0x3E6A2A), ("craft", 0x6A3A5A)]
    for i, (name, cloth) in enumerate(chapters + [("settings", 0x5A5A62)]):
        on, y = name == "home", 31 + i * 27 if name != "settings" else 350 - 14 - 24
        lit = 1.25 if on else 1
        p.sprite("tab", 605, y, 27 + 3 * on, 24, tint=[(cloth >> s & 255) / 220 * lit for s in (16, 8, 0)])
        p.sprite("chapter/" + name, 614 + 3 * on, y + 4, 16, 16)
    x = LX - 4
    for name in ("Home", "Meals"):
        on, w = name == "Home", FONT.width(name) + 14
        p.sprite("slip_on" if on else "slip", x, 5 + (0 if on else 2), w, 18)
        p.text(name, x + 7, 8 + (0 if on else 2), INK if on else 0x6A5438)
        x += w + 2
    p.sprite("cover", 5, 17, 608, 333)
    p.sprite("page_left", 12, 23, 297, 320)
    p.sprite("page_right", 309, 23, 297, 320)
    for n, cx in ((7, 160), (8, 457)):
        s = f"- {n} -"
        p.text(s, cx - FONT.width(s) // 2, 329, FADED)


def header(p, s, x):
    p.text(s[0], x, TOP, RED, big=1.25)
    p.text(s[1:], x + round(FONT.advance(s[0]) * 1.25), TOP, INK, big=1.25)
    p.sprite("flourish", x, TOP + 12, W, 5)


def hearths(p, tier, x, y, size):
    for k in range(5):
        px = x + k * (size + 1)
        p.fill(px, y, px + size, y + size, GOLD if k < tier else EDGE)
        if k < tier:
            p.fill(px + 1, y, px + size - 1, y + 1, 0xE8C860)


def lack(p, x, y, size=8):
    p.item("lantern", x, y, size)
    for i in range(size):
        p.fill(x + i, y + size - 1 - i, x + i + 1 + size // 16, y + size - i, RED)


def mix(a, b, f):
    return sum(round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * max(0, min(1, f))) << s for s in (16, 8, 0))


def plan(p, house, x, y, area_h, selected, shade):
    storeys = max(r.storey for r in house.rooms)
    shown = selected.storey
    ax, aw = x, W
    if storeys:
        foot = y + area_h // 2 + (storeys + 1) * 7 // 2
        for s in range(storeys + 1):
            sy = foot - (s + 1) * 7
            p.fill(x, sy, x + 8, sy + 5, INK)
            p.fill(x + 1, sy + 1, x + 7, sy + 4, BRASS if s == shown else SHADE)
        ax, aw = x + 12, W - 12
    cell = max(1, min(24, aw // (house.width + 2), area_h // (house.depth + 2)))
    ox = ax + (aw - cell * (house.width + 2)) // 2 + cell
    oy = y + (area_h - cell * (house.depth + 2)) // 2 + cell
    rooms = [r for r in house.rooms if r.storey == shown]
    owner = {c: r for r in rooms for c in r.cells}

    def at(c):
        return ox + c[0] * cell, oy + c[1] * cell

    walls = {(cx + dx, cz + dz) for cx, cz in owner for dx in (-1, 0, 1) for dz in (-1, 0, 1)} - set(owner)
    for c in walls:
        px, py = at(c)
        p.fill(px, py, px + cell, py + cell, WALL)
    most = max([1] + [r.quality if shade == "quality" else r.looks for r in house.rooms])
    for c, r in owner.items():
        px, py = at(c)
        wash = WASH.get(r.kind, SHADE) if shade == "kind" else mix(PAPER, QUALITY_INK if shade == "quality" else LOOKS_INK,
                                                                    (r.quality if shade == "quality" else r.looks) / most)
        p.fill(px, py, px + cell, py + cell, wash)
        if cell >= 8:
            p.fill(px + cell - 1, py, px + cell, py + cell, INK, 0x14)
            p.fill(px, py + cell - 1, px + cell - 1, py + cell, INK, 0x14)
    def along(c, colour):
        (px, py), m = at(c), cell // 3
        if (c[0], c[1] - 1) in owner or (c[0], c[1] + 1) in owner:
            p.fill(px, py + m, px + cell, py + cell - m, colour)
        else:
            p.fill(px + m, py, px + cell - m, py + cell, colour)

    for r in rooms:
        for c in r.windows:
            along(c, GLASS)
        for c in r.doors:
            px, py = at(c)
            p.fill(px, py, px + cell, py + cell, PAPER)
            along(c, BRASS if c in house.front else DOOR)
    for r in rooms:
        for x0, z0, name in sorted(r.pieces, key=lambda q: row_of(q[2])["category"] != "rug"):
            px, py = at((x0, z0))
            cat = row_of(name)["category"]
            symbol = {"anvil": "workbench", "tableware": "pot"}.get(cat, cat)
            size = 16 if cell >= 16 else 12 if cell >= 12 else 8
            p.sprite("plan/" + (symbol if (SPRITES / f"plan/{symbol}.png").exists() else "piece"), px + (cell - size) // 2, py + (cell - size) // 2, size, size)
    for c, r in owner.items():
        if r is not selected:
            continue
        px, py = at(c)
        for dx, dz, rect in ((1, 0, (cell - 1, 0, cell, cell)), (-1, 0, (0, 0, 1, cell)), (0, 1, (0, cell - 1, cell, cell)), (0, -1, (0, 0, cell, 1))):
            if owner.get((c[0] + dx, c[1] + dz)) is not r:
                p.fill(px + rect[0], py + rect[1], px + rect[2], py + rect[3], RED)
    for r in rooms:
        if r.problems:
            lack(p, ox + sum(c[0] for c in r.cells) * cell // len(r.cells) + cell // 2 - 8, oy + sum(c[1] for c in r.cells) * cell // len(r.cells) + cell // 2 - 8, 16)


def north(p, x, y):
    for i in range(3):
        p.fill(x + 2 - i, y + i, x + 3 + i, y + i + 1, FADED)
    p.fill(x + 2, y + 3, x + 3, y + 8, FADED)


def home(p, house, selected, shade="kind"):
    header(p, ledger("home_title"), LX)
    x, y, foot = LX, TOP + 20, BOTTOM - 24
    p.text(ledger("here", 18, 46), x, BOTTOM - 9, FADED)
    order = sorted(house.rooms, key=lambda r: -r.score)
    rows_top = foot - 4 - len(order) * 11
    head = rows_top - 11
    a_right = x + W - 30 - 4
    q_right = a_right - 34
    north(p, x + 1, head)
    p.sprite("stat/quality", q_right - 8, head + 1, 8, 8)
    p.sprite("stat/aesthetics", a_right - 8, head + 1, 8, 8)
    p.fill(x, head + 10, x + W, head + 11, EDGE)
    plan(p, house, x, y, head - 4 - y, selected, shade)
    for i, r in enumerate(order):
        ry, on, counts = rows_top + i * 11, r is selected, not r.problems and r.share > 0
        if on:
            p.fill(x - 3, ry - 1, x + W + 3, ry + 10, 0x8C785A, 0x33)
        p.fill(x, ry + 1, x + 6, ry + 7, INK)
        p.fill(x + 1, ry + 2, x + 5, ry + 6, WASH.get(r.kind, SHADE))
        p.text(r.name() + (" ¼" if 0 < r.share < 1 else ""), x + 10, ry, RED if on else INK if counts else FADED)
        for k in range(len(r.problems)):
            lack(p, q_right - 34 + 6 - 9 * (k + 1), ry - 1)
        p.right(num(r.quality), q_right, ry, INK if counts else FADED)
        p.right(num(r.looks) if r.seen else "–", a_right, ry, RED if r.seen and r.seen[3] else INK if counts and r.seen else FADED)
        hearths(p, r.tier, x + W - 30, ry + 1, 5)
    p.fill(x, foot - 3, x + W, foot - 2, INK)
    p.text(ledger("home", num(house.score)), x, foot, INK)
    p.right(num(sum(r.share * r.quality for r in house.rooms)), q_right, foot, INK)
    p.right(num(sum(r.share * r.looks for r in house.rooms)), a_right, foot, INK)
    p.right(f"×{house.mult:.2f}", x + W, foot, RESONANT)
    return room_page(p, selected)


def room_page(p, r):
    """HomeRoomPage; returns where each cell was drawn, for the pointer."""
    x, y, where = RX, TOP, {}
    header(p, r.name(), x)
    hearths(p, r.tier, x + W - 45, y + 2, 8)
    sx, sy = x + W - 57, y + 2
    p.fill(sx + 1, sy, sx + 7, sy + 8, RED)
    p.fill(sx, sy + 1, sx + 8, sy + 7, RED)
    p.fill(sx + 2, sy + 2, sx + 4, sy + 3, 0xFFFFFF, 0x55)
    y += 19
    for problem in r.problems:
        lack(p, x, y)
        p.text(ledger("lack." + problem), x + 12, y, RED)
        y += 11
    y = section(p, "quality", num(r.quality), r.quality / 48, 0xB8782E, x, y + 3)
    y = pieces(p, r, False, USES, CELL_H, x, y, where)
    y = section(p, "aesthetics", num(r.looks) if r.seen else "–", r.looks / 20, LOOKS_INK, x, max(y + 7, (TOP + BOTTOM) // 2 + 4))
    verdict(p, r, x + 20, y - 2, where)
    pieces(p, r, True, LOOKS, 22, x, y + 17, where)
    fy, step = BOTTOM - 18, W // 4
    p.fill(x, fy - 4, x + W, fy - 3, EDGE)
    p.sprite("stat/room_size", x, fy)
    p.text("×" + num(r.size, 2), x + 19, fy + 4, RED if r.size < 1 else INK)
    p.item("lantern", x + step, fy)
    p.text("×" + num(r.light, 2), x + step + 19, fy + 4, RED if r.light < 1 else INK)
    p.sprite("stat/room_walls", x + 2 * step, fy)
    worked = 100 - round((1 - r.finish) / 0.4 * 100)
    p.text(f"{worked}%", x + 2 * step + 19, fy + 4, RED if worked < 100 else INK)
    return where


def section(p, stat, value, share, ink, x, y):
    p.sprite("stat/" + stat, x, y)
    p.text(ledger(stat), x + 20, y, INK)
    p.right(value, x + W, y, INK)
    bx, bw, by = x + 20, W - 20, y + 10
    p.fill(bx + 1, by, bx + bw - 1, by + 1, FADED)
    p.fill(bx + 1, by + 4, bx + bw - 1, by + 5, FADED)
    p.fill(bx, by + 1, bx + 1, by + 4, FADED)
    p.fill(bx + bw - 1, by + 1, bx + bw, by + 4, FADED)
    p.fill(bx + 1, by + 1, bx + bw - 1, by + 4, SHADE)
    fill = round((bw - 2) * max(0, min(1, share)))
    if fill:
        p.fill(bx + 1, by + 1, bx + 1 + fill, by + 4, ink)
        p.sprite("hatch", bx + 1, by + 1, fill, 3)
    return y + 20


def verdict(p, r, x, y, where):
    """The Realtor's grade, then what they praised and, struck through, what they faulted."""
    grade = ledger("grade." + r.seen[0]) if r.seen else ledger("unassessed")
    p.text(grade, x, y + 4, INK if r.seen else FADED)
    where["grade"] = (x, y)
    if not r.seen:
        return
    if r.seen[3]:
        p.text(ledger("assessed_changed"), x + FONT.width(grade) + 8, y + 4, RED)
    right = x + W - 20
    for aspect, fault in ((r.seen[2], True), (r.seen[1], False)):
        if aspect == "none":
            continue
        ax = right - 16
        sprite = {"walls": "stat/room_walls", "space": "stat/room_size", "furniture": "stat/quality"}.get(aspect)
        if sprite:
            p.sprite(sprite, ax, y)
        else:
            p.item({"light": "lantern", "colour": "magenta_dye", "tidiness": "brush"}.get(aspect, "painting"), ax, y)
        for i in range(16 if fault else 7):
            if fault:
                p.fill(ax + i, y + 15 - i, ax + i + 2, y + 16 - i, RED)
            else:
                py = y + 10 + (3 + i if i < 2 else 5 - (i - 2))
                p.fill(ax + 10 + i, py, ax + 11 + i, py + 2, 0x3E7A34)
        where["fault" if fault else "praise"] = (ax, y)
        right -= 22


def pieces(p, r, aesthetic, kinds, cell_h, x, y, where):
    col, columns = 0, W // CELL
    parts = [q for q in r.parts if (q[0] in AESTHETIC) == aesthetic]
    for cat, count, adds, nxt, name in parts:
        if col == columns:
            col, y = 0, y + cell_h
        cx = x + col * CELL
        p.fill(cx, y, cx + 18, y + 18, EDGE)
        p.fill(cx + 1, y + 1, cx + 17, y + 17, SHADE)
        p.item(name, cx + 1, y + 1)
        if count > 1:
            p.text(str(count), cx + 18 - FONT.width(str(count)), y + 10, 0xFFFFFF, shadow=True)
        where[cat] = (cx, y)
        col += 1
        if aesthetic:
            continue
        s = num(adds)
        p.text(s, cx + (18 - FONT.width(s)) // 2 + 1, y + 20, INK)
        if nxt >= 0.05:
            s = "+" + num(nxt)
            p.text(s, cx + (18 - FONT.width(s)) // 2 + 1, y + 29, GOLD)
    have = {q[0] for q in parts}
    for cat, name in kinds.items():
        if cat in have:
            continue
        if col == columns:
            col, y = 0, y + cell_h
        cx = x + col * CELL
        p.item(name, cx + 1, y + 1, alpha=0.28)
        for i in range(0, 18, 4):
            for rect in ((cx + i, y, cx + i + 2, y + 1), (cx + i, y + 17, cx + i + 2, y + 18), (cx, y + i, cx + 1, y + i + 2), (cx + 17, y + i, cx + 18, y + i + 2)):
                p.fill(*rect, FADED)
        where[cat] = (cx, y)
        col += 1
    return y + cell_h


def part_tip(p, r, cat, at):
    _, count, adds, nxt, name = next(q for q in r.parts if q[0] == cat)
    p.fill(at[0], at[1], at[0] + 18, at[1] + 18, SHADE)
    p.item(name, at[0] + 1, at[1] + 1)
    p.cursor(at[0] + 12, at[1] + 10)
    p.tooltip([[(ledger("piece", tr("exile_core.furnishing." + cat), count), 0xFFAA00)], [(ledger("piece_adds", num(adds, 2)), 0xFFFFFF)],
               [(ledger("piece_next" if nxt >= 0.05 else "piece_full", num(nxt, 2)), 0xAAAAAA)]], at[0] + 26, at[1] + 4)


# ---- The houses -------------------------------------------------------------------------------------------------

def cells(x0, z0, w, d):
    return [(x, z) for z in range(z0, z0 + d) for x in range(x0, x0 + w)]


def cottage():
    kitchen = Room("kitchen", cells(0, 0, 6, 4), [(0, 0, "smoker"), (1, 0, "furnace"), (2, 0, "cauldron"), (3, 0, "barrel"), (4, 0, "barrel"),
                   (2, 2, "oak_stairs"), (4, 2, "oak_stairs"), (5, 0, "lantern"), (0, 3, "lantern"), (5, 3, "potted_fern")],
                   [(6, 1), (1, 4)], [(2, -1), (4, -1), (-1, 1)], seen=("plain", "light", "decoration", False))
    bedroom = Room("bedroom", cells(7, 0, 5, 4), [(7, 0, "red_bed"), (8, 0, "chest"), (11, 0, "lantern"), (11, 3, "bookshelf"), (10, 3, "oak_stairs"),
                   (8, 2, "red_carpet"), (9, 2, "red_carpet"), (9, 0, "painting"), (10, 0, "painting"), (7, 3, "potted_fern"), (11, 1, "decorated_pot")],
                   [(6, 1), (12, 1), (9, 4)], [(8, -1), (10, -1)], seen=("handsome", "decoration", "space", False))
    study = Room("study", cells(13, 0, 3, 4), [(13, 0, "bookshelf"), (14, 0, "bookshelf"), (15, 0, "bookshelf"), (15, 2, "lectern"), (14, 2, "oak_stairs"),
                 (13, 3, "lantern"), (15, 3, "skeleton_skull"), (14, 3, "red_carpet")], [(12, 1)], [(14, -1), (16, 1), (16, 2)], seen=("pleasant", "light", "space", True))
    workshop = Room("workshop", cells(0, 5, 8, 4), [(0, 5, "crafting_table"), (2, 5, "smithing_table"), (3, 5, "grindstone"), (4, 5, "stonecutter"), (7, 5, "chest"),
                    (6, 5, "chest"), (0, 8, "anvil"), (4, 7, "oak_stairs"), (7, 8, "lantern")], [(1, 4), (-1, 7), (8, 7)], [(3, 9), (5, 9)], bare=0.45, seen=("bare", "none", "walls", False))
    store = Room("storehouse", cells(9, 5, 7, 4), [(9, 5, "barrel"), (10, 5, "barrel"), (11, 5, "barrel"), (15, 5, "chest"), (15, 6, "chest"), (15, 8, "chest")],
                 [(8, 7), (9, 4)], [], lamps=0)
    loft = Room("bedroom", cells(7, 0, 5, 4), [(7, 0, "red_bed"), (8, 0, "chest"), (11, 3, "lantern")], [(9, 4)], [(8, -1)], storey=1)
    return House(16, 9, [kitchen, bedroom, study, workshop, store, loft], {(-1, 7)})


def shelter():
    room = Room("bedroom", cells(0, 0, 5, 4), [(0, 0, "red_bed"), (4, 0, "chest"), (4, 1, "crafting_table"), (4, 3, "furnace")], [(2, 4)], [], lamps=2, bare=0.9)
    return House(5, 4, [room], {(2, 4)})


def tooltips():
    p = Page(330, 204, (0x2A, 0x2A, 0x2E, 255))
    names = {"oak_stairs": "Oak Stairs", "painting": "Painting", "potted_fern": "Flower Pot", "bookshelf": "Bookshelf"}
    x, y = 14, 16
    for name, shown in names.items():
        r = row_of(name)
        stat = "aesthetics" if r["category"] in AESTHETIC else "quality"
        icon = "flower_pot" if name == "potted_fern" else name
        p.item(icon, x, y - 4)
        p.tooltip([[(shown, 0xFFFFFF)], [("sprite", "stat/" + stat), (str(r["value"]), 0xAAAAAA)]], x + 28, y)
        p.item(icon, x + 140, y - 4)
        p.tooltip([[(shown, 0xFFFFFF)], [(tr("tooltip.exile_core.furnishing." + stat, r["value"], tr("exile_core.furnishing." + r["category"])), 0xAAAAAA)]], x + 168, y)
        y += 34
    part_tip(p, cottage().rooms[1], "storage", (x - 2, y - 2))
    return p


def main(out):
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    house = cottage()
    bedroom, kitchen = house.rooms[1], house.rooms[0]
    p = Page()
    book(p)
    where = home(p, house, bedroom)
    p.cursor(where["fault"][0] + 12, where["fault"][1] + 12)
    p.tooltip([[(ledger("fault.space"), 0xFFFFFF)]], where["fault"][0] - 60, where["fault"][1] + 30)
    p.im.save(out / "home-bedroom-mock.png")
    p = Page()
    book(p)
    home(p, house, kitchen, "aesthetics")
    order = len(house.rooms)
    hy = BOTTOM - 24 - 4 - order * 11 - 11
    p.cursor(LX + W - 40, hy + 4)
    p.tooltip([[(ledger("aesthetics"), 0xFFAA00)], [(ledger("aesthetics_tip"), 0xFFFFFF)]], 60, hy + 18)
    p.im.save(out / "home-aesthetics-mock.png")
    p = Page()
    book(p)
    house = shelter()
    where = home(p, house, house.rooms[0])
    p.cursor(where["grade"][0] + 30, where["grade"][1] + 8)
    p.tooltip([[(ledger("unassessed_tip"), 0xFFFFFF)]], where["grade"][0] + 44, where["grade"][1] + 22)
    p.im.save(out / "home-shelter-mock.png")
    tooltips().im.save(out / "home-tooltips-mock.png")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else ROOT / "docs/media/gui")
