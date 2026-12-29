"""Project top-level installed recipe JSON into a deterministic JEI lookup workload."""
import json
import re
import sys
import zipfile
from pathlib import Path


def keys(value):
    if isinstance(value, list):
        for item in value:
            yield from keys(item)
    elif isinstance(value, str):
        if re.fullmatch(r"#?[a-z0-9_./:-]+", value):
            yield value
    elif isinstance(value, dict):
        if "tag" in value:
            yield from ("#" + key for key in keys(value["tag"]))
        else:
            for field in ("item", "id", "ingredient", "base", "items"):
                if field in value:
                    yield from keys(value[field])
                    break


def rows(mods):
    for jar in sorted(mods.glob("*.jar")):
        with zipfile.ZipFile(jar) as files:
            for name in sorted(files.namelist()):
                if not re.fullmatch(r"data/[^/]+/recipe/.+\.json", name):
                    continue
                try:
                    data = json.loads(files.read(name))
                except (ValueError, UnicodeError):
                    continue
                if not isinstance(data, dict) or not isinstance(data.get("type"), str):
                    continue
                kind = data["type"]
                if not re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", kind):
                    continue
                fields = [data.get(f) for f in ("ingredient", "ingredients", "input", "inputs",
                                                "base", "addition", "template")]
                if isinstance(data.get("key"), dict):
                    fields.extend(data["key"].values())
                inputs = list(keys(fields))
                outputs = list(keys([data.get(f) for f in ("result", "results", "output", "outputs")]))
                if inputs or outputs:
                    yield kind, ",".join(inputs), ",".join(outputs)


if __name__ == "__main__":
    for row in rows(Path(sys.argv[1])):
        print(*row, sep="\t")
