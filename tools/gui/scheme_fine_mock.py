"""The scheme drawn from the game's own fitted textures (tools/gui/alchemy_scheme/fit.py writes them), as SchemeSheet and
SchemeOverlay compose them (Ian, 2026-12-03: the plain chart "doesn't look to the same level of quality I would expect
in my UI"). Same layout and marks as scheme_mock.py; the sheet is drawn parchment, the fog a bank of chart clouds, the
effects medallions, the brew a flask, the depth a glass tube. GUI pixels throughout, art at its own size.

    python3 tools/gui/scheme_fine_mock.py OUT_DIR
"""
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from scheme_mock import ART, EMBER, H, INK, PAPER, W, Canvas, background, rgba, sample_map  # noqa: E402
from mcfont import Font  # noqa: E402

SCHEME = ART / "scheme"
LANG = json.loads((ART.parents[1] / "lang/en_us.json").read_text())
PAD, CORNER = 11, 24
WASH = (0xBE, 0xC1, 0xC4)
EDGE = (0x6F, 0x73, 0x78)


def art(name):
    return Image.open(SCHEME / f"{name}.png").convert("RGBA")


def sliced(src, w, h, corner=CORNER):
    """A sheet of any size from a drawn one: corners kept, edges and middle tiled, never stretched."""
    sw, sh = src.size
    mw, mh = sw - 2 * corner, sh - 2 * corner
    out = Image.new("RGBA", (w, h))

    def tile(box, x0, y0, x1, y1):
        bw, bh = box[2] - box[0], box[3] - box[1]
        for y in range(y0, y1, bh):
            for x in range(x0, x1, bw):
                out.paste(src.crop((box[0], box[1], box[0] + min(bw, x1 - x), box[1] + min(bh, y1 - y))), (x, y))

    tile((corner, corner, sw - corner, sh - corner), corner, corner, w - corner, h - corner)
    tile((corner, 0, sw - corner, corner), corner, 0, w - corner, corner)
    tile((corner, sh - corner, sw - corner, sh), corner, h - corner, w - corner, h)
    tile((0, corner, corner, sh - corner), 0, corner, corner, h - corner)
    tile((sw - corner, corner, sw, sh - corner), w - corner, corner, w, h - corner)
    for (sx, sy, dx, dy) in ((0, 0, 0, 0), (sw - corner, 0, w - corner, 0), (0, sh - corner, 0, h - corner),
                             (sw - corner, sh - corner, w - corner, h - corner)):
        out.paste(src.crop((sx, sy, sx + corner, sy + corner)), (dx, dy))
    return out


def clipped(img, cx, cy, keep):
    """The image with every pixel outside keep(dx, dy) cleared, centred at cx, cy of the canvas it will land on."""
    px = img.load()
    for y in range(img.height):
        for x in range(img.width):
            if px[x, y][3] and not keep(x - cx, y - cy):
                px[x, y] = (0, 0, 0, 0)
    return img


