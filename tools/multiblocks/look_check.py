"""Formed models wear their era's texture sheet (#2546, docs/multiblock-look-and-panels.md § The four eras).

    python3 tools/multiblocks/look_check.py           # one line per model: its era and what it draws from
    python3 tools/multiblocks/look_check.py --check   # exit 1 if any formed model breaks the rule

A formed model (assets/exile_core/models/formed/*.json) may draw only from textures/formed/<era>/, the era of the
multiblock that names it: Hearth for Acts 0-2, Mill 3-5, Foundry 6-7, Star 8-10, read from the multiblock's
"act" (data/exile_core/exile/multiblocks/*.json, wherever the key sits). Two faults:
- a vanilla or other mod's texture (minecraft:block/*, create:*, a recolour of them);
- a texture of the pack's formed sheets, but another era's.
A Ritual Cairn's inlaid corner block follows its foundation. Check the complete generated model and
allow exactly that material in the designated slots. The surrounding trim still follows the era.
A model no multiblock names, or whose multiblock has no act, is reported as having no era (also a fault: give the
multiblock its act). Two more faults, of a definition (#2550): a form block that names no model (the machine would
draw its frame blocks back), and a model, signature or dressing it names that is not a file under models/formed/.
The models themselves are written by tools/multiblocks/formed_models.py (generated cuboids) or sculpted in Blender
(tools/multiblocks/sculpts/, #2550); the last line says how many formed bodies are not yet sculpted (the redo is done when none
are), and names them without --check. The era trims and upgrade brackets (trim_<era>, bracket_<era>, #2614) are named by no
multiblock: FormedBodyRenderer picks them by the machine's grade, and their era is the one in their name. Texture references to another key of the model ("#log") are followed, not judged.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

if __package__:
    from . import cairn_courses
else:
    import cairn_courses

COURSES = {"heartblood_" + name: model.body() for name, model in cairn_courses.models()}

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "mods/exile-core/src/main/resources"
MODELS = RES / "assets/exile_core/models/formed"
MULTIBLOCKS = RES / "data/exile_core/exile/multiblocks"
FORMED = "exile_core:formed/"
ERAS = (("hearth", range(0, 3)), ("mill", range(3, 6)), ("foundry", range(6, 8)), ("star", range(8, 11)))
MODEL_REF = re.compile(r'"exile_core:formed/([a-z0-9_/]+)"')
ERA_PART = re.compile(r"^(?:trim|bracket)_(hearth|mill|foundry|star)$")


def era_of(act: int) -> str | None:
    return next((name for name, acts in ERAS if act in acts), None)


def find_act(node: object) -> int | None:
    """The first "act" anywhere in a multiblock's JSON."""
    if isinstance(node, dict):
        if isinstance(node.get("act"), int):
            return node["act"]
        children = list(node.values())
    elif isinstance(node, list):
        children = node
    else:
        return None
    for child in children:
        act = find_act(child)
        if act is not None:
            return act
    return None


def model_eras() -> dict[str, str | None]:
    """Formed model name -> its era, from the multiblocks that name it."""
    out: dict[str, str | None] = {}
    for path in sorted(MULTIBLOCKS.glob("*.json")):
        text = path.read_text()
        names = MODEL_REF.findall(text)
        if path == cairn_courses.CONFIG:
            names.extend(COURSES)
        if not names:
            continue
        act = find_act(json.loads(text))
        for name in names:
            out[name] = era_of(act) if act is not None else None
    return out


def definition_faults() -> list[str]:
    """Definitions that form with no model, or name a formed model that is not there."""
    out = []
    for name, expected in COURSES.items():
        file = MODELS / f"{name}.json"
        if not file.is_file() or json.loads(file.read_text()) != expected:
            out.append(f"{name}: regenerate the Ritual Cairn with cairn_courses.py")
    for path in sorted(MULTIBLOCKS.glob("*.json")):
        text = path.read_text()
        form = json.loads(text).get("form")
        if form is None:
            continue
        if not form.get("model"):
            out.append(f"{path.stem}: its form block names no model")
        for name in MODEL_REF.findall(text):
            if not (MODELS / f"{name}.json").is_file():
                out.append(f"{path.stem}: names exile_core:formed/{name}, which is not a model")
    return out


def sources() -> tuple[list[str], list[str]]:
    """The bodies the definitions name, split by what wrote them: formed_models.py's cuboids, or a Blender sculpt."""
    generated, sculpted = [], []
    for path in sorted(MULTIBLOCKS.glob("*.json")):
        model = (json.loads(path.read_text()).get("form") or {}).get("model", "")
        file = MODELS / f"{model.removeprefix(FORMED)}.json"
        if model.startswith(FORMED) and file.is_file():
            comment = json.loads(file.read_text()).get("__comment", "")
            (sculpted if "sculpts/" in comment else generated).append(path.stem)
    return generated, sculpted


def faults(model: Path, era: str | None) -> list[str]:
    textures: dict[str, str] = json.loads(model.read_text()).get("textures", {})
    if era is None:
        return ["no era: no multiblock with an act names this model"]
    out = []
    for key, tex in textures.items():
        if tex.startswith("#"):
            continue
        if model.stem in COURSES and tex in cairn_courses.GEMS and COURSES[model.stem]["textures"].get(key) == tex:
            continue
        if not tex.startswith(FORMED):
            out.append(f"{key}: {tex} is not from the pack's formed sheets")
        elif not tex.startswith(f"{FORMED}{era}/"):
            out.append(f"{key}: {tex} is not from the {era} sheet")
    return out


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    eras = model_eras()
    bad = 0
    for model in sorted(MODELS.glob("*.json")):
        part = ERA_PART.match(model.stem)
        era = part.group(1) if part else eras.get(model.stem)
        found = faults(model, era)
        bad += bool(found)
        if found or not args.check:
            print(f"{model.stem} ({era or 'no era'}): {'ok' if not found else ''}")
            for f in found:
                print(f"  {f}")
    missing = definition_faults()
    for line in missing:
        print(line)
    generated, sculpted = sources()
    print(f"formed bodies: {len(sculpted)} sculpted in Blender, {len(generated)} not yet sculpted"
          + ("" if args.check or not generated else f": {', '.join(generated)}"))
    if args.check:
        sys.exit(1 if bad or missing else 0)


if __name__ == "__main__":
    main()
