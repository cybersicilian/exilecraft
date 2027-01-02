"""Extract counted component dependencies and verify the source against the pack index."""
import argparse
from hashlib import sha256
from io import BytesIO
import json
from pathlib import Path
from zipfile import ZipFile
from balance import audit, vector
from stock import ASSETS
from substances import SOURCE, formulas


def extract(pack):
    with ZipFile(pack) as archive:
        path, = [k for k in archive.namelist() if k.startswith("overrides/mods/chemlib-") and k.endswith(".jar")]
        data = archive.read(path)
    with ZipFile(BytesIO(data)) as z:
        def rows(name):
            return json.loads(z.read(f"data/chemlib/{name}.json"))[name]
        elements = {e["name"]: e["abbreviation"] for e in rows("elements")}
        def count(n):
            if type(n) is int or isinstance(n, str) and n.isdecimal():
                return int(n)
            raise ValueError("invalid coefficient")
        compounds = {c["name"]: [[p["name"], count(p.get("count", 1))] for p in c["components"]]
                     for c in rows("compounds")}
        if len(elements) != len(rows("elements")) or len(compounds) != len(rows("compounds")):
            raise ValueError("duplicate substance")
        formulas(elements, compounds)
        recipes = {k: json.loads(z.read(k)) for k in z.namelist() if "/recipe/" in k and k.endswith(".json")}
    return dict(provider=Path(path).name, sha256=sha256(data).hexdigest(),
                elements=elements, compounds=compounds), recipes


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pack", type=Path)
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    result, recipes = extract(args.pack)
    if args.write:
        SOURCE.write_text(json.dumps(result, sort_keys=True, indent=1) + "\n")
    elif result != json.loads(SOURCE.read_text()):
        raise SystemExit("stale formula data")
    chart = set(json.loads((ASSETS / "makeup.json").read_text())["elements"])
    bills = {k: vector(row, chart) for k, row in json.loads((ASSETS / "element_counts.json").read_text()).items()}
    failures = list(audit(recipes, bills, {"c:glass_blocks": ["minecraft:glass"]}, {}))
    if not recipes or failures:
        raise SystemExit(f"provider audit failed: {failures[:3]}")
    print(len(recipes), "provider recipes. Glass tag tested with plain glass only.")
