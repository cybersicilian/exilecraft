"""Reproduce the cutting graph from the unpacked vanilla server."""
import argparse
import json
from zipfile import ZipFile

from balance import positive
from masonry import CUTS


def capture(path):
    routes = []
    with ZipFile(path) as jar:
        if json.loads(jar.read("version.json"))["id"] != "1.21.1":
            raise ValueError("expected Minecraft 1.21.1")
        for name in jar.namelist():
            if not name.startswith("data/minecraft/recipe/") or not name.endswith(".json"):
                continue
            row = json.loads(jar.read(name))
            if row["type"] != "minecraft:stonecutting":
                continue
            source, result = row["ingredient"], row["result"]
            if (set(row) != {"type", "ingredient", "result"} or set(source) != {"item"}
                    or set(result) - {"id", "count"}):
                raise ValueError("unsupported cut " + name)
            routes.append([source["item"], result["id"], positive(result.get("count", 1))])
    if len(routes) != 250:
        raise ValueError("unexpected vanilla cut count")
    return {"version": "1.21.1", "routes": sorted(routes)}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar")
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    graph = capture(args.jar)
    if args.write:
        CUTS.write_text(json.dumps(graph, indent=1) + "\n")
    elif graph != json.loads(CUTS.read_text()):
        raise SystemExit("stale stonecutting graph")
