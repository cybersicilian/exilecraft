"""Sculpted formed machines (#2550): each sculpt built in Blender, its models read back out of Blender into the mod.

    blender -b --python tools/multiblocks/sculpts/run.py -- [NAME ...]   # all sculpts, or the ones named
    python3 tools/multiblocks/sculpts/run.py --check                    # no Blender needed

A sculpt is a module here (`<machine>.py`), of one of two kinds. A machine of one size has `MODELS` (model id under exile_core's models/ -> (elements function,
particle tile, comment)), `POSES` (model id -> a turn for the look, or None) and `MACHINE` (its multiblock id). In
Blender, each model is built from tools/blender/sculpt.py's boxes as a textured mesh (block_model.build), then read
back from the mesh (block_export.read) and written as the model JSON: the file is what Blender holds, so a hand edit
made in the scene exports the same way. A picture of the posed models is written to docs/media/formed/<machine>.png.

A family of sizes (kiln, bloomery, greenhouse, curing chamber) has `FAMILY`, `ACT` and `sculpt(pattern)` instead
(_family.py): every definition it names is sculpted from its own pattern in blocks, its body and dressings shrunk into
the model's bounds and drawn at scale, its signature about its pin. The run writes each definition's models, its form
block's look keys (`model`, `body`, `signature`, `dress`) and forms.json, which formed_models.py re-applies when a
generator rewrites a definition. Its picture is its largest size. `-- --every DIR` also renders every size there.

`--check` (no Blender) fails when a sculpt's model file is missing, has a mixel or a missing tile (block_export's
check, at the scale the definition draws it), when tools/multiblocks/formed_models.py also makes the machine (a
sculpted machine leaves that tool), or when a family's definition does not carry the look keys in forms.json.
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
sys.path.insert(0, str(HERE))
import block_export as be  # noqa: E402
import block_model as bm  # noqa: E402
import sculpt as s  # noqa: E402

ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
ROOTS: bm.Roots = {"exile_core": ASSETS, "minecraft": None}
MEDIA = ROOT / "docs/media/formed"
KEEP = ("__comment", "render_type", "ambientocclusion")


def sculpts(names: list[str] | None = None):
    for path in sorted(HERE.glob("*.py")):
        if path.stem == "run" or path.stem.startswith("_") or (names and path.stem not in names):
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


def run_blender(names: list[str] | None, every: Path | None = None) -> int:
    import model_look as ml
    for name, mod in sculpts(names):
        if hasattr(mod, "FAMILY"):
            run_family(name, mod, every)
            continue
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


# ---- Families of sizes ---------------------------------------------------------------------------------------------

MULTIBLOCKS = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/multiblocks"
FORMS = HERE / "forms.json"


def members(mod) -> list[Path]:
    """The definitions a family sculpts: its id, or every id under its prefix, that has a form block."""
    fam = mod.FAMILY
    out = []
    for path in sorted(MULTIBLOCKS.glob("*.json")):
        if (path.stem == fam or (fam.endswith("_") and path.stem.startswith(fam))) and "form" in json.loads(path.read_text()):
            out.append(path)
    return out


def _num(v: float) -> float | int:
    v = round(v, 4)
    return int(v) if v == int(v) else v


def _rel(v, ctrl) -> list:
    return [_num((v[i] - ctrl[i]) * 16) for i in range(3)]


def run_family(name: str, mod, every: Path | None) -> None:
    import formed_models as fm
    import model_look as ml
    forms = json.loads(FORMS.read_text()) if FORMS.exists() else {}
    paths = members(mod)
    for path in paths:
        p = fm.Pattern(path.stem, json.loads(path.read_text()))
        made = mod.sculpt(p)
        col = ml.collection()
        what, src = path.stem.replace("_", " "), f"tools/multiblocks/sculpts/{name}.py"
        frame = s.Frame.fit([made.body] + [d.shape for d in made.dress])
        objects = []

        def write(part, model_id: str, fr, note: str) -> None:
            obj = bm.build(model_id.rsplit("/", 1)[-1], {"textures": {}, "elements": part.elements()}, ROOTS, col)
            objects.append(obj)
            data = s.export_scaled(obj, ROOTS, fr)
            model_path(model_id).write_text(be.compact({"__comment": note, "render_type": "minecraft:cutout",
                                                        "ambientocclusion": False, **data}))

        keys: dict[str, object] = {"model": f"exile_core:formed/{path.stem}",
                                   "body": {"scale": _num(frame.scale), "at": _rel(frame.centre, p.ctrl)}}
        write(made.body, f"formed/{path.stem}", frame, f"The formed {what}'s still body, sculpted ({src}, built in Blender by "
              f"sculpts/run.py) in the {made.era} sheet; authored about its centre, drawn at scale {_num(frame.scale)} (FormLook.Body).")
        g = made.signature
        if g:
            sf = s.Frame.fit([g.shape], about=g.pivot)
            write(g.shape, f"formed/{path.stem}_{g.part}", sf, f"The formed {what}'s {g.part}, its signature part, sculpted "
                  f"({src}): authored about its pin, drawn at scale {_num(sf.scale)} (FormLook.Signature).")
            sig: dict[str, object] = {"part": g.part, "model": f"exile_core:formed/{path.stem}_{g.part}",
                                      "pivot": _rel(g.pivot, p.ctrl), "axis": g.axis, "motion": g.motion}
            if g.swing:
                sig["swing"] = g.swing
            if g.cycle:
                sig["cycle"] = g.cycle
            sig["scale"] = _num(sf.scale)
            keys["signature"] = sig
        dress, done = [], set()
        for d in made.dress:
            if d.suffix not in done:
                write(d.shape, f"formed/{path.stem}_{d.suffix}", frame, f"The formed {what}'s {d.suffix}: state on its body, "
                      f"in the body's space (FormLook.Dress), sculpted ({src}).")
                done.add(d.suffix)
            entry: dict[str, object] = {"model": f"exile_core:formed/{path.stem}_{d.suffix}"}
            o = d.opts
            if o.get("when"):
                entry["when"] = o["when"]
            if "level" in o:
                entry.update(level=o["level"], of=o["of"], base=_num((o["base"] - p.ctrl[1]) * 16))
            if "slide" in o:
                entry.update(slide=o["slide"], axis=o["axis"], step=o["step"])
            if o.get("lit"):
                entry["lit"] = True
            dress.append(entry)
        if dress:
            keys["dress"] = dress
        text = fm.rewrite(path.read_text(), keys, mod.ACT)
        if text != path.read_text():
            path.write_text(text)
        forms[path.stem] = {"keys": keys, "act": mod.ACT}
        print(f"wrote {path.stem}: body {len(made.body.elements())} elements at scale {_num(frame.scale)}")
        if every:
            every.mkdir(parents=True, exist_ok=True)
            ml.look(objects, every / f"{path.stem}.png")
        if path == paths[-1]:
            MEDIA.mkdir(parents=True, exist_ok=True)
            ml.look(objects, MEDIA / f"{name}.png")
            print(f"wrote {(MEDIA / f'{name}.png').relative_to(ROOT)}")
    FORMS.write_text(json.dumps(dict(sorted(forms.items())), indent=1) + "\n")


def check_family(name: str, mod, forms: dict) -> int:
    import formed_models as fm
    bad = 0
    for path in members(mod):
        form = json.loads(path.read_text())["form"]
        if fm.maker(path.stem):
            print(f"{name}: formed_models.py still makes {path.stem}; take it out of MACHINES")
            bad += 1
        look = forms.get(path.stem)
        if look is None or any(form.get(k) != v for k, v in look["keys"].items()):
            print(f"{name}: {path.stem}'s form block lacks the sculpt's look keys: run the sculpt")
            bad += 1
        models = [(form.get("model"), form.get("body", {}).get("scale", 1))]
        models += [(form["signature"]["model"], form["signature"].get("scale", 1))] if "signature" in form else []
        models += [(d["model"], form.get("body", {}).get("scale", 1)) for d in form.get("dress", [])]
        for ref, scale in dict(models).items():
            file = model_path(ref.split(":", 1)[1]) if ref else None
            if not file or not file.exists():
                print(f"{name}: {path.stem}: {ref} is not written: run the sculpt in Blender")
                bad += 1
                continue
            for problem in be.check(file, ROOTS, scale=scale):
                print(f"{name}: {ref}: {problem}")
                bad += not problem.startswith("warning")
            if "sculpts/" not in json.loads(file.read_text()).get("__comment", ""):
                print(f"{name}: {ref} is not the sculpt's (its comment does not name it): run the sculpt")
                bad += 1
    return bad


def check() -> int:
    import formed_models as fm
    bad = 0
    forms = json.loads(FORMS.read_text()) if FORMS.exists() else {}
    for name, mod in sculpts():
        if hasattr(mod, "FAMILY"):
            bad += check_family(name, mod, forms)
            continue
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
    every = Path(args.pop(args.index("--every") + 1)) if "--every" in args else None
    args = [a for a in args if a != "--every"]
    sys.exit(run_blender(args or None, every))
