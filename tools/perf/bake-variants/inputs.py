"""Read complete grids of property options from generated Every Compat blockstates."""
import hashlib
import json
import math
from pathlib import Path
import sys
import tomllib

root, game, out = map(Path, sys.argv[1:])
jars = []
for name in ("modernfix", "ferrite-core"):
    pin = tomllib.loads((root / "pack/mods" / (name + ".pw.toml")).read_text())
    jar = game / "mods" / pin["filename"]
    expected = pin["download"]
    with jar.open("rb") as stream:
        if hashlib.file_digest(stream, expected["hash-format"]).hexdigest() != expected["hash"]:
            raise ValueError("changed provider " + name)
    jars.append(str(jar))
(out / "jar").write_text(":".join(jars))
config = json.loads(Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
marker = "modernfix.BakeVariantsMixin"
assert config["client"].count(marker) == 1 and marker not in config["mixins"]
selected = {k: config[k] for k in ("required", "minVersion", "package", "plugin", "compatibilityLevel")}
selected["mixins"] = [marker]
(out / "variants.json").write_text(json.dumps(selected))
settings = tomllib.loads((game / "config/ferritecore-mixin.toml").read_text())
assert settings["modelResourceLocations"], "Review the FerriteCore variant pool control"
fc = dict(required=True, package="malte0811.ferritecore.mixin.mrl", mixins=["ModelResourceLocationMixin"],
          minVersion="0.8", compatibilityLevel="JAVA_21")
(out / "pool.json").write_text(json.dumps(fc))


def grid(variants):
    axes = {}
    for idx, variant in enumerate(variants):
        fields = variant.split(",")
        if not variant or any(field.count("=") != 1 for field in fields):
            return None
        pairs = dict(field.split("=") for field in fields)
        if len(fields) != len(pairs) or (idx and tuple(pairs) != tuple(axes)):
            return None
        for name, value in pairs.items():
            if not name or not value or any(c in name + value for c in "|\t\r\n"):
                return None
            axes.setdefault(name, {})[value] = None
    return axes if axes and math.prod(map(len, axes.values())) == len(variants) else None


folder = game / "dynamic-resource-pack-cache/everycomp-dynamic_resources/assets/everycomp/blockstates"
n = count = skipped = 0
with (out / "grids").open("w") as stream:
    for path in sorted(folder.rglob("*.json")):
        variants = json.loads(path.read_bytes()).get("variants", {})
        axes = grid(variants)
        if not axes:
            skipped += 1
            continue
        key = "everycomp:" + path.relative_to(folder).with_suffix("").as_posix()
        print(key, *(k + "=" + "|".join(v) for k, v in axes.items()), sep="\t", file=stream)
        count += 1
        n += len(variants)
if not 10000 <= n <= 1000000:
    raise ValueError("Check generated Every Compat inputs before sizing the isolated replay")
print("blocks", count, "variants", n, "skipped", skipped, flush=True)
