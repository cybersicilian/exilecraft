"""The Basilica of the Lens (docs/places/grand-aester.md), built from tools/blender/kit.py to the ChatGPT views in this
folder (elevation.jpg, orthographic.jpg). One unit is one block; -Y is the front (south in the game).

Run inside Blender (the MCP's execute_blender_code, or Blender's text editor):
    exec(open("<repo>/tools/structures/models/grand_aester/basilica.py").read(), {"__name__": "__main__"})
Then convert (from the repo root):
    python3 -I tools/structures/mesh_to_blocks.py tools/structures/models/grand_aester/basilica.glb \
        --palette tools/structures/palettes/grand_aester.json --scale 1 --fill shell --carve --paint window door \
        --out tools/structures/models/grand_aester/basilica.nbt --preview tools/structures/models/grand_aester/basilica.png
and look at the blocks (import the OBJ into Blender):
    python3 -I tools/structures/blocks_obj.py tools/structures/models/grand_aester/basilica.nbt \
        --palette tools/structures/palettes/grand_aester.json --out /tmp/basilica_blocks.obj
"""
import math
import sys
from pathlib import Path

HERE = Path("/Users/iancaltabiano/Documents/Projects/exilecraft/tools/structures/models/grand_aester")
sys.path.insert(0, str(HERE.parents[2] / "blender"))
import importlib  # noqa: E402

import kit  # noqa: E402

importlib.reload(kit)

CROSS = (0.0, 17.0)  # the crossing's centre: drum, dome and lantern stand on it


