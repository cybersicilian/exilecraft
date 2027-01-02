"""Replay reviewed ordinary production against the vanilla server and Create jars."""
import argparse
import json
from zipfile import ZipFile

from balance import audit, vector
from ordinary import SOURCE
from stock import ASSETS

REFUNDS = {"minecraft:" + kind + "_bucket": "minecraft:bucket" for kind in ("milk", "water", "lava")}
REFUNDS["minecraft:honey_bottle"] = "minecraft:glass_bottle"


def vanilla(jar):
    if json.loads(jar.read("version.json"))["id"] != "1.21.1":
        raise ValueError("expected Minecraft 1.21.1")
    rows = {}
    tags = {}

    def resolve(key):
        if key not in tags:
            path = "data/minecraft/tags/item/" + key.removeprefix("minecraft:") + ".json"
            entries = json.loads(jar.read(path))["values"]
            tags[key] = sorted({i for v in entries for i in (resolve(v[1:]) if v.startswith("#") else [v])})
        return tags[key]

    for name in jar.namelist():
        if name.startswith("data/minecraft/recipe/") and name.endswith(".json"):
            rows[name.split("/recipe/")[1][:-5]] = json.loads(jar.read(name))
        if name.startswith("data/minecraft/tags/item/") and name.endswith(".json"):
            resolve("minecraft:" + name.split("/item/")[1][:-5])
    # The optional bundle datapack ships in the server but is not always active.
    rows["bundle"] = json.loads(jar.read("data/minecraft/datapacks/bundle/data/minecraft/recipe/bundle.json"))
    if len(rows) != 1291:
        raise ValueError("unexpected vanilla recipe count")
    return rows, tags


def ore_routes(jar):
    rows, tags = {}, {}
    for metal in ("copper", "gold", "iron"):
        tags["c:raw_materials/" + metal] = ["minecraft:raw_" + metal]
        tags["c:storage_blocks/raw_" + metal] = ["minecraft:raw_" + metal + "_block"]
    for path in jar.namelist():
        if not path.startswith("data/create/recipe/") or not path.endswith(".json"):
            continue
        name = path.split("/recipe/")[1][:-5]
        if name.startswith("crushing/") and name.endswith("_ore"):
            row = json.loads(jar.read(path))
            if row["ingredients"][0].get("item", "").startswith("minecraft:"):
                rows[name] = row
        for metal in ("copper", "gold", "iron"):
            if name in ("crushing/raw_" + metal, "crushing/raw_" + metal + "_block",
                        "splashing/crushed_raw_" + metal):
                rows[name] = json.loads(jar.read(path))
    if len(rows) != 27:
        raise ValueError("unexpected ore recipe count")
    return rows, tags


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("server")
    parser.add_argument("create")
    args = parser.parse_args()
    with ZipFile(args.server) as jar:
        rows, tags = vanilla(jar)
    graph = json.loads(SOURCE.read_text())
    products = {row["result"]["id"] for row in graph["recipes"].values()}
    current = {k: row for k, row in rows.items() if row.get("result", {}).get("id") in products}
    if current != graph["recipes"] or any(tags[k] != v for k, v in graph["tags"].items()):
        raise SystemExit("stale ordinary stock routes")
    with ZipFile(args.create) as jar:
        ores, ore_tags = ore_routes(jar)
    elements = json.loads((ASSETS / "makeup.json").read_text())["elements"]
    stock = json.loads((ASSETS / "element_counts.json").read_text())
    bills = {k: vector(v, elements.keys()) for k, v in stock.items()}
    errors = list(audit(ores, bills, ore_tags, REFUNDS))
    print(len(ores), "Create ore routes,", len(errors), "issues")
    errors.extend(audit(rows, bills, tags, REFUNDS))
    for error in errors:
        print(json.dumps(error))
    print(len(rows), "vanilla recipes including optional bundle,", len({e[0] for e in errors}), "unresolved across both providers")
    raise SystemExit(int(bool(errors)))
