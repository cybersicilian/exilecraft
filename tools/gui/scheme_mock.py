"""Mock-ups of the alchemist's scheme (the brew map held up beside a filled cauldron), drawn in GUI pixels as the game
would draw them. Every piece sits at its art's own size (no 16-to-10 px squeeze) and text at the GUI's own scale, so
what a mock shows is what SchemeOverlay can draw.

    python3 tools/gui/scheme_mock.py OUT_DIR
"""
import io
import math
import random
import sys
import zipfile
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from mcfont import CLIENT_JAR, Font  # noqa: E402

ART = Path(__file__).parents[2] / "mods/exile-core/src/main/resources/assets/exile_core/textures/alchemy"
INK, PAPER, PAPER_DARK = (0x3B, 0x24, 0x14), (0xEA, 0xDC, 0xB8), (0xD8, 0xC6, 0x9C)
CURDLE, EMBER = (0x6A, 0x2A, 0x1A), (0xE0, 0x70, 0x20)
W, H = 640, 360   # a 1080p window at GUI scale 3


def rgba(c, a=255):
    return (*c, a)


class Canvas:
    def __init__(self, img):
        self.img, self.px = img, img.load()

    def dot(self, x, y, c):
        x, y = int(x), int(y)
        if 0 <= x < self.img.width and 0 <= y < self.img.height:
            if c[3] < 255:
                r, g, b, _ = self.px[x, y]
                a = c[3] / 255
                c = (round(r + (c[0] - r) * a), round(g + (c[1] - g) * a), round(b + (c[2] - b) * a), 255)
            self.px[x, y] = c

    def fill(self, x0, y0, x1, y1, c):
        for y in range(int(y0), int(y1)):
            for x in range(int(x0), int(x1)):
                self.dot(x, y, c)

    def blit(self, path, x, y, size=16):
        art = Image.open(path).convert("RGBA")
        if art.size != (size, size):
            art = art.resize((size, size), Image.NEAREST)
        self.img.alpha_composite(art, (int(x), int(y)))

    def outlined(self, path, x, y):
        """Art with a one-pixel paper outline, so the marker stands clear of the icons around it."""
        art = Image.open(path).convert("RGBA")
        cut = Image.new("RGBA", art.size, rgba(PAPER))
        cut.putalpha(art.getchannel("A"))
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            self.img.alpha_composite(cut, (int(x) + dx, int(y) + dy))
        self.img.alpha_composite(art, (int(x), int(y)))

    def circle(self, cx, cy, r, c, dash=1):
        """A whole-pixel ring (midpoint), so the rim is one unbroken line; dash > 1 leaves gaps that long."""
        x, y, err, seen, step = r, 0, 1 - r, set(), 0
        while x >= y:
            for dx, dy in ((x, y), (y, x), (-y, x), (-x, y), (-x, -y), (-y, -x), (y, -x), (x, -y)):
                if (dx, dy) not in seen and (dash <= 1 or (step // dash) % 2 == 0):
                    seen.add((dx, dy))
                    self.dot(cx + dx, cy + dy, c)
            step += 1
            y += 1
            if err < 0:
                err += 2 * y + 1
            else:
                x -= 1
                err += 2 * (y - x) + 1

    def line(self, ax, ay, bx, by, c, dash=1):
        ax, ay, bx, by = round(ax), round(ay), round(bx), round(by)
        dx, dy = abs(bx - ax), -abs(by - ay)
        sx, sy = (1 if ax < bx else -1), (1 if ay < by else -1)
        err, i = dx + dy, 0
        while True:
            if dash <= 1 or (i // dash) % 2 == 0:
                self.dot(ax, ay, c)
            i += 1
            if ax == bx and ay == by:
                return
            e2 = 2 * err
            if e2 >= dy:
                err += dy
                ax += sx
            if e2 <= dx:
                err += dx
                ay += sy

    def frame(self, x0, y0, w, h):
        """The sheet: flat paper, one ink rule, a hairline inside it and a small diamond at each corner."""
        self.fill(x0, y0, x0 + w, y0 + h, rgba(PAPER))
        self.fill(x0, y0, x0 + w, y0 + 1, rgba(INK))
        self.fill(x0, y0 + h - 1, x0 + w, y0 + h, rgba(INK))
        self.fill(x0, y0, x0 + 1, y0 + h, rgba(INK))
        self.fill(x0 + w - 1, y0, x0 + w, y0 + h, rgba(INK))
        self.fill(x0 + 3, y0 + 3, x0 + w - 3, y0 + 4, rgba(PAPER_DARK))
        self.fill(x0 + 3, y0 + h - 4, x0 + w - 3, y0 + h - 3, rgba(PAPER_DARK))
        self.fill(x0 + 3, y0 + 3, x0 + 4, y0 + h - 3, rgba(PAPER_DARK))
        self.fill(x0 + w - 4, y0 + 3, x0 + w - 3, y0 + h - 3, rgba(PAPER_DARK))
        for (x, y) in ((x0, y0), (x0 + w - 1, y0), (x0, y0 + h - 1), (x0 + w - 1, y0 + h - 1)):
            for dx in range(-2, 3):
                for dy in range(-2 + abs(dx), 3 - abs(dx)):
                    self.dot(x + dx, y + dy, rgba(INK))


def sample_map(seed=7):
    """A pot like the one in Ian's screenshot: a water map, a small cleared middle, the marker near the centre."""
    rnd = random.Random(seed)
    effects = sorted(p.stem for p in (ART / "effect").glob("*.png"))
    nodes = []
    while len(nodes) < 62:
        a, d = rnd.uniform(0, math.tau), 8.3 * math.sqrt(rnd.random())
        x, y = math.sin(a) * d, math.cos(a) * d
        if all(math.hypot(x - n["x"], y - n["y"]) > 0.95 for n in nodes):
            nodes.append({"x": x, "y": y, "z": rnd.uniform(-2, 2), "effect": rnd.choice(effects)})
    nodes[0].update(x=0.9, y=-0.9, z=0.6, effect="second_wind" if (ART / "effect/second_wind.png").exists() else nodes[0]["effect"])
    return {"outer": 10.0, "inner": 8.6, "clear": 3.0, "depth": 4.0, "marker": (0.55, -0.55, 1.3),
            "path": [(1.3, -1.7), (2.4, -2.3)], "curdles": [(-1.4, 1.2, 0.55)], "nodes": nodes,
            "heat": 1, "pumps": 3, "brewed": 3, "label": 0, "catch": 1.5, "ghost": [(-0.6, -1.1), (-1.3, -0.6)]}


def chart(cv, font, m, right, top, radius, fog_pricks=True):
    """The plain chart: the fog hatched, fogged nodes as pin pricks, known effects at their art's own 16 px, the path as
    one unbroken line, words at the GUI's own size. Returns the sheet's box."""
    pad = 9
    size = 2 * (radius + pad)
    x0, y0 = right - size, top
    cx, cy = x0 + size // 2, y0 + size // 2
    k = radius / m["outer"]

    def to(x, y):
        return cx + x * k, cy - y * k

    cv.frame(x0, y0, size, size)
    clear = m["clear"] * k
    for y in range(-radius, radius + 1):   # the fog: a hatched wash outside what you've learned
        for x in range(-radius, radius + 1):
            if clear < math.hypot(x, y) <= radius:
                cv.dot(cx + x, cy + y, rgba(INK, 20))
                if (x + y) % 4 == 0:
                    cv.dot(cx + x, cy + y, rgba(INK, 42))
    cv.circle(cx, cy, radius + 1, rgba(INK))
    if m["outer"] > m["inner"]:
        cv.circle(cx, cy, round(m["inner"] * k), rgba(INK, 60))
    w = font.width("N")
    cv.fill(cx - w // 2 - 2, cy - radius - 5, cx + w // 2 + 3, cy - radius + 5, rgba(PAPER))
    font.draw(cv.img, "N", cx - w // 2, cy - radius - 4, rgba(INK))
    for (tx, ty) in ((1, 0), (0, 1), (-1, 0)):
        for j in range(3):
            cv.dot(cx + tx * (radius + 2 + j), cy + ty * (radius + 2 + j), rgba(INK))

    for (x, y, r) in m["curdles"]:
        px, py = to(x, y)
        rr = r * k
        for j in range(-int(rr) - 1, int(rr) + 2):
            for i in range(-int(rr) - 1, int(rr) + 2):
                d = math.hypot(i, j)
                if d <= rr:
                    cv.dot(px + i, py + j, rgba(CURDLE, 210 if d > rr - 1 else 80))

    mx, my, mz = m["marker"]
    known = []
    for i, n in enumerate(m["nodes"]):
        seen = math.hypot(n["x"], n["y"]) <= m["clear"] or math.hypot(n["x"] - mx, n["y"] - my) <= 2.5 or i == m["brewed"]
        px, py = round(to(n["x"], n["y"])[0]), round(to(n["x"], n["y"])[1])
        if seen:
            known.append((i, px, py))
        elif fog_pricks:   # a pin prick: something is there, not what
            cv.fill(px - 2, py - 2, px + 2, py + 2, rgba(PAPER))
            cv.fill(px - 1, py - 1, px + 1, py + 1, rgba(INK, 170))
    for (i, px, py) in known:   # the field of the effect being brewed, inked solid
        if i == m["label"]:
            cv.circle(px, py, round(m["catch"] * k), rgba(INK))
    px, py = to(mx, my)
    for (x, y) in m["path"]:
        qx, qy = to(x, y)
        cv.line(px, py, qx, qy, rgba(INK))
        px, py = qx, qy
    cv.fill(round(px) - 1, round(py) - 1, round(px) + 2, round(py) + 2, rgba(INK))
    gx, gy = m["path"][-1]   # the ghost of the herb in hand, from where the queued path ends
    for (dx, dy) in m["ghost"]:
        qx, qy = to(gx + dx, gy + dy)
        cv.line(px, py, qx, qy, rgba(INK, 160), dash=2)
        px, py, gx, gy = qx, qy, gx + dx, gy + dy
    cv.circle(round(px), round(py), 2, rgba(INK, 160))
    known.sort(key=lambda e: -math.hypot(m["nodes"][e[0]]["x"] - mx, m["nodes"][e[0]]["y"] - my))
    for (i, px, py) in known:   # farthest first, so the bottle's neighbours lie on top
        cv.blit(ART / "effect" / f"{m['nodes'][i]['effect']}.png", px - 8, py - 8)
        if i == m["brewed"]:
            cv.blit(ART / "seal.png", px + 2, py + 2, 8)
    px, py = to(mx, my)
    cv.outlined(ART / "marker_draught.png", round(px) - 8, round(py) - 13)

    return x0, y0, size, (cx, cy, k)


def label(cv, font, m, box):
    """The effect the bellows would brew now, on a tab hanging under the sheet: its icon and name."""
    x0, y0, size, _ = box
    n = m["nodes"][m["label"]]
    name = n["effect"].replace("_", "-").capitalize() + " flask"
    w = 6 + 16 + 4 + font.width(name) + 6 + m["pumps"] * 5 - 2
    tx, ty = x0 + (size - w) // 2, y0 + size - 1
    cv.fill(tx, ty, tx + w, ty + 19, rgba(INK))
    cv.fill(tx + 1, ty, tx + w - 1, ty + 18, rgba(PAPER))
    cv.blit(ART / "effect" / f"{n['effect']}.png", tx + 3, ty + 1)
    font.draw(cv.img, name, tx + 23, ty + 5, rgba(INK))
    x = tx + 23 + font.width(name) + 6
    for i in range(m["pumps"]):   # the bellows' pumps so far
        lit = i < m["heat"]
        cv.fill(x + i * 5, ty + 7, x + i * 5 + 3, ty + 10, rgba(EMBER if lit else INK, 255 if lit else 64))


def depth_tab(cv, m, box):
    """Depth, only while the brew is lifted or sunk: a slim tube on a tab at the sheet's left, the brew a bead in it and
    the named effect's depth a tick across it. Line them up."""
    x0, y0, size, _ = box
    mz, depth = m["marker"][2], m["depth"]
    gw, gh = 15, int(size * 0.62)
    gx, gy = x0 - gw + 1, y0 + (size - gh) // 2
    cv.fill(gx, gy, gx + gw, gy + gh, rgba(INK))
    cv.fill(gx + 1, gy + 1, gx + gw, gy + gh - 1, rgba(PAPER))
    t0, t1, mid = gx + 5, gx + 10, gy + gh // 2
    zk = (gh // 2 - 6) / depth
    for y in range(gy + 4, gy + gh - 4):
        cv.dot(t0, y, rgba(INK))
        cv.dot(t1, y, rgba(INK))
        if y > mid:
            cv.fill(t0 + 1, y, t1, y + 1, rgba(INK, 64))
    cv.fill(t0 - 2, mid, t1 + 3, mid + 1, rgba(INK))
    ny = round(mid - m["nodes"][m["label"]]["z"] * zk)
    cv.fill(gx + 1, ny, t0, ny + 1, rgba(INK))
    cv.fill(t1 + 1, ny, gx + gw - 1, ny + 1, rgba(INK))
    by = round(mid - mz * zk)
    cv.fill(t0 + 1, by - 1, t1, by + 2, rgba(EMBER))
    cv.fill(t0 + 2, by - 1, t1 - 1, by, rgba((0xFF, 0xC0, 0x80)))


def background():
    with zipfile.ZipFile(CLIENT_JAR) as z:
        tile = Image.open(io.BytesIO(z.read("assets/minecraft/textures/block/grass_block_top.png"))).convert("RGBA")
    tint = Image.new("RGBA", tile.size, (0x79, 0xC0, 0x5A, 255))
    tile = Image.composite(Image.blend(tile, tint, 0.0), tile, tile)
    px = tile.load()
    for y in range(tile.height):
        for x in range(tile.width):
            r, g, b, a = px[x, y]
            px[x, y] = (r * 0x79 // 255, g * 0xC0 // 255, b * 0x5A // 255, 255)
    tile = tile.resize((48, 48), Image.NEAREST)
    bg = Image.new("RGBA", (W, H))
    for y in range(0, H, 48):
        for x in range(0, W, 48):
            bg.paste(tile, (x, y))
    return bg


def render(out, **kw):
    cv = Canvas(background())
    font = Font()
    m = sample_map()
    radius = max(64, min(110, round(H * 0.24)))
    box = chart(cv, font, m, W - 6, 6, radius, **kw)
    label(cv, font, m, box)
    depth_tab(cv, m, box)
    cv.img.crop((W - 2 * radius - 70, 0, W, 2 * radius + 48)).resize(
        ((2 * radius + 70) * 3, (2 * radius + 48) * 3), Image.NEAREST).save(out)


if __name__ == "__main__":
    d = Path(sys.argv[1])
    d.mkdir(parents=True, exist_ok=True)
    render(d / "scheme-plain.png")
    render(d / "scheme-plain-nofog.png", fog_pricks=False)
