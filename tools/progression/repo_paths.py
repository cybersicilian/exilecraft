"""Where the repository, the content index and the installed pack live, for every tool and generator.

Scripts used to bake in the paths of the machine that first ran them (/home/user/...), so they only ran there (#1042).
Import this instead:

    REPO           the repository root (the folder holding HANDOFF.md above this file)
    CONTENT_INDEX  $CONTENT_INDEX, else pack-run/content-index (what tools/progression/regen.sh builds)
    PACK_RUN       $PACK_RUN, else pack-run at the root (what pack/tools/boot-test.sh installs; server/config holds the
                   installed default configs)

A script outside tools/progression reaches this module with `sys.path.insert(0, <path to tools/progression>)`.
"""
import os
from pathlib import Path


def _repo_root() -> str:
    for parent in Path(__file__).resolve().parents:
        if (parent / "HANDOFF.md").is_file() and (parent / "tools").is_dir():
            return str(parent)
    raise RuntimeError("repo_paths.py is not inside the friendsgiving repository")


REPO = _repo_root()
PACK_RUN = os.environ.get("PACK_RUN") or os.path.join(REPO, "pack-run")
CONTENT_INDEX = os.environ.get("CONTENT_INDEX") or os.path.join(PACK_RUN, "content-index")


def index_json(name: str, index: str = None) -> dict:
    """The content index entry for one jar (`<name>.json`), or an empty entry when the jar has left the pack, so a
    family generator that still names a dropped mod's rows keeps running (#1105)."""
    import json
    path = os.path.join(index or CONTENT_INDEX, name if name.endswith(".json") else name + ".json")
    if not os.path.isfile(path):
        return {"items": [], "blocks": [], "recipes": {}, "tags": {}, "lang": {}, "loot_tables": {}, "worldgen": {},
                "advancements": {}, "jarjar": {}, "mods": []}
    with open(path, encoding="utf-8") as fh:
        return json.load(fh)