def fog(cv, cx, cy, radius, clear, seed):
    """Outside what you've learned, one bank of chart clouds: their own rims become soft seams inside it, and the bank
    has one outline, so its edge toward the clear is puffy and the inside reads as cloud, not crazing."""
    clouds = [art(n) for n in ("cloud_wide", "cloud_round", "cloud_low")]
    rnd = random.Random(seed)
    size = 2 * radius + 3
    layer = Image.new("RGBA", (size, size))
    step = 15
    spots = []
    for gy in range(-radius - step, radius + step, step):
        for gx in range(-radius - step, radius + step, step):
            x = gx + (step // 2 if (gy // step) % 2 else 0) + rnd.randint(-3, 3)
            y = gy + rnd.randint(-3, 3)
            if math.hypot(x, y) >= clear + 9:
                spots.append((y, x, rnd.randrange(3)))
    wash = layer.load()
    for v in range(size):   # under the clouds, so no paper shows between them deep in the fog
        for u in range(size):
            if clear + 14 < math.hypot(u - radius - 1, v - radius - 1) <= radius:
                wash[u, v] = (*WASH, 255)
    for (y, x, i) in sorted(spots):   # top first, so lower clouds overlap the ones above, as on a chart
        c = clouds[i]   # already mist: fit.py recolours them
        layer.alpha_composite(c, (radius + 1 + x - c.width // 2, radius + 1 + y - c.height // 2))
    lp = layer.load()
    inside = [[lp[u, v][3] > 0 and math.hypot(u - radius - 1, v - radius - 1) <= radius for u in range(size)]
              for v in range(size)]
    for v in range(size):
        for u in range(size):
            if not inside[v][u]:
                lp[u, v] = (0, 0, 0, 0)
            elif any(not (0 <= v + dv < size and 0 <= u + du < size and inside[v + dv][u + du])
                     for du, dv in ((1, 0), (-1, 0), (0, 1), (0, -1))) and math.hypot(u - radius - 1, v - radius - 1) < radius - 1:
                lp[u, v] = (*EDGE, 255)
    cv.img.alpha_composite(layer, (cx - radius - 1, cy - radius - 1))


def icon(effect):
    return ART / "effect" / f"{effect}.png"


def blot(across):
    sizes = (6, 8, 10, 12, 14, 16, 20, 24, 28, 32)
    return art(f"curdle_{min(sizes, key=lambda n: abs(n - across))}")


def chart(cv, font, m, right, top, radius):
    size = 2 * (radius + PAD)
    x0, y0 = right - size, top
    cx, cy = x0 + size // 2, y0 + size // 2
    k = radius / m["outer"]

    def to(x, y):
        return round(cx + x * k), round(cy - y * k)

    cv.img.alpha_composite(sliced(art("paper"), size, size), (x0, y0))
    fog(cv, cx, cy, radius, round(m["clear"] * k), 7)
    cv.circle(cx, cy, radius + 1, rgba(INK))
    cv.circle(cx, cy, radius + 3, rgba(INK, 120))
    for a in range(0, 360, 15):   # degree ticks between the rims, longer at the quarters
        r0 = radius + 1 if a % 90 else radius - 2
        for r in range(r0, radius + 4):
            cv.dot(cx + round(math.sin(math.radians(a)) * r), cy - round(math.cos(math.radians(a)) * r), rgba(INK, 160))
    rose = art("compass")
    cv.img.alpha_composite(rose, (x0 + 4, y0 + 4))

    for (x, y, r) in m["curdles"]:
        b = blot(round(2 * r * k))
        px, py = to(x, y)
        cv.img.alpha_composite(b, (px - b.width // 2, py - b.height // 2))

    mx, my, mz = m["marker"]
    pin, known = art("pin"), []
    for i, n in enumerate(m["nodes"]):
        seen = math.hypot(n["x"], n["y"]) <= m["clear"] or math.hypot(n["x"] - mx, n["y"] - my) <= 2.5 or i == m["brewed"]
        px, py = to(n["x"], n["y"])
        if seen:
            known.append((i, px, py))
        else:   # a map pin: something is there, not what
            cv.img.alpha_composite(pin, (px - pin.width // 2, py - pin.height // 2))
    label_at = None
    for (i, px, py) in known:
        if i == m["label"]:
            cv.circle(px, py, round(m["catch"] * k), rgba(INK, 200), dash=2)
            label_at = (px, py)
    px, py = to(mx, my)
    for (x, y) in m["path"]:
        qx, qy = to(x, y)
        cv.line(px, py, qx, qy, rgba(INK))
        px, py = qx, qy
    cross = art("cross")
    cv.img.alpha_composite(cross, (px - cross.width // 2, py - cross.height // 2))
    gx, gy = m["path"][-1]
    for (dx, dy) in m["ghost"]:
        qx, qy = to(gx + dx, gy + dy)
        cv.line(px, py, qx, qy, rgba(INK, 150), dash=2)
        px, py, gx, gy = qx, qy, gx + dx, gy + dy
    cv.circle(px, py, 2, rgba(INK, 150))
    # as SchemeOverlay.icons (#2109): nearest the bottle (the steered one first) get icons, the ones they'd hide dots
    known.sort(key=lambda e: (e[0] != m["label"], math.hypot(m["nodes"][e[0]]["x"] - mx, m["nodes"][e[0]]["y"] - my)))
    placed = []
    for (i, px, py) in known:
        if all(max(abs(px - qx), abs(py - qy)) >= 13 for (_, qx, qy) in placed):
            placed.append((i, px, py))
        else:
            cv.fill(px - 2, py - 2, px + 2, py + 2, rgba(PAPER))
            cv.fill(px - 1, py - 1, px + 1, py + 1, rgba(INK))
    for (i, px, py) in reversed(placed):
        cv.blit(icon(m["nodes"][i]["effect"]), px - 8, py - 8)
        if i == m["brewed"]:
            cv.blit(ART / "seal_small.png", px + 2, py + 2, 8)
    px, py = to(mx, my)
    cv.blit(ART / "marker_draught_halo.png", px - 8, py - 13)
    cv.blit(ART / "marker_draught.png", px - 8, py - 13)
    return x0, y0, size


def tag(cv, font, m, box):
    """The effect the bellows would brew now, on a parchment tag hanging under the sheet."""
    x0, y0, size = box
    effect = m["nodes"][m["label"]]["effect"]
    name = LANG.get(f"exile_core.alchemy.effect.{effect}", effect)
    pumps, heat = m["pumps"], m["heat"]
    w = 8 + 16 + 4 + font.width(name) + 6 + pumps * 6 + 6
    src = art("tag")
    end = 6
    t = Image.new("RGBA", (w, src.height))
    t.paste(src.crop((0, 0, end, src.height)), (0, 0))
    mid = src.crop((end, 0, src.width - end, src.height))
    for x in range(end, w - end, mid.width):
        t.paste(mid.crop((0, 0, min(mid.width, w - end - x), src.height)), (x, 0))
    t.paste(src.crop((src.width - end, 0, src.width, src.height)), (w - end, 0))
    tx, ty = x0 + (size - w) // 2, y0 + size - 4
    cv.img.alpha_composite(t, (tx, ty))
    mid_y = ty + src.height // 2
    cv.blit(icon(effect), tx + 8, mid_y - 8)
    font.draw(cv.img, name, tx + 28, mid_y - 4, rgba(INK))
    x = tx + 28 + font.width(name) + 6
    for j in range(pumps):   # the bellows' pumps so far: embers lit, ash not
        c = EMBER if j < heat else (0x9A, 0x8A, 0x6E)
        cv.fill(x + j * 6, mid_y - 2, x + j * 6 + 4, mid_y + 2, rgba(c))
        cv.fill(x + j * 6 + 1, mid_y - 2, x + j * 6 + 2, mid_y - 1, rgba((0xFF, 0xD7, 0x7E) if j < heat else (0xB8, 0xAA, 0x8E)))


BRASS_LIT, BRASS_DARK, GLINT = (0xE8, 0xCC, 0x80), (0x3E, 0x2C, 0x10), (0xFF, 0xD7, 0x7E)


def depth(cv, m, box):
    """The glass tube at the sheet's left (filled to its middle, the surface), a brass band at the depth of the effect
    being steered for, and the brew an ember bead. Line the bead up with the band."""
    x0, y0, size = box[:3]
    tube = art("tube")
    top, bottom = 7, tube.height - 5
    mid = (top + bottom) // 2
    tx, ty = x0 - tube.width - 2, y0 + (size - tube.height) // 2
    cv.img.alpha_composite(tube, (tx, ty))
    zk = (bottom - top - 6) / 2 / m["depth"]
    ny = ty + round(mid - m["nodes"][m["label"]]["z"] * zk)
    cv.fill(tx - 2, ny - 1, tx + tube.width + 2, ny + 2, rgba(BRASS_DARK))
    cv.fill(tx - 1, ny, tx + tube.width + 1, ny + 1, rgba(BRASS_LIT))
    by, bx = ty + round(mid - m["marker"][2] * zk), tx + tube.width // 2
    cv.fill(bx - 3, by - 2, bx + 3, by + 2, rgba((0x7A, 0x22, 0x0C)))
    cv.fill(bx - 2, by - 1, bx + 2, by + 1, rgba(EMBER))
    cv.fill(bx - 2, by - 1, bx - 1, by, rgba(GLINT))


def render(out):
    cv = Canvas(background())
    font = Font()
    m = sample_map()
    radius = max(64, min(110, round(H * 0.24)))
    box = chart(cv, font, m, W - 8, 6, radius)
    tag(cv, font, m, box)
    depth(cv, m, box)
    x0 = box[0] - 30
    cv.img.crop((x0, 0, W, box[1] + box[2] + 26)).resize(((W - x0) * 3, (box[1] + box[2] + 26) * 3), Image.NEAREST).save(out)


if __name__ == "__main__":
    d = Path(sys.argv[1])
    d.mkdir(parents=True, exist_ok=True)
    render(d / "scheme-fine.png")
