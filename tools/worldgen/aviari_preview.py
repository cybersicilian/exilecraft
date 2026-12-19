"""Pictures of the Aviari's island buildings from the blocks their GameTest wrote.

    python3 tools/worldgen/aviari_preview.py DUMP_DIR OUT.png

DUMP_DIR is `aviari-dump/` in the Exile Wilderness GameTest run folder: one `<kind>.txt` per building, a line per
block (`x y z block_id`), written by `AviariGameTest`. Drawn in flat colours with island_preview's renderer and
sky_city_preview's block colours, each on a pad of grass.
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import island_preview as ip
import sky_city_preview as sc

NAMES = {"aviari_loft": "Aviari loft (reach)", "wind_shrine": "Wind shrine (ring)",
         "fledging_ledge": "Fledging ledge (leap)", "sky_bier": "Sky biers (pay respects)",
         "watch_spire": "Watch spire (signal)", "twin_towers": "Twin towers (cross)", "tiered_roost": "Tiered roost (perch)",
         "stilt_granary": "Stilt granary (gather)", "wind_wheel": "Wind wheel (read the wind)"}


def grid(path, pal):
    cells = [(int(x), int(y), int(z), name) for x, y, z, name in (line.split() for line in path.read_text().splitlines())]
    half = max(max(abs(c[0]), abs(c[2])) for c in cells) + 3
    tall = max(c[1] for c in cells) + 2
    g = np.zeros((2 * half + 1, tall + 2, 2 * half + 1), dtype=np.int16)
    for x in range(-half, half + 1):   # the pad it stands on
        for z in range(-half, half + 1):
            if x * x + z * z <= half * half:
                g[x + half, 0, z + half] = 1
    for x, y, z, name in cells:
        code = pal.code(name)
        if code:
            g[x + half, y + 1, z + half] = code
    return g


def main(argv):
    dump, out = Path(argv[1]), argv[2]
    pal = sc.Palette()
    shots, rows = [], []
    for kind, label in NAMES.items():   # one view each, three to a row
        if not (dump / f"{kind}.txt").exists():
            continue
        g = grid(dump / f"{kind}.txt", pal)
        ip.COLOURS = pal.colours
        shots.append(ip.render(g, 35, 28, 10, label))
    for i in range(0, len(shots), 3):
        rows.append(shots[i:i + 3])
    canvas = Image.new("RGB", (max(sum(i.width for i in r) for r in rows), sum(max(i.height for i in r) for r in rows)), ip.SKY)
    y = 0
    for r in rows:
        x = 0
        for img in r:
            canvas.paste(img, (x, y))
            x += img.width
        y += max(i.height for i in r)
    canvas.save(out)
    if pal.unknown:
        print("no colour for:", ", ".join(sorted(pal.unknown)))
    print(out, canvas.size)


if __name__ == "__main__":
    main(sys.argv)
