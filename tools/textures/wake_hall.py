#!/usr/bin/env python3
"""Wake Hall textures: the cryopods players wake in, and the Tinkers steel anvil. Drawn with pixel_style by
vanilla's rules (top-left light, 1 px dark joints, clumpy faces, no outlines, no flat fills) from palette.json's
shared ramps. Not recolours of vanilla textures.

Materials (the artificers' Acts 1-3 look, palette.json `_doc`):
- frame: riveted iron plates in running bond; the pod's outer shell.
- trim: brass rails with a collar band and rivets; the front posts and the door's rim (the warm accent).
- inner: copper cooling coils with frost on them; the casket's lining, the first thing a waking player sees.
- light: a Resonance tube in a brass bezel; the pods run on Resonance (their panel shows the Iteration in
  Resonance blue, CryopodRenderer.PANEL_COLOUR), so the one blue-white glow is earned here.
- panel: smoked blackened-iron glass behind the Iteration text (only its top two rows show, on the cap).
- glass: frosted pod glass, opaque (its cube_all model has no translucent render type).
- door_glass: leaded panes, clear in the middle and frosted from the cames (the door renders translucent).
- steel_anvil(_top): steel; the body is hammered with chamfered edges where template_anvil's faces sample it,
  the top a dressed working face with a hardy and a pritchel hole.

UV notes (from the models): the door glass uses columns 3-12, stretched over 26 px of height; the cap shows the
panel's rows 0-1; the light strip shows columns 5-10; posts and the door's hinge sample the trim's edge columns
and top and bottom rows; template_anvil samples the body by region (top block rows 0-5, waist 6-10, foot 11,
base 12-15) and the top's columns 3-12.

    python3 tools/textures/wake_hall.py                  # write the textures
    python3 tools/textures/wake_hall.py --sheet out.png  # also a review sheet (vanilla / before / after / 3x3)
    python3 tools/textures/wake_hall.py --check          # exit 1 if any texture is stale

Run from the repository root. Needs Pillow and numpy.
"""
from __future__ import annotations

import argparse
import io
import json
import os
import subprocess
import sys
from typing import Callable

import numpy as np
from numpy.typing import NDArray
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from pixel_style import N, Canvas, bevel, clumps, courses, rng, streaks  # noqa: E402
from sprite_kit import Cell, Ramps, review_sheet  # noqa: E402

Mask = NDArray[np.bool_]
Design = Callable[[], Canvas]

HERE = os.path.dirname(os.path.abspath(__file__))
FRONTIER = "mods/exile-frontier/src/main/resources/assets/exile_frontier/textures/block"
TINKERS = "mods/exile-tinkers/src/main/resources/assets/exile_tinkers/textures/block"

YY, XX = np.mgrid[0:N, 0:N]


def ramps() -> Ramps:
    with open(os.path.join(HERE, "palette.json")) as f:
        return dict(json.load(f)["ramps"])


def rows(*ys: int) -> Mask:
    return np.isin(YY, ys)


def cols(*xs: int) -> Mask:
    return np.isin(XX, xs)


def box(x0: int, y0: int, x1: int, y1: int) -> Mask:
    """Inclusive rectangle."""
    return (XX >= x0) & (XX <= x1) & (YY >= y0) & (YY <= y1)


def rivet(c: Canvas, x: int, y: int, head: int, shadow: int) -> None:
    """A rivet head lit from the top-left: one bright pixel, its shadow cast down-right."""
    c.idx[y % N, x % N] = head
    c.idx[(y + 1) % N, (x + 1) % N] = shadow


def dents(c: Canvas, where: Mask, seed: int, count: int, by: int = 1, lo: int = 1, hi: int = 99) -> None:
    """Hammer marks: a lit pixel with a dark one below-right (a shallow dished blow), inside `where`."""
    r = rng(seed)
    ys, xs = np.nonzero(where)
    for k in r.choice(len(ys), size=min(count, len(ys)), replace=False):
        y, x = int(ys[k]), int(xs[k])
        c.idx[y, x] = min(c.idx[y, x] + by, hi)
        y2, x2 = (y + 1) % N, (x + 1) % N
        if where[y2, x2]:
            c.idx[y2, x2] = max(c.idx[y2, x2] - by, lo)


