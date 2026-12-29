"""Replay a dispersed sample of generated furniture with an explicit identity variant."""
import hashlib
import json
import re
from pathlib import Path
import sys

base = Path(sys.argv[1]) / "dynamic-resource-pack-cache/everycomp-dynamic_resources/assets/everycomp"
names = set()
for state in (base / "blockstates/hc").rglob("*.json"):
    for choice in json.loads(state.read_bytes()).get("variants", {}).values():
        if set(choice) == {"model"} and choice["model"].startswith("everycomp:block/hc/"):
            names.add(choice["model"])
sample = sorted(sorted(names, key=lambda name: hashlib.sha256(name.encode()).digest())[:4096])
rows = []
for name in sample:
    if not re.fullmatch(r"everycomp:block/hc/[a-z0-9_.-]+/[a-z0-9_.-]+", name) or ".." in name:
        raise ValueError("Unexpected furniture path")
    source = base / "models" / (name.removeprefix("everycomp:") + ".json")
    model = json.loads(source.read_bytes())
    if set(model) != {"parent", "textures"} or not model["parent"].startswith("handcrafted:block/"):
        if model.get("parent") != "minecraft:block/cube":
            raise ValueError("Unexpected furniture parent")
        continue
    rows.append(json.dumps(model, sort_keys=True, separators=(",", ":")) + "\n")
data = "".join(rows).encode()
digest = hashlib.sha256(data).hexdigest()
print("identity", len(names), "sample", len(rows), "sha256", digest)
if len(names) != 80561 or digest != "bd144e84600e369139ce3ca60f0584362c0c633541693873ca80cef148e21e44":
    raise ValueError("Changed generated furniture sample")
Path(sys.argv[2]).write_bytes(data)
