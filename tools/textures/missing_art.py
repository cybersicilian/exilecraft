"""Item art still missing in our mods: the list a ChatGPT backfill starts from (docs/sprite-style.md).

    python3 tools/textures/missing_art.py           # one line per gap; exit 1 if any

Three kinds of gap, in our own namespaces (exile_*, clay_soldiers):
- missing:   a model names a texture of ours that no file holds (the game draws the purple and black check);
- stand-in:  an item model drawn only with vanilla textures, or one whose "_comment" calls itself a placeholder or stand-in;
- no model:  an item in the lang file with neither models/item/<id>.json nor items/<id>.json.
Not gaps: models that borrow another mod's art on purpose (Tinkers prefabs), Dynamic Trees branches (their tree's log),
items drawn by a renderer (parent builtin/entity) and lang names that are templates ("%s Hunt Banner").
"""
from __future__ import annotations

import glob
import json
import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
OURS = ("exile", "clay_soldiers")
RES = ("mods/*/src/*/resources", "mods/*/common/src/main/resources")


def _json(path: str) -> dict:
    try:
        with open(path) as f:
            data = json.load(f)
        return data if isinstance(data, dict) else {}
    except (OSError, ValueError):
        return {}


def _assets(folder: str, ext: str) -> list[tuple[str, str, str]]:
    """(file, namespace, path under the folder without ext) for every asset of ours under assets/<ns>/<folder>/."""
    out = []
    for res in RES:
        for p in glob.glob(f"{res}/assets/*/{folder}/**/*{ext}", recursive=True):
            ns = p.split("/assets/")[1].split("/")[0]
            if ns.startswith(OURS):
                out.append((p, ns, p.split(f"/{folder}/", 1)[1][: -len(ext)]))
    return out


def _disabled_seed(ns: str, item: str) -> bool:
    """Dynamic Trees can supply a translation while explicitly disabling the seed item."""
    if not item.endswith("_seed"):
        return False
    species = item.removesuffix("_seed")
    return any(_json(path).get("generate_seed") is False for res in RES
               for path in glob.glob(f"{res}/trees/{ns}/species/{species}.json"))


def gaps() -> list[str]:
    os.chdir(ROOT)
    textures = {f"{ns}:{rel}" for _, ns, rel in _assets("textures", ".png")}
    models = {f"{ns}:{rel}" for _, ns, rel in _assets("models/item", ".json")}
    items = {f"{ns}:{rel}" for _, ns, rel in _assets("items", ".json")}
    out = []
    for path, ns, rel in _assets("models", ".json"):
        model = _json(path)
        refs = [v for v in (model.get("textures") or {}).values() if isinstance(v, str) and not v.startswith("#")]
        full = [v if ":" in v else f"minecraft:{v}" for v in refs]
        for ref in full:
            if ref.startswith(OURS) and ref not in textures:
                out.append(f"missing:  {ref}  ({ns}:models/{rel})")
        note = str(model.get("_comment", "")).lower()
        placeholder = "placeholder" in note or "stand-in" in note
        drawn_elsewhere = model.get("parent") == "minecraft:builtin/entity" or rel.endswith("_branch")
        if rel.startswith("item/") and full and not drawn_elsewhere and (
                placeholder or all(r.startswith("minecraft:") for r in full)):
            out.append(f"stand-in: {ns}:{rel}  ({', '.join(full)})")
    for lang, ns, _ in _assets("lang", "en_us.json"):
        for key, name in _json(lang).items():
            parts = key.split(".")
            if len(parts) == 3 and parts[0] == "item" and parts[1].startswith(OURS) and "%" not in str(name):
                rl = f"{parts[1]}:{parts[2]}"
                if rl not in models and rl not in items and not _disabled_seed(parts[1], parts[2]):
                    out.append(f"no model: {rl}")
    return sorted(set(out))


def main() -> int:
    found = gaps()
    print("\n".join(found) or "no gaps")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