# ---------------------------------------------------------------- cryopod

def frame(seed: int = 301) -> Canvas:
    """Riveted iron plates, two courses in running bond, a rivet row under each plate's top edge."""
    label, joint = courses([(8, [16], 0), (8, [16], 8)])
    c = Canvas("iron", 1)
    c.set(~joint, streaks(seed, 1, [2, 3, 4], [2, 7, 1], run=(3, 7)))  # rolled plate, as vanilla's iron
    bevel(c, label, top=+1, left=+1, bottom=-1, lo=1, hi=5)
    c.set(joint, clumps(seed + 3, [0, 1], [3, 2]))
    for x in (2, 7, 12):
        rivet(c, x, 2, 5, 1)
        rivet(c, x + 8, 10, 5, 1)
    return c


def trim(seed: int = 311) -> Canvas:
    """Polished brass rail, the pod's quiet accent: mid shade with sparse short draw marks, a clean lit top row
    and left column, a shadowed bottom row and right column, one collar band at mid height, two rivets. Posts
    and the door's hinge sample its edge columns; the door's top and bottom bars its top and bottom rows."""
    c = Canvas("brass", 3)
    c.set(np.ones((N, N), bool), streaks(seed, 0, [2, 3, 4], [2, 9, 2], run=(2, 3)))
    c.set(cols(0), 4)
    c.set(cols(15), 2)
    c.set(rows(0), 5)
    c.set(rows(15), 1)
    c.set(rows(7), 1)  # collar: the rail's shadow above it, then the band's lit top
    c.set(rows(8) & ~cols(15), 4)
    for y in (3, 11):
        rivet(c, 14, y, 4, 2)
    return c


def inner(seed: int = 321) -> Canvas:
    """Copper cooling tubes stacked across the lining: each 3 px tall (a highlight line along its top, the face,
    a dark underside) over a 1 px dark gap, with small clumps of frost along the tube tops only."""
    c = Canvas("copper", 3)
    band = YY % 4
    c.set(band == 0, clumps(seed + 1, [0, 1], [1, 3]))
    c.set(band == 1, 5)
    c.set(band == 2, streaks(seed, 1, [3, 4], [1, 3], run=(3, 8)))
    c.set(band == 3, 2)
    frost = (band == 1) & (streaks(seed + 2, 1, [0, 1], [5, 1], run=(1, 3)) == 1)
    c.set(frost, 4, "glass")
    return c


def light(seed: int = 331) -> Canvas:
    """A Resonance tube in a brass bezel. The strip shows columns 5-10; the rest is the bezel plate."""
    c = trim(seed)
    tube = cols(6, 7, 8, 9)
    core = streaks(seed + 1, 0, [0, 1], [3, 1], run=(3, 7))
    c.set(tube, 4, "resonance")
    c.set(cols(7, 8), 5 + core, "resonance")
    c.set(cols(6), 4 + core, "resonance")
    c.set(cols(9), 3, "resonance")
    c.set(cols(5) & ~rows(7, 15), 5, "brass")
    c.set(cols(10) & ~rows(7, 15), 2, "brass")
    for y in (3, 11):  # clamps across the tube
        c.set(rows(y) & tube, 5, "brass")
        c.set(rows(y + 1) & tube, 2, "resonance")
    return c


def panel(seed: int = 341) -> Canvas:
    """Smoked glass over blackened iron: the dark field the Iteration is written on, with one glint."""
    c = Canvas("blackened_iron", 2)
    c.set(np.ones((N, N), bool), clumps(seed, [1, 2, 3], [3, 4, 2], grain=2))
    c.set(rows(0), 3)
    c.set(rows(1), clumps(seed + 1, [1, 2], [2, 1]))
    c.set(rows(15), 0)
    c.set(cols(0) & ~rows(15), 4)
    for x, y in ((4, 5), (5, 4), (11, 10), (12, 9), (10, 11)):
        c.idx[y, x] = 5
    return c


