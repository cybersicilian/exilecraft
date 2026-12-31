"""Where the repository, the content index and the installed pack live, for every tool and generator.

Scripts used to bake in the paths of the machine that first ran them (/home/user/...), so they only ran there (#1042).
Import this instead:

    REPO           the repository root (the folder holding HANDOFF.md above this file)
    CONTENT_INDEX  $CONTENT_INDEX, else pack-run/content-index (what tools/progression/regen.sh builds)
    PACK_RUN       $PACK_RUN, else pack-run at the root (a worktree uses the main checkout's) (what pack/tools/boot-test.sh installs; server/config holds the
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
def _pack_run() -> str:
    """$PACK_RUN, else pack-run at the root; a git worktree has no pack-run of its own, so the main checkout's (#1545)."""
    if os.environ.get("PACK_RUN"):
        return os.environ["PACK_RUN"]
    own, dotgit = os.path.join(REPO, "pack-run"), os.path.join(REPO, ".git")
    if not os.path.isdir(own) and os.path.isfile(dotgit):
        main = open(dotgit).read().split("gitdir:", 1)[-1].strip().split("/.git/", 1)[0]  # <main>/.git/worktrees/<name>
        return os.path.join(main, "pack-run")
    return own


PACK_RUN = _pack_run()
CONTENT_INDEX = os.environ.get("CONTENT_INDEX") or os.path.join(PACK_RUN, "content-index")


def our_resources(repo=REPO):
    """Source builds, including multi-loader subprojects and versioned roots such as Tide's (index_pack.sh)."""
    import glob
    import tomllib
    with open(os.path.join(repo, "pack", "pack.toml"), "rb") as pack:
        version = tomllib.load(pack)["versions"]["minecraft"]
    roots = ("main/resources", "generated/resources", f"main/resources-{version}",
             f"generated-{version}/resources", f"generated-{version}/neoforge-resources")
    return sorted(p for depth in ("*", "*/*") for root in roots
                  for p in glob.glob(os.path.join(repo, "mods", depth, "src", root)))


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
