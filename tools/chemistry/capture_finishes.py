"""Capture one-for-one bench groups using the actual bundled Chipped provider."""
from collections import defaultdict
from hashlib import sha256, sha512
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile
import argparse
import json
from finishes import SOURCE


def extract(pack, mods):
    with ZipFile(pack) as archive:
        files = json.loads(archive.read("modrinth.index.json"))["files"]
        record, = [f for f in files if f["path"].startswith("mods/chipped-") and f["path"].endswith(".jar")]
        path = record["path"]
        data = (mods / Path(path).name).read_bytes()
        if sha512(data).hexdigest() != record["hashes"]["sha512"]:
            raise ValueError("different Chipped provider")
    with ZipFile(BytesIO(data)) as z:
        tags = set()
        for k in z.namelist():
            if not k.startswith("data/chipped/recipe/") or not k.endswith(".json"):
                continue
            row = json.loads(z.read(k))
            if row["type"] == "chipped:workbench":
                tags.update(x["tag"] for x in row["ingredients"])
        groups = defaultdict(set)
        for tag in sorted(tags):
            mod, key = tag.split(":")
            members = json.loads(z.read(f"data/{mod}/tags/item/{key}.json"))["values"]
            if any(not isinstance(k, str) or k.startswith("#") for k in members):
                raise ValueError("nonliteral member " + tag)
            bases = {x if ":" in x else "minecraft:" + x for x in members if not x.startswith("chipped:")}
            if not bases:
                continue
            base, = bases
            groups[base].update(x for x in members if x.startswith("chipped:"))
    if not groups:
        raise ValueError("empty provider")
    return dict(provider=path, sha256=sha256(data).hexdigest(), groups={k: sorted(v) for k, v in groups.items()})


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pack", type=Path)
    parser.add_argument("mods", type=Path)
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    result = extract(args.pack, args.mods)
    if args.write:
        SOURCE.write_text(json.dumps(result, sort_keys=True, indent=1) + "\n")
    if result != json.loads(SOURCE.read_text()):
        raise SystemExit("stale finish groups")
    print(len(result["groups"]), "anchored groups")
