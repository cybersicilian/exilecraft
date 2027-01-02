"""Preflight only. Raw providers do not establish the final enabled recipe set."""
import argparse
from collections import Counter
from hashlib import file_digest
from io import BytesIO
import json
from pathlib import Path
import sys
from zipfile import ZipFile
from balance import audit, vector
from stock import ASSETS


def providers(pack, instance):
    for path in pack.namelist():
        if path.endswith(".jar") and "/mods/" in path:
            with ZipFile(BytesIO(pack.read(path))) as jar:
                yield path, jar
    for record in json.loads(pack.read("modrinth.index.json"))["files"]:
        name = record["path"]
        if not name.startswith("mods/") or not name.endswith(".jar"):
            continue
        path = (instance / name).resolve() if instance else None
        if path and path.is_relative_to(instance.resolve()) and path.is_file():
            with path.open("rb") as f:
                if file_digest(f, "sha512").hexdigest() == record["hashes"]["sha512"]:
                    with ZipFile(path) as jar:
                        yield name, jar
                    continue
        yield name, None
    yield "overrides", pack


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pack", type=Path)
    parser.add_argument("--instance", type=Path)
    parser.add_argument("--assets", type=Path, default=ASSETS)
    args = parser.parse_args()
    symbols = set(json.loads((args.assets / "makeup.json").read_text())["elements"])
    bills = {k: vector(row, symbols) for k, row in
             json.loads((args.assets / "element_counts.json").read_text()).items()}
    counts = Counter()
    with ZipFile(args.pack) as pack:
        for source, jar in providers(pack, args.instance):
            if jar is None:
                counts["unverified provider"] += 1
                print(json.dumps([source, None, "unverified provider"]))
                continue
            counts["providers"] += 1
            for path in jar.namelist():
                if "/recipe/" not in path or not path.endswith(".json"):
                    continue
                counts["resources"] += 1
                key = source + "/" + path
                try:
                    row = json.loads(jar.read(path))
                except ValueError:
                    counts["invalid JSON"] += 1
                    print(json.dumps([key, None, "invalid JSON"]))
                    continue
                for error in audit({key: row}, bills, {}, {}):
                    print(json.dumps(error))
                    counts[error[2]] += 1
    print(dict(counts), file=sys.stderr)
    print("Raw provider inventory only. Runtime snapshot required.", file=sys.stderr)
    return 1


if __name__ == "__main__":
    sys.exit(main())
