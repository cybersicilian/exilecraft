"""Builds the sculpted formed machines (tools/multiblocks/formed_sculpts.py) in Blender, exports their model files and
names them in each definition's form block (#2550).

    blender -b --factory-startup --python tools/multiblocks/formed_sculpt_run.py                 # write everything
    blender -b --factory-startup --python tools/multiblocks/formed_sculpt_run.py -- --only kiln_3 --preview /tmp/f
    blender -b --factory-startup --python tools/multiblocks/formed_sculpt_run.py -- --check      # exit 1 if stale
    blender --python tools/multiblocks/formed_sculpt_run.py -- --only kiln_3 --keep             # open to edit by hand

Each machine is built as mesh objects in a collection "formed:<id>" (body, signature, dressings) and read back from
the meshes by tools/blender/block_export.py, so a hand edit in Blender exports the same way (--keep leaves the scene
open; export with sculpt.export). The look keys (model, body, signature, dress) go into the definition and into
formed_sculpts.json beside this file, which formed_models.py re-applies when a generator rewrites a definition, so the
definitions keep their look without Blender. `--preview DIR` renders each machine from the south-east and the
north-west, every dressing shown.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "tools/blender"))
import formed_models as fm  # noqa: E402
import formed_sculpts as fs  # noqa: E402
import sculpt  # noqa: E402

CORE = ROOT / "mods/exile-core/src/main/resources"
MULTIBLOCKS = CORE / "data/exile_core/exile/multiblocks"
MODELS = CORE / "assets/exile_core/models/formed"
ROOTS = {"exile_core": CORE / "assets/exile_core", "minecraft": None}
SIDECAR = HERE / "formed_sculpts.json"
TOOL = "tools/multiblocks/formed_sculpts.py"


def model_text(data: dict, comment: str) -> str:
    lines = ["{", f'  "__comment": {json.dumps(comment)},', '  "render_type": "minecraft:cutout",', '  "ambientocclusion": false,',
             f'  "textures": {json.dumps(data["textures"])},', '  "elements": [']
    els = data["elements"]
    lines += ["    " + json.dumps(el) + ("," if i < len(els) - 1 else "") for i, el in enumerate(els)]
    return "\n".join(lines + ["  ]", "}", ""])


def rel(v: tuple, ctrl: tuple) -> list:
    return [fm.num((v[i] - ctrl[i]) * 16) for i in range(3)]


def machine(path: Path, make, preview: Path | None, keep: bool) -> tuple[dict[Path, str], dict]:
    """One machine's model files (path -> text) and its form block's look keys."""
    name = path.stem
    p = fm.Pattern(name, json.loads(path.read_text()))
    s: fs.Sculpt = make(p)
    col = sculpt.collection(f"formed:{name}")
    what = name.replace("_", " ")
    frame = sculpt.Frame.fit([s.body] + [d.shape for d in s.dress])
    files: dict[Path, str] = {}
    objs = []

    def out(part: sculpt.Part, file: str, fr: sculpt.Frame, comment: str):
        obj = sculpt.build(part, ROOTS, col)
        obj.name = f"{name}:{part.name}"
        objs.append(obj)
        files[MODELS / f"{file}.json"] = model_text(sculpt.export(obj, ROOTS, fr), comment)

    out(s.body, name, frame, f"The formed {what}'s still body, sculpted in Blender ({TOOL}, built by formed_sculpt_run.py) in the "
        f"{s.era} sheet; authored about its own centre and drawn at scale {fm.num(frame.scale)} (FormLook.Body). Do not edit by hand.")
    keys: dict[str, object] = {"model": f"exile_core:formed/{name}",
                               "body": {"scale": fm.num(frame.scale), "at": rel(frame.centre, p.ctrl)}}
    if s.signature:
        g = s.signature
        sf = sculpt.Frame.fit([g.shape], about=g.pivot)
        out(g.shape, f"{name}_{g.part}", sf, f"The formed {what}'s {g.part}, its signature part, sculpted in Blender ({TOOL}): authored "
            f"about its pin and drawn at scale {fm.num(sf.scale)} (FormLook.Signature). Do not edit by hand.")
        sig: dict[str, object] = {"part": g.part, "model": f"exile_core:formed/{name}_{g.part}", "pivot": rel(g.pivot, p.ctrl),
                                  "axis": g.axis, "motion": g.motion}
        if g.swing:
            sig["swing"] = g.swing
        if g.cycle:
            sig["cycle"] = g.cycle
        sig["scale"] = fm.num(sf.scale)
        keys["signature"] = sig
    dress = []
    for d in s.dress:
        if MODELS / f"{name}_{d.suffix}.json" not in files:
            out(d.shape, f"{name}_{d.suffix}", frame, f"The formed {what}'s {d.suffix}: state on its body, in the body's space "
                f"(FormLook.Dress), sculpted in Blender ({TOOL}). Do not edit by hand.")
        entry: dict[str, object] = {"model": f"exile_core:formed/{name}_{d.suffix}"}
        o = d.opts
        if o.get("when"):
            entry["when"] = o["when"]
        if "level" in o:
            entry.update(level=o["level"], of=o["of"], base=fm.num((o["base"] - p.ctrl[1]) * 16))
        if "slide" in o:
            entry.update(slide=o["slide"], axis=o["axis"], step=o["step"])
        if o.get("lit"):
            entry["lit"] = True
        dress.append(entry)
    if dress:
        keys["dress"] = dress
    if preview:
        preview.mkdir(parents=True, exist_ok=True)
        sculpt.render(objs, preview / f"{name}_se.png")
        sculpt.render(objs, preview / f"{name}_nw.png", yaw=215)
    if not keep:
        sculpt.collection(f"formed:{name}")
    return files, keys


def plan(only: list[str], preview: Path | None, keep: bool) -> tuple[dict[Path, str], dict]:
    files: dict[Path, str] = {}
    looks = json.loads(SIDECAR.read_text()) if SIDECAR.exists() else {}
    for path in sorted(MULTIBLOCKS.glob("*.json")):
        entry = fs.maker(path.stem)
        if not entry or "form" not in json.loads(path.read_text()) or (only and path.stem not in only):
            continue
        make, act = entry
        models, keys = machine(path, make, preview, keep)
        files.update(models)
        files[path] = fm.rewrite(path.read_text(), keys, act)
        looks[path.stem] = {"keys": keys, "act": act}
    files[SIDECAR] = json.dumps(dict(sorted(looks.items())), indent=1) + "\n"
    return files, looks


def main() -> int:
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", nargs="*", default=[])
    ap.add_argument("--preview", type=Path)
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--keep", action="store_true", help="leave the machines in the scene")
    a = ap.parse_args(argv)
    files, _ = plan(a.only, a.preview, a.keep)
    stale = [f for f, text in files.items() if not f.exists() or f.read_text() != text]
    if a.check:
        for f in stale:
            print(f"out of date: {f.relative_to(ROOT)}")
        return 1 if stale else 0
    for f in stale:
        f.write_text(files[f])
    print(f"formed sculpts: {len(stale)} files written")
    return 0


if __name__ == "__main__":
    code = main()
    if "--keep" not in sys.argv:
        sys.exit(code)
