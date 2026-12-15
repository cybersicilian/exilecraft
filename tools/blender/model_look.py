"""Looking at block models in Blender: render one or more models, posed, to a PNG sheet of views. General.

Runs inside Blender (bpy), headless or not. Models come in as block_model builds them (one mesh object each, nearest-
pixel textures); a part can be turned about a pin, as a renderer would pose it. Each view is a camera on a sphere
about the models' middle (azimuth from the south, clockwise seen from above; elevation up), drawn with Workbench
in the textures' own colours, and the views are laid side by side in one image.

    blender -b --python tools/blender/model_look.py -- out.png ns=<assets dir> ... \
        <model ref>[@x,y,z][~axis,degrees,px,py,pz] ...

`@` moves a model by texels; `~` turns it about an axis through a pin in texels. A model ref is `ns:path` under
`models/` or a .json file. From Python, `look(objects, out, views)` renders objects already in the scene.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import block_model as bm  # noqa: E402

VIEWS = ((35.0, 25.0), (-35.0, 25.0), (90.0, 10.0), (180.0 + 35.0, 30.0))  # front left, front right, side, back
COLLECTION = "Model look"


def collection():
    import bpy
    col = bpy.data.collections.get(COLLECTION)
    if col is None:
        col = bpy.data.collections.new(COLLECTION)
        bpy.context.scene.collection.children.link(col)
    for obj in list(col.objects):
        data = obj.data
        bpy.data.objects.remove(obj)
        if data is not None and getattr(data, "users", 1) == 0:
            bpy.data.meshes.remove(data)
    return col


def texel_to_blender(p: tuple[float, float, float]):
    """A point in model texels as Blender metres (block_model's frame: x east, -y south, z up)."""
    from mathutils import Vector
    x, y, z = p
    return Vector(((x - 8) / 16, -(z - 8) / 16, y / 16))


def pose(obj, at: tuple[float, float, float] = (0, 0, 0), turn: tuple[str, float, tuple] | None = None) -> None:
    """Moves an object by texels and turns it about an axis through a pin (texels), right-handed as the game turns."""
    from mathutils import Matrix
    move = Matrix.Translation(texel_to_blender(at) - texel_to_blender((0, 0, 0)))
    if turn:
        axis, degrees, pin = turn
        # Model x is Blender x, model y is Blender z, model z is Blender -y.
        vec = {"x": (1, 0, 0), "y": (0, 0, 1), "z": (0, -1, 0)}[axis]
        p = texel_to_blender(pin)
        rot = Matrix.Translation(p) @ Matrix.Rotation(math.radians(degrees), 4, vec) @ Matrix.Translation(-p)
        move = move @ rot
    obj.matrix_world = move @ obj.matrix_world


def _bounds(objects):
    from mathutils import Vector
    pts = [o.matrix_world @ Vector(c) for o in objects for c in o.bound_box]
    lo = Vector(tuple(min(p[i] for p in pts) for i in range(3)))
    hi = Vector(tuple(max(p[i] for p in pts) for i in range(3)))
    return lo, hi


def look(objects, out: Path, views=VIEWS, size: int = 400) -> Path:
    """Renders the objects from each view and writes the views side by side to `out` (PNG)."""
    import bpy
    from mathutils import Vector
    scene = bpy.context.scene
    scene.render.engine = "BLENDER_WORKBENCH"
    shading = scene.display.shading
    shading.light = "STUDIO"
    shading.color_type = "TEXTURE"
    shading.show_shadows = True
    shading.show_cavity = False
    scene.display.render_aa = "OFF"  # keep the pixels crisp
    scene.render.resolution_x = scene.render.resolution_y = size
    scene.render.film_transparent = False
    scene.world = scene.world or bpy.data.worlds.new("World")
    scene.world.color = (0.32, 0.36, 0.42)
    hidden = [o for o in scene.objects if o.type == "MESH" and o not in objects]
    for o in hidden:
        o.hide_render = True
    lo, hi = _bounds(objects)
    mid = (lo + hi) / 2
    radius = (hi - lo).length / 2
    cam_data = bpy.data.cameras.get("Model look") or bpy.data.cameras.new("Model look")
    cam_data.type = "ORTHO"
    cam_data.ortho_scale = radius * 2.2
    cam = bpy.data.objects.get("Model look") or bpy.data.objects.new("Model look", cam_data)
    if cam.name not in scene.collection.objects:
        scene.collection.objects.link(cam)
    scene.camera = cam
    shots = []
    tmp = out.with_suffix("")
    for i, (az, el) in enumerate(views):
        a, e = math.radians(az), math.radians(el)
        # Azimuth 0 looks from the south (Blender -y) at the model's front.
        d = Vector((math.sin(a) * math.cos(e), -math.cos(a) * math.cos(e), math.sin(e)))
        cam.location = mid + d * radius * 4
        cam.rotation_euler = (-d).to_track_quat("-Z", "Y").to_euler()
        cam_data.clip_end = radius * 10
        shot = Path(f"{tmp}_{i}.png")
        scene.render.filepath = str(shot)
        bpy.ops.render.render(write_still=True)
        shots.append(shot)
    for o in hidden:
        o.hide_render = False
    _side_by_side(shots, out, size)
    for s in shots:
        s.unlink()
    return out


def _side_by_side(shots: list[Path], out: Path, size: int) -> None:
    import bpy
    sheet = bpy.data.images.new("model look sheet", size * len(shots), size, alpha=True)
    px = [0.0] * (size * len(shots) * size * 4)
    for i, shot in enumerate(shots):
        img = bpy.data.images.load(str(shot))
        src = list(img.pixels)
        for y in range(size):
            row = (y * size) * 4
            dst = (y * size * len(shots) + i * size) * 4
            px[dst:dst + size * 4] = src[row:row + size * 4]
        bpy.data.images.remove(img)
    sheet.pixels = px
    settings = bpy.context.scene.render.image_settings
    settings.file_format, settings.color_mode, settings.color_depth, settings.compression = "PNG", "RGB", "8", 100
    sheet.save_render(str(out), scene=bpy.context.scene)  # 8-bit RGB, fully compressed: small enough to commit
    bpy.data.images.remove(sheet)


def _parse(item: str):
    turn = None
    at = (0.0, 0.0, 0.0)
    if "~" in item:
        item, _, t = item.partition("~")
        a, deg, px, py, pz = t.split(",")
        turn = (a, float(deg), (float(px), float(py), float(pz)))
    if "@" in item:
        item, _, p = item.partition("@")
        at = tuple(float(c) for c in p.split(","))
    return item, at, turn


def main(argv: list[str]) -> int:
    out = Path(argv[0])
    roots: bm.Roots = {"minecraft": None}
    objects = []
    col = collection()
    for item in argv[1:]:
        if "=" in item and "~" not in item and "@" not in item:
            ns, _, d = item.partition("=")
            roots[ns] = Path(d)
            continue
        ref, at, turn = _parse(item)
        data = bm.load(Path(ref) if ref.endswith(".json") else ref, roots)
        obj = bm.build(Path(ref).stem if ref.endswith(".json") else ref.rsplit("/", 1)[-1], data, roots, col)
        pose(obj, at, turn)
        objects.append(obj)
    look(objects, out)
    print(f"wrote {out}")
    return 0


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    sys.exit(main(args))
