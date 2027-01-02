"""Validate linked storage recipes and resolve stump block tags from source."""
import argparse
import json
from pathlib import Path
from zipfile import ZipFile

from storage_stock import SOURCE, recipe_id

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "mods/exile-core/src/main/resources/data/exile_core"
WILD = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness"
TINKERS = ROOT / "mods/exile-tinkers/src/main/resources/data/exile_tinkers"


def read(path):
    return json.loads(path.read_text())


def capture(jar):
    def resolve(value):
        if isinstance(value, dict):
            value = value["id"]
        if not value.startswith("#"):
            return [value]
        ns, tag = value[1:].split(":")
        if ns == "minecraft":
            data = json.loads(jar.read(f"data/minecraft/tags/block/{tag}.json"))
        elif ns == "exile_wilderness":
            data = read(WILD / f"tags/block/{tag}.json")
        else:
            raise ValueError("unknown log tag " + value)
        return [key for entry in data["values"] for key in resolve(entry)]

    woods = {}
    patterns = {}
    for path in sorted((DATA / "recipe").glob("*_chest.json")):
        chest = read(path)
        if chest.get("group") != "exile_core:chest":
            continue
        wood = path.stem.removesuffix("_chest")
        board = chest["key"]["P"]["item"]
        family = {"board": board}
        woods[wood] = family
        for kind in ("chest", "barrel", "crate", "specimen_case"):
            key = recipe_id(wood, kind)
            row = read(DATA / "recipe" / (key.split(":")[1] + ".json"))
            conditions = row.pop("neoforge:conditions", [])
            if conditions not in ([], [{"type": "neoforge:item_exists", "item": board}],
                                   [{"type": "neoforge:mod_loaded", "modid": board.split(":")[0]}]):
                raise ValueError("unknown storage condition " + key)
            if (row["key"]["P"] != {"item": board} or row["result"] != {"id": key, "count": 1}
                    or row["group"] != "exile_core:" + kind):
                raise ValueError("changed storage family " + key)
            row["key"]["P"]["item"] = "BOARD"
            row["result"]["id"] = "RESULT"
            if patterns.setdefault(kind, row) != row:
                raise ValueError("nonuniform recipe " + key)

    for path in (DATA / "tags/block/stump_logs").glob("*.json"):
        values = read(path)["values"]
        woods[path.stem]["logs"] = sorted({k for v in values for k in resolve(v)})
    return {"woods": woods, "patterns": patterns, "cordage": read(TINKERS / "recipe/act0/cordage.json")}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("server")
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    with ZipFile(args.server) as server:
        graph = capture(server)
    if args.write:
        SOURCE.write_text(json.dumps(graph, sort_keys=True, indent=1) + "\n")
    elif graph != read(SOURCE):
        raise SystemExit("stale storage stock")
