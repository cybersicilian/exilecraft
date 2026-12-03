"""Render floating islands from the real IslandShape, without a game (docs/welkin.md, "Floating islands").

    python3 tools/worldgen/island_preview.py out.png [seed radius depth kind label ...]

Compiles Exile Wilderness's IslandShape.java with island_preview/IslandPreview.java (javac, no Gradle), draws each
island into a voxel grid and renders it from above and from below, one row per island. With no islands named it draws
two major islands, a sky lake and a minor one. kind is island (an aerie and maybe a pond), lake (a sky lake) or minor.
"""
import math
import struct
import subprocess
import sys
import tempfile
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
SHAPE = ROOT / "mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/island/IslandShape.java"
HARNESS = Path(__file__).resolve().parent / "island_preview/IslandPreview.java"
MAIN = "com.cybersicilian.exile_wilderness.world.island.IslandPreview"
DEFAULTS = [
    (11, 28, 0.75, "island", "major r28"),
    (23, 34, 0.75, "island", "major r34"),
    (5, 24, 0.7, "lake", "sky lake r24"),
    (8, 9, 1.1, "minor", "minor r9"),
]
COLOURS = {
    1: (106, 170, 64), 2: (134, 96, 67), 3: (125, 125, 125), 4: (63, 118, 228), 5: (160, 166, 179),
    6: (122, 122, 122), 7: (88, 145, 128), 8: (100, 100, 108), 9: (70, 70, 76), 10: (115, 85, 60),
    11: (60, 110, 40), 12: (82, 162, 132), 13: (70, 104, 88), 14: (112, 80, 48), 18: (240, 160, 60),
}
SKY = (182, 208, 240)
FACES = [  # outward normal, the face's corners from the voxel's low corner
    ((0, 1, 0), [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)]),
    ((0, -1, 0), [(0, 0, 0), (0, 0, 1), (1, 0, 1), (1, 0, 0)]),
    ((1, 0, 0), [(1, 0, 0), (1, 1, 0), (1, 1, 1), (1, 0, 1)]),
    ((-1, 0, 0), [(0, 0, 0), (0, 0, 1), (0, 1, 1), (0, 1, 0)]),
    ((0, 0, 1), [(0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)]),
    ((0, 0, -1), [(0, 0, 0), (0, 1, 0), (1, 1, 0), (1, 0, 0)]),
]
SHADE = {(0, 1, 0): 1.0, (0, -1, 0): 0.45, (1, 0, 0): 0.8, (-1, 0, 0): 0.8, (0, 0, 1): 0.62, (0, 0, -1): 0.62}
VIEWS = ((35, 28), (35, -14))


def build(work):
    subprocess.run(["javac", "-d", str(work), str(SHAPE), str(HARNESS)], check=True)


def voxels(work, seed, radius, depth, kind):
    out = work / f"{seed}-{radius}-{kind}.vox"
    subprocess.run(["java", "-cp", str(work), MAIN, str(seed), str(radius), str(depth), kind, str(out)], check=True)
    with open(out, "rb") as f:
        w, h, d = struct.unpack(">iii", f.read(12))
        g = np.frombuffer(f.read(), dtype=np.uint8).reshape(w, h, d)
    idx = np.argwhere(g > 0)
    lo = np.maximum(idx.min(0) - 1, 0)
    hi = np.minimum(idx.max(0) + 2, g.shape)
    return g[lo[0]:hi[0], lo[1]:hi[1], lo[2]:hi[2]]


def exposed(g, normal):
    """Voxels whose face along the normal is open (air, or water beside a solid)."""
    beside = np.zeros_like(g)
    src = [slice(None)] * 3
    dst = [slice(None)] * 3
    for ax, n in enumerate(normal):
        if n:
            src[ax] = slice(1, None) if n > 0 else slice(0, -1)
            dst[ax] = slice(0, -1) if n > 0 else slice(1, None)
    beside[tuple(dst)] = g[tuple(src)]
    return (g > 0) & ((beside == 0) | ((beside == 4) & (g != 4)))


def render(g, az, el, scale, title):
    a, e = math.radians(az), math.radians(el)
    toward = np.array([math.cos(e) * math.sin(a), math.sin(e), math.cos(e) * math.cos(a)])
    right = np.array([math.cos(a), 0, -math.sin(a)])
    up = np.cross(toward, right)
    up = -up if up[1] < 0 else up
    rng = np.random.default_rng(7)
    faces = []
    for normal, corners in FACES:
        if np.dot(normal, toward) <= 1e-6:
            continue
        for x, y, z in zip(*np.nonzero(exposed(g, normal))):
            k = SHADE[normal] * (0.92 + 0.16 * rng.random())
            colour = tuple(min(255, int(c * k)) for c in COLOURS.get(int(g[x, y, z]), (255, 0, 255)))
            depth = (x + 0.5) * toward[0] + (y + 0.5) * toward[1] + (z + 0.5) * toward[2]
            faces.append((depth, np.array(corners) + (x, y, z), colour))
    faces.sort(key=lambda f: f[0])
    pts = np.concatenate([f[1] for f in faces])
    sx, sy = pts @ right, -(pts @ up)
    pad, head = 20, 24
    img = Image.new("RGB", (int((sx.max() - sx.min()) * scale) + 2 * pad,
                            int((sy.max() - sy.min()) * scale) + 2 * pad + head), SKY)
    draw = ImageDraw.Draw(img)
    for _, quad, colour in faces:
        draw.polygon([((p @ right - sx.min()) * scale + pad, (-(p @ up) - sy.min()) * scale + pad + head)
                      for p in quad], fill=colour)
    draw.text((10, 6), title, fill=(20, 30, 50))
    return img


def sheet(islands, out, scale=4):
    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)
        build(work)
        rows = [[render(voxels(work, s, r, d, k), az, el, scale, f"{label} (az {az}, el {el})") for az, el in VIEWS]
                for s, r, d, k, label in islands]
    canvas = Image.new("RGB", (max(sum(i.width for i in row) for row in rows),
                               sum(max(i.height for i in row) for row in rows)), SKY)
    y = 0
    for row in rows:
        x = 0
        for img in row:
            canvas.paste(img, (x, y))
            x += img.width
        y += max(i.height for i in row)
    canvas.save(out)


def main(argv):
    if not argv:
        print(__doc__)
        return 2
    rest = argv[1:]
    islands = [(int(rest[i]), int(rest[i + 1]), float(rest[i + 2]), rest[i + 3], rest[i + 4])
               for i in range(0, len(rest) - 4, 5)] or DEFAULTS
    sheet(islands, argv[0])
    print(argv[0])
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