def glass(seed: int = 351) -> Canvas:
    """Calm frosted glass: three adjacent light shades in broad soft clumps, the middle one dominant, a lit rim on
    the top and left as vanilla's glass, a shadowed one on the bottom and right, and one faint glint."""
    c = Canvas("glass", 4)
    c.set(np.ones((N, N), bool), clumps(seed, [3, 4, 5], [2, 5, 2], grain=3))
    c.set(rows(0) | cols(0), 5)
    c.set(rows(15) | cols(15), 3)
    for x, y in ((4, 3), (3, 4)):
        c.idx[y, x] = 5
    return c


def door_glass(seed: int = 361) -> Canvas:
    """Clear leaded panes (columns 3-12 show, stretched tall): a faint glass tint, mostly see-through as vanilla's
    glass, 1 px lead cames across at rows 5 and 10 (three panes), a 2 px glint in each pane's top-left and a
    thin band of frost on each pane's lower sill."""
    c = Canvas("glass", 3)
    c.alpha[:] = 44
    came = rows(5, 10)
    sill = rows(4, 9, 15) & (clumps(seed, [0, 1], [2, 3], grain=1) == 1)
    c.set(sill, 4)
    c.alpha[sill] = 170
    c.set(came, clumps(seed + 1, [1, 2], [3, 1]), "iron")
    c.alpha[came] = 255
    for y in (0, 6, 11):  # glints: a short diagonal in each pane's top-left
        for dx in range(2):
            c.idx[y + 1 - dx, 4 + dx], c.alpha[y + 1 - dx, 4 + dx] = 5, 220
    return c


def resonance_panel(lit: int, seed: int = 391) -> Canvas:
    """The Wake Hall's Resonance panel: a brass plate (the pod trim's metal) with three Resonance tubes in
    blackened-iron sockets. One tube is lit per step of the world's mode, left to right (Standard 1, Dissonant 2,
    Hollow 3); an unlit tube is smoked glass with one glint, so a glance across the hall reads the mode."""
    c = trim(seed)
    c.set(rows(7, 8), streaks(seed, 0, [2, 3, 4], [2, 9, 2], run=(2, 3)))  # no collar: the tubes cross it
    for k, x in enumerate((2, 7, 12)):
        socket = box(x - 1, 2, x + 2, 13)
        tube = box(x, 3, x + 1, 12)
        c.set(socket, 1, "blackened_iron")
        c.set(box(x - 1, 2, x + 2, 2) | box(x - 1, 2, x - 1, 13), 0, "blackened_iron")  # socket rim in shadow
        c.set(box(x - 1, 14, x + 2, 14), 5, "brass")  # the plate's lit lip under each socket
        if k < lit:
            core = streaks(seed + 1 + k, 0, [0, 1], [3, 1], run=(3, 7))
            c.set(tube, 4, "resonance")
            c.set(tube & cols(x), 5 + core, "resonance")
            c.set(tube & cols(x + 1), 3, "resonance")
        else:
            c.set(tube, clumps(seed + 4 + k, [1, 2], [3, 1], grain=1), "blackened_iron")
            c.idx[4, x] = 4
    return c


# Where the board's ten Resonance studs sit, act 1 at the top and on clockwise round a ring of radius 6: each the
# top-left pixel of a 2 x 2 socket. ReckoningBoardRenderer.SOCKETS lights the same pixels; keep the two equal.
RECKONING_SOCKETS = [(7, 1), (11, 2), (13, 5), (13, 9), (11, 12), (7, 13), (3, 12), (1, 9), (1, 5), (3, 2)]


