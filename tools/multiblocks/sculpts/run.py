"""Sculpted formed machines (#2550): each sculpt built in Blender, its models read back out of Blender into the mod.

    blender -b --python tools/multiblocks/sculpts/run.py -- [NAME ...]   # all sculpts, or the ones named
    python3 tools/multiblocks/sculpts/run.py --check                    # no Blender needed

A sculpt is a module here (`<machine>.py`) with `MODELS` (model id under exile_core's models/ -> (elements function,
particle tile, comment)), `POSES` (model id -> a turn for the look, or None) and `MACHINE` (its multiblock id). In
Blender, each model is built from tools/blender/sculpt.py's boxes as a textured mesh (block_model.build), then read
back from the mesh (block_export.read) and written as the model JSON: the file is what Blender holds, so a hand edit
made in the scene exports the same way. A picture of the posed models is written to docs/media/formed/<machine>.png.

`--check` (no Blender) fails when a sculpt's model file is missing, has a mixel or a missing tile (block_export's
check), or when tools/multiblocks/formed_models.py also makes the machine (a sculpted machine leaves that tool).
"""
from __future__ import annotations

import importlib.util
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / "tools/blender"))
sys.path.insert(0, str(ROOT / "tools/multiblocks"))
import block_export as be  # noqa: E402
import block_model as bm  # noqa: E402
import sculpt as s  # noqa: E402

ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
ROOTS: bm.Roots = {"exile_core": ASSETS, "minecraft": None}
MEDIA = ROOT / "docs/media/formed"
KEEP = ("__comment", "render_type", "ambientocclusion")


def sculpts(names: list[str] | None = None):
    for path in sorted(HERE.glob("*.py")):
        if path.stem == "run" or (names and path.stem not in names):
            continue
        spec = importlib.util.spec_from_file_location(f"sculpt_{path.stem}", path)
        mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mod)
        yield path.stem, mod


def model_path(model_id: str) -> Path:
    return ASSETS / "models" / f"{model_id}.json"


def built(mod, model_id: str) -> dict:
    make, particle, comment = mod.MODELS[model_id]
    return s.model(make(), particle, comment)


def export(obj, pure: dict) -> dict:
    """A model read back out of its Blender object, with the sculpt's own header keys."""
    boxes = be.read(obj, ROOTS)
    particle = bm.texture("#particle", pure["textures"])
    out = be.model(boxes, particle)
    out.pop("parent", None)
    return {**{k: pure[k] for k in KEEP if k in pure}, "textures": out["textures"], "elements": out["elements"]}


def run_blender(names: list[str] | None) -> int:
    import model_look as ml
    for name, mod in sculpts(names):
        col = ml.collection()
        objects = []
        for model_id in mod.MODELS:
            pure = built(mod, model_id)
            obj = bm.build(model_id.rsplit("/", 1)[-1], pure, ROOTS, col)
            data = export(obj, pure)
            model_path(model_id).write_text(be.compact(data))
            problems = be.check(model_path(model_id), ROOTS)
            for p in problems:
                print(f"{model_id}: {p}")
            print(f"wrote {model_path(model_id).relative_to(ROOT)}: {len(data['elements'])} elements")
            turn = mod.POSES.get(model_id)
            if turn:
                ml.pose(obj, turn=turn)
            objects.append(obj)
        MEDIA.mkdir(parents=True, exist_ok=True)
        ml.look(objects, MEDIA / f"{name}.png")
        print(f"wrote {(MEDIA / f'{name}.png').relative_to(ROOT)}")
    return 0


def check() -> int:
    import formed_models as fm
    bad = 0
    for name, mod in sculpts():
        if fm.maker(mod.MACHINE):
            print(f"{name}: formed_models.py still makes {mod.MACHINE}; take it out of MACHINES")
            bad += 1
        for model_id in mod.MODELS:
            path = model_path(model_id)
            if not path.exists():
                print(f"{name}: {model_id} is not written: run the sculpt in Blender")
                bad += 1
                continue
            for p in be.check(path, ROOTS):
                print(f"{name}: {model_id}: {p}")
                bad += not p.startswith("warning")
            if "sculpts/" not in json.loads(path.read_text()).get("__comment", ""):
                print(f"{name}: {model_id} is not the sculpt's (its comment does not name it): run the sculpt")
                bad += 1
    return 1 if bad else 0


if __name__ == "__main__":
    if "--check" in sys.argv:
        sys.exit(check())
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    sys.exit(run_blender(args or None))
