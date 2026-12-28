"""Extract a reproducible item and block tag workload, without loading a world."""
from collections import defaultdict
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile

tags = defaultdict(set)
pattern = re.compile(r"data/([^/]+)/tags/(item|block)/(.+)\.json")
def read(name, data):
    match = pattern.fullmatch(name)
    if not match:
        return
    namespace, registry, path = match.groups()
    try:
        doc = json.loads(data())
    except (json.JSONDecodeError, UnicodeDecodeError):
        return
    for value in doc.get("values", []):
        if isinstance(value, dict):
            value = value.get("id")
        if isinstance(value, str) and not value.startswith("#"):
            key = value if ":" in value else "minecraft:" + value
            if re.fullmatch(r"[a-z._0-9-]+:[a-z._/0-9-]+", key):
                tags[registry, namespace + ":" + path].add(key)

for file in sorted((Path(sys.argv[1]) / "mods").glob("*.jar")):
    with ZipFile(file) as jar:
        for name in jar.namelist():
            if "/tags/" in name:
                read(name, lambda: jar.read(name))
if len(sys.argv) > 2:
    for folder in sorted(Path(sys.argv[2]).iterdir()):
        for kind in ("item", "block"):
            for file in (folder / "data").glob(f"*/tags/{kind}/**/*.json"):
                read(file.relative_to(folder).as_posix(), file.read_bytes)

for (kind, name), items in sorted(tags.items()):
    if items:
        print(kind, name, *sorted(items), sep="\t")