def reckoning_board(seed: int = 395) -> Canvas:
    """The Wake Hall's Reckoning Board: a polished deepslate tablet set into the barrow's wall and carved as a dial,
    a ring round a verdigris copper boss (the Archon's mark, the pods' copper), with ten Resonance studs round its
    edge, one per act, act 1 at the top and on clockwise. Every stud is drawn unlit (smoked glass, one glint, a lit
    lip below and right); ReckoningBoardRenderer lights them over the texture as acts are reckoned, at
    RECKONING_SOCKETS. It replaced a brass plate of tube sockets Ian called ugly (#1522)."""
    c = Canvas("deepslate", 3)
    c.set(np.ones((N, N), bool), clumps(seed, [2, 3, 4], [3, 5, 2]))  # polished stone, soft clumps as vanilla's
    c.set(rows(0) | cols(0), 5)  # the tablet's lit top and left edges
    c.set(rows(15) | cols(15), 1)  # its shadowed bottom and right
    d = np.hypot(XX - 7.5, YY - 7.5)
    groove = (d >= 3.5) & (d < 4.5)
    c.set(groove, 1)  # the carved ring
    c.set(np.roll(groove, 1, axis=0) & ~groove & (d > 4.0), 4)  # its outer lip, below, catches the light
    corners = box(6, 6, 6, 6) | box(9, 6, 9, 6) | box(6, 9, 6, 9) | box(9, 9, 9, 9)
    boss = box(6, 6, 9, 9) & ~corners
    c.set(boss, 3, "verdigris")
    c.set(boss & (box(6, 6, 9, 6) | box(6, 6, 6, 9)), 4, "verdigris")  # lit from the top-left
    c.set(boss & (box(6, 9, 9, 9) | box(9, 6, 9, 9)), 1, "verdigris")
    c.set(box(7, 7, 8, 8), 2, "verdigris")  # its dished middle
    c.idx[7, 7] = 4
    for k, (x, y) in enumerate(RECKONING_SOCKETS):
        c.set(box(x, y, x + 1, y + 1), clumps(seed + 7 * k, [1, 2], [3, 1], grain=1), "blackened_iron")
        c.idx[y, x] = 4  # the glint
        if x + 2 < N - 1 and y + 2 < N - 1:
            c.set(box(x + 1, y + 2, x + 2, y + 2) | box(x + 2, y + 1, x + 2, y + 2), 5)  # the socket's lit lip
    return c


def reckoning_glow() -> Canvas:
    """The light the board's tubes are drawn with (an additive render type): the brightest Resonance shade, so the
    renderer's vertex colour sets the tint and strength."""
    c = Canvas("resonance", 5)
    return c


def anvil_body(seed: int = 371) -> Canvas:
    """Hammered steel. template_anvil samples it by region, so each region gets its own chamfer: the top block
    (rows 0-5, columns 3-12), the waist in the top's shadow (rows 6-10), the foot (11) and the base (12-15)."""
    c = Canvas("steel", 3)
    c.set(np.ones((N, N), bool), clumps(seed, [1, 2, 3], [2, 7, 2]))
    dents(c, np.ones((N, N), bool), seed + 1, 10, lo=1, hi=4)
    c.shift(rows(6, 7, 8, 9, 10), -1, 1)
    c.set(rows(6), 1)  # the top block's shadow on the waist
    c.set(rows(0), clumps(seed + 2, [4, 5], [3, 1]))  # the top block's chamfer catches the light
    c.set(rows(1), clumps(seed + 3, [3, 4], [3, 1]))
    c.set(rows(5), 1)
    c.set(rows(11), 2)
    c.set(rows(12), 4)
    c.set(rows(15), 1)
    c.shift(cols(3) & box(0, 1, 15, 4), +1, 1, 4)
    c.shift(cols(12) & box(0, 1, 15, 4), -1, 1)
    c.shift(cols(2) & rows(13, 14), +1, 1, 4)
    c.shift(cols(13) & rows(13, 14), -1, 1)
    c.shift(cols(6) & box(0, 7, 15, 10), +1, 1)
    c.shift(cols(9) & box(0, 7, 15, 10), -1, 1)
    return c