def build(k: "kit.Kit") -> None:
    white = k.mat("white", "#ebe5de")
    roof = k.mat("roof", "#c1c1c3")
    gilt = k.mat("gilt", "#f6d03d")
    glass = k.mat("glass", "#74a7d1")
    window = k.mat("window", "#74a7d1")  # painted: thin panels that turn wall blocks to glass
    door = k.mat("door", "#f6d03d")  # painted, as the windows
    trim = k.mat("trim", "#f6d03d")  # painted gilt cornice lines

    # podium and the processional stair (half-block risers, so they convert to slabs and stairs)
    k.box((-24, -50, 0), (24, 44, 3), roof, "podium")
    for s in range(6):
        k.box((-17, -60 + s * 1.7, 0), (17, -50, 0.5 * (s + 1)), white, "step")
    for x in (-20, 20):  # plinths flanking the stair, each with a gilt pinnacle
        k.box((x - 2, -60, 0), (x + 2, -56, 5), white, "plinth")
        k.cone((x, -58), 5, 9, 1.2, gilt)

    # portico across the whole front: eight columns, entablature with a gilt frieze, the pediment over the middle
    xs = [-19 + i * 38 / 7 for i in range(8)]
    k.columns([(x, -48) for x in xs] + [(-19, -43), (19, -43)], 3, 21, 1.1, white, cap=gilt)
    k.box((-21, -50, 21), (21, -40, 23), white, "entablature")
    k.box((-21.2, -50.2, 23), (21.2, -40, 24), gilt, "frieze")
    k.gable((-13, -50), (13, -40), 24, 31, "y", white, overhang=0.5)

    # nave, its front gable with a rose window, the gilt door and the window over it
    k.box((-13, -40, 3), (13, 20, 28), white, "nave")
    k.gable((-13, -40), (13, 20), 28, 37, "y", roof, overhang=1)
    k.disc((0, -40.05, 31.5), 3, 0.1, window, axis="y")
    k.box((-2.5, -40.1, 3), (2.5, -40, 11), door, "door")
    k.arch_panel(0, -40, 12, 5, 8, "south", window)
    for x in (-14, 14):  # corner turrets of the facade
        k.box((x - 1.5, -41.5, 28), (x + 1.5, -38.5, 34), white, "turret")
        k.cone((x, -40), 34, 39, 1.3, gilt)

    # aisles under lean-to roofs, windows along both sides, clerestory windows above them
    for x0, x1, high in ((-21, -13, "east"), (13, 21, "west")):
        k.box((x0, -40, 3), (x1, 6, 17), white, "aisle")
        k.lean_to((x0 - 0.5, -40.5), (x1, 6), 17, 22, high, roof)
        k.cone(((x0 + x1) / 2 + (-3 if high == "east" else 3), -41), 17, 21, 1, gilt)
    for y in range(-35, 4, 6):
        k.arch_panel(-21, y, 6, 2.6, 8, "west", window)
        k.arch_panel(21, y, 6, 2.6, 8, "east", window)
        k.arch_panel(-13, y, 22, 2.4, 5, "west", window)
        k.arch_panel(13, y, 22, 2.4, 5, "east", window)
    for x0, x1, z in ((-13.1, -13, 27), (13, 13.1, 27), (-21.1, -21, 16), (21, 21.1, 16)):  # gilt eave lines
        k.box((x0, -40, z), (x1, 6, z + 1), trim, "cornice")

    # transept arms with great end windows
    k.box((-40, 7, 3), (40, 27, 28), white, "transept")
    k.gable((-40, 7), (40, 27), 28, 37, "x", roof, overhang=1)
    for y0, y1 in ((6.9, 7), (27, 27.1)):
        k.box((-40, y0, 27), (40, y1, 28), trim, "cornice")
    for x, face in ((-40, "west"), (40, "east")):
        k.arch_panel(x, 17, 8, 7, 15, face, window)
        k.disc((x + (-0.05 if x < 0 else 0.05), 17, 31), 2.4, 0.1, window, axis="x")

    # apse behind the crossing
    k.half_cylinder((0, 28), 3, 24, 11, "north", white)
    k.dome((0, 28), 24, 11, roof, rise=7, half="north")
    k.arch_panel(0, 39, 7, 3, 10, "north", window)

    # crossing: square base, gilt band, drum ringed with windows, balustrade with finials
    cx, cy = CROSS
    k.box((cx - 15, cy - 15, 28), (cx + 15, cy + 15, 38), white, "crossing")
    k.box((cx - 15.3, cy - 15.3, 38), (cx + 15.3, cy + 15.3, 39), gilt, "band")
    k.cylinder(CROSS, 39, 52, 13, white, 48, "drum")
    k.cylinder(CROSS, 42, 49, 13.1, window, 48, "drum_glass")
    for i in range(12):  # mullions between the drum windows
        a = 2 * math.pi * i / 12
        x, y = cx + 13.6 * math.cos(a), cy + 13.6 * math.sin(a)
        k.box((x - 0.6, y - 0.6, 41), (x + 0.6, y + 0.6, 50), white, "mullion")
    k.cylinder(CROSS, 52, 53, 13.8, white, 48, "balustrade")
    for i in range(12):
        a = 2 * math.pi * (i + 0.5) / 12
        k.cone((cx + 13.4 * math.cos(a), cy + 13.4 * math.sin(a)), 53, 55.5, 0.7, gilt)

    # the gilded dome
    k.dome(CROSS, 53, 12.5, gilt, rise=13)

    # the lantern in two stages: an arcade of eight piers, then an open cage of four pinnacled piers under an arched
    # crown, and in it the lens, tipped to the sky on its gilt post
    k.cylinder(CROSS, 65, 66, 6, white, 24, "lantern_base")
    for i in range(8):
        a = 2 * math.pi * (i + 0.5) / 8
        x, y = cx + 5 * math.cos(a), cy + 5 * math.sin(a)
        k.box((x - 0.8, y - 0.8, 66), (x + 0.8, y + 0.8, 73), white, "pier")
    k.cylinder(CROSS, 73, 74, 6, gilt, 24, "lantern_band")
    k.cylinder(CROSS, 74, 75, 6, white, 24, "lantern_floor")
    for dx in (-4.5, 4.5):
        for dy in (-4.5, 4.5):
            k.box((cx + dx - 1, cy + dy - 1, 75), (cx + dx + 1, cy + dy + 1, 88), white, "pier")
            k.cone((cx + dx, cy + dy), 88, 91.5, 0.9, gilt)
    for dy in (-4.5, 4.5):  # the crown's arches, front and back
        k.box((cx - 5.5, cy + dy - 1, 86), (cx + 5.5, cy + dy + 1, 88), white, "crown")
    k.dome(CROSS, 88, 3.5, white, rise=3)
    k.cone(CROSS, 91, 97, 0.8, gilt)
    k.box((cx - 0.6, cy - 0.6, 75), (cx + 0.6, cy + 0.6, 79), gilt, "lens_post")
    k.disc((cx, cy, 81), 3.3, 0.6, gilt, axis="y", tilt=-35)
    k.disc((cx, cy, 81), 2.8, 1.0, glass, axis="y", tilt=-35)

if __name__ == "__main__":
    k = kit.Kit("basilica_of_the_lens")
    build(k)
    k.export(HERE / "basilica.glb")
    print({"objects": len(k.coll.objects), "glb": str(HERE / "basilica.glb")})
