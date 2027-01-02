"""Capture vanilla dye production and Create milling of vanilla items."""
import argparse
import json
from pathlib import Path
from zipfile import ZipFile

SOURCE = Path(__file__).with_name("pigment_routes.json")


def capture(server, create):
    routes = {}
    with ZipFile(server) as jar:
        if json.loads(jar.read("version.json"))["id"] != "1.21.1":
            raise ValueError("expected Minecraft 1.21.1")
        for name in jar.namelist():
            if name.startswith("data/minecraft/recipe/") and name.endswith(".json"):
                row = json.loads(jar.read(name))
                if row.get("result", {}).get("id", "").endswith("_dye"):
                    routes[name] = row
    with ZipFile(create) as jar:
        for name in jar.namelist():
            if name.startswith("data/create/recipe/milling/") and name.endswith(".json"):
                row = json.loads(jar.read(name))
                if (any(x["id"].endswith("_dye") for x in row["results"])
                        and row["ingredients"][0].get("item", "").startswith("minecraft:")):
                    routes[name] = row
    return routes


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("server")
    parser.add_argument("create")
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    graph = capture(args.server, args.create)
    if args.write:
        SOURCE.write_text(json.dumps(graph, sort_keys=True, indent=2) + "\n")
    elif graph != json.loads(SOURCE.read_text()):
        raise SystemExit("stale pigment routes")