def anvil_top(seed: int = 381) -> Canvas:
    """The working face (columns 3-12 show): a chamfered rim, a dressed face of hammer marks and file strokes,
    a square hardy hole and a round pritchel hole near one end."""
    c = anvil_body(seed)
    face = box(4, 1, 11, 14)
    c.set(face, clumps(seed + 4, [3, 4, 5], [2, 7, 1], grain=2))
    dents(c, face, seed + 5, 6, lo=3, hi=5)
    for x, y, n in ((5, 3, 3), (8, 6, 2), (6, 9, 3)):  # file strokes along the face
        c.set(box(x, y, x + n - 1, y), 5)
    c.set(cols(3), 5)
    c.set(cols(12), 2)
    c.set(box(4, 0, 11, 0), 5)
    c.set(rows(15) & box(4, 15, 11, 15), 2)
    c.set(box(8, 11, 9, 12), 0)  # hardy hole: dark, its far (lower right) wall lit
    c.set(box(8, 13, 9, 13), 5)
    c.set(box(10, 11, 10, 12), 4)
    c.idx[12, 5] = 0  # pritchel hole
    c.idx[13, 5] = 5
    return c


DESIGNS: dict[str, tuple[str, Design, str]] = {
    # out path: (folder, design, vanilla texture beside it on the review sheet)
    "cryopod_frame": (FRONTIER, frame, "block/iron_block"),
    "cryopod_trim": (FRONTIER, trim, "block/gold_block"),
    "cryopod_inner": (FRONTIER, inner, "block/cut_copper"),
    "cryopod_light": (FRONTIER, light, "block/sea_lantern"),
    "cryopod_panel": (FRONTIER, panel, "block/tinted_glass"),
    "cryopod_glass": (FRONTIER, glass, "block/glass"),
    "cryopod_door_glass": (FRONTIER, door_glass, "block/glass"),
    "resonance_panel_standard": (FRONTIER, lambda: resonance_panel(1), "block/redstone_lamp"),
    "resonance_panel_dissonant": (FRONTIER, lambda: resonance_panel(2), "block/redstone_lamp_on"),
    "resonance_panel_hollow": (FRONTIER, lambda: resonance_panel(3), "block/redstone_lamp_on"),
    "reckoning_board": (FRONTIER, reckoning_board, "block/polished_deepslate"),
    "reckoning_glow": (FRONTIER, reckoning_glow, "block/sea_lantern"),
    "steel_anvil": (TINKERS, anvil_body, "block/anvil"),
    "steel_anvil_top": (TINKERS, anvil_top, "block/anvil_top"),
}


# ---------------------------------------------------------------- previews

def tiled(img: Image.Image, n: int = 3) -> Image.Image:
    out = Image.new("RGBA", (img.width * n, img.height * n))
    for i in range(n):
        for j in range(n):
            out.alpha_composite(img, (i * img.width, j * img.height))
    return out


def pod_front(tex: dict[str, Image.Image], s: int = 4) -> Image.Image:
    """Rough front elevation of a closed pod (lower + upper, 16 x 32 px), sampled `s` times per pixel, so the
    pieces can be judged together: lining, light strip, posts, door rim, glass over them, the panel on top."""
    arr = {k: np.asarray(v).astype(float) for k, v in tex.items()}
    w, h = 16 * s, 32 * s
    out = np.zeros((h, w, 4))

    def put(name: str, x0: float, y0: float, x1: float, y1: float, uv: Callable[[float, float], tuple[float, float]]):
        for py in range(h):
            for px in range(w):
                x, y = (px + 0.5) / s, 32 - (py + 0.5) / s
                if x0 <= x < x1 and y0 <= y < y1:
                    u, v = uv(x, y)
                    src = arr[name][int(v) % N, int(u) % N]
                    a = src[3] / 255
                    out[py, px, :3] = out[py, px, :3] * (1 - a) + src[:3] * a
                    out[py, px, 3] = max(out[py, px, 3], src[3])

    blockv = lambda x, y: (x, 16 - (y % 16))  # noqa: E731
    put("cryopod_inner", 0, 1, 16, 30, blockv)
    put("cryopod_frame", 0, 0, 16, 1, blockv)
    put("cryopod_light", 5, 4, 11, 26, blockv)
    put("cryopod_panel", 0, 30, 16, 32, blockv)
    put("cryopod_trim", 0, 0, 2.25, 32, lambda x, y: (x + 13.75, 16 - (y % 16)))
    put("cryopod_trim", 13.75, 0, 16, 32, lambda x, y: (x, 16 - (y % 16)))
    put("cryopod_door_glass", 3, 2.5, 13, 28.5, lambda x, y: (x, (28.5 - y) / 26 * 16))
    put("cryopod_trim", 2, 1, 14, 2.5, lambda x, y: (x, 16 - y))
    put("cryopod_trim", 2, 28.5, 14, 30, lambda x, y: (x, 30 - y))
    put("cryopod_trim", 2, 2.5, 3, 28.5, lambda x, y: (0, (28.5 - y) / 26 * 16))
    put("cryopod_trim", 13, 2.5, 14, 28.5, lambda x, y: (0, (28.5 - y) / 26 * 16))
    return Image.fromarray(np.uint8(np.round(out)), "RGBA")


