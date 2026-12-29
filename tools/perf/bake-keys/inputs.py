"""Verify the private client pin and supply the previous run's key count and generated variants."""
import hashlib
import json
from pathlib import Path
import sys
import tomllib
import zipfile

root, game, out = map(Path, sys.argv[1:4])
pin = tomllib.loads((root / "pack/mods/modernfix.pw.toml").read_text())
jar = game / "mods" / pin["filename"]
expected = pin["download"]
if hashlib.new(expected["hash-format"], jar.read_bytes()).hexdigest() != expected["hash"]:
    raise ValueError("ModernFix pin mismatch")
(out / "jar").write_text(str(jar))
config = json.loads(Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
marker = "modernfix.BakeKeysMixin"
assert config["client"].count(marker) == 1 and marker not in config["mixins"]
selected = {k: config[k] for k in ("required", "minVersion", "package", "plugin", "compatibilityLevel")}
selected["mixins"] = [marker]
(out / "keys.json").write_text(json.dumps(selected))
rows = (game / "logs/exile-blockstates.tsv").read_text().splitlines()
assert rows[0] == "namespace\tblocks\tstates\titems"
counts = [row.split("\t") for row in rows if row.count("\t") == 3][1:]
states, items = (sum(int(row[i]) for row in counts) for i in (2, 3))
if not 4096 <= states + items <= 2_800_000:
    raise ValueError("Check census scale before sizing the isolated replay heap")
(out / "count").write_text(str(states + items))
folder = game / "dynamic-resource-pack-cache/everycomp-dynamic_resources/assets/everycomp/blockstates"
n = 0
with (out / "variants").open("w") as stream:
    for path in sorted((folder / "hc").rglob("*.json")):
        key = "everycomp:" + path.relative_to(folder).with_suffix("").as_posix()
        for variant in json.loads(path.read_bytes()).get("variants", {}):
            print(key, variant, sep="\t", file=stream)
            n += 1
if not 0 < n <= states:
    raise ValueError("Check generated Handcrafted blockstates")
print("census states", states, "items", items, "generated variants", n, flush=True)

# Optional second, all-generated sample. Keep its provenance separate from census scaling.
if len(sys.argv) > 4:
    light = Path(sys.argv[4])
    other = light / "mods" / jar.name
    if other.read_bytes() != jar.read_bytes():
        raise ValueError("Second ModernFix pin mismatch")
    source = light / folder.relative_to(game)
    n = 0
    with (out / "generated").open("w") as stream:
        for path in sorted(source.rglob("*.json")):
            key = "everycomp:" + path.relative_to(source).with_suffix("").as_posix()
            for variant in json.loads(path.read_bytes()).get("variants", {}):
                print(key, variant, sep="\t", file=stream)
                n += 1
    if not 4096 <= n <= 1_000_000:
        raise ValueError("Review generated-only sample and replay heap")
    (out / "generatedCount").write_text(str(n))
    print("second sample, generated only", n, flush=True)

    with zipfile.ZipFile(light / "mods/exile_core.jar") as archive:
        for suffix, digest in (
            ("", "4e50815034eb1555f5f01c44b7e8fcc9330b96859ce6f82259b2a528866b470c"),
            ("$1", "458148cb1449d9a1fd977b312c0f714a89a639ea540ddf7097e72b767bd8d734"),
        ):
            path = "com/cybersicilian/exile_core/client/perf/AppendOnlySet" + suffix + ".class"
            data = archive.read(path)
            if hashlib.sha256(data).hexdigest() != digest:
                raise ValueError("Review previous index class from the .8 Light pilot")
            (out / ("previous" + suffix + ".class")).write_bytes(data)