def anvil_front(body: Image.Image) -> Image.Image:
    """template_anvil's north face: its UVs equal its coordinates, so it is the body inside the silhouette."""
    sil = np.zeros((N, N), bool)
    for x0, y0, x1, y1 in ((3, 10, 13, 16), (6, 5, 10, 10), (4, 4, 12, 5), (2, 0, 14, 4)):
        sil[N - y1:N - y0, x0:x1] = True
    a = np.asarray(body).copy()
    a[~sil, 3] = 0
    return Image.fromarray(a, "RGBA")


def old_texture(path: str) -> Image.Image | None:
    try:
        data = subprocess.run(["git", "show", f"HEAD:{path}"], capture_output=True, check=True).stdout
        return Image.open(io.BytesIO(data)).convert("RGBA")
    except (subprocess.CalledProcessError, OSError):
        return None


def sheet(out: dict[str, Image.Image], jar_path: str | None) -> Image.Image:
    from vanilla_kit import VanillaJar
    jar = VanillaJar.find(jar_path)
    review: list[tuple[str, list[Cell]]] = []
    for name, (folder, _, ref) in DESIGNS.items():
        review.append((name.replace("cryopod_", "pod "), [
            ("vanilla", jar.texture(ref)), ("before", old_texture(f"{folder}/{name}.png")),
            ("after", out[name]), ("3x3", tiled(out[name]))]))
    review.append(("anvil front", [("vanilla", anvil_front(jar.texture("block/anvil"))),
                                   ("before", anvil_front(old_texture(f"{TINKERS}/steel_anvil.png") or out["steel_anvil"])),
                                   ("after", anvil_front(out["steel_anvil"]))]))
    rows_img = review_sheet(review, px=144, cols=1)
    before = {k: old_texture(f"{FRONTIER}/{k}.png") or v for k, v in out.items()}
    pods = [pod_front(before, 8), pod_front(out, 8)]
    w = rows_img.width + sum(p.width + 12 for p in pods) + 12
    full = Image.new("RGBA", (w, max(rows_img.height, pods[0].height + 24)), (34, 34, 38, 255))
    full.alpha_composite(rows_img, (0, 0))
    for k, p in enumerate(pods):
        full.alpha_composite(p, (rows_img.width + 12 + k * (p.width + 12), 12))
    return full


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--sheet", help="write a review sheet PNG here")
    ap.add_argument("--jar", help="Minecraft 1.21.1 client jar (found automatically if omitted)")
    ap.add_argument("--check", action="store_true", help="write nothing; exit 1 if any texture differs")
    args = ap.parse_args()
    rp = ramps()
    out: dict[str, Image.Image] = {}
    stale: list[str] = []
    for name, (folder, design, _) in DESIGNS.items():
        img = design().render(rp)
        out[name] = img
        path = f"{folder}/{name}.png"
        buf = io.BytesIO()
        img.save(buf, "PNG", optimize=True)
        old = open(path, "rb").read() if os.path.exists(path) else None
        if old != buf.getvalue():
            if args.check:
                stale.append(path)
            else:
                with open(path, "wb") as f:
                    f.write(buf.getvalue())
    if args.sheet:
        sheet(out, args.jar).save(args.sheet)
    if stale:
        print("stale:\n  " + "\n  ".join(stale))
        sys.exit(1)
    print("ok" if args.check else "built")


if __name__ == "__main__":
    main()
