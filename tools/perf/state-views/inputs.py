"""Replay the three installed StateHolder mixins and the optional client marker."""
import hashlib
import json
from pathlib import Path
import sys
import tomllib
from zipfile import ZipFile

root, game, out = map(Path, sys.argv[1:4])
pins = None
if len(sys.argv) > 4:
    sys.path.insert(0, str(root / "tools/perf/state-memory"))
    from stack import published
    pins = published(Path(sys.argv[4]), out)
jars = []
for name in ("accessories", "ferrite-core", "create", "modernfix", "moreculling", "terra-curio"):
    pin = tomllib.loads((root / "pack/mods" / (name + ".pw.toml")).read_text())
    jar = game / "mods" / pin["filename"]
    expected = pin["download"]
    if hashlib.new(expected["hash-format"], jar.read_bytes()).hexdigest() != expected["hash"]:
        raise ValueError("changed provider " + name)
    if pins and pins["mods/" + jar.name] != ("sha512", hashlib.sha512(jar.read_bytes()).hexdigest()):
        raise ValueError("provider missing from .8 " + name)
    jars.append(str(jar))
    if name == "terra-curio":
        nested = out / "confluence.jar"
        with ZipFile(jar) as archive:
            nested.write_bytes(archive.read("META-INF/jarjar/org.confluence.lib.confluence_magic_lib-0.0.1.jar"))
        jars.append(str(nested))
(out / "jars").write_text(":".join(jars))
settings = tomllib.loads((game / "config/ferritecore-mixin.toml").read_text())
for flag in ("compactFastMap", "replaceNeighborLookup", "populateNeighborTable", "replacePropertyMap"):
    if settings[flag] != (flag != "populateNeighborTable"):
        raise ValueError("review simulated FerriteCore setting " + flag)
for file, package, mixin in [
    ("a", "io.wispforest.accessories.mixin", "StateHolderAccessor"),
    ("b", "malte0811.ferritecore.mixin.fastmap", "FastMapStateHolderMixin"),
    ("c", "com.simibubi.create.foundation.mixin", "accessor.StateHolderAccessor"),
    ("modern", "org.embeddedt.modernfix.common.mixin", "perf.dynamic_resources.BlockModelShaperMixin"),
    ("magic", "org.confluence.lib.mixin", "client.BlockModelShaperMixin"),
    ("culling", "ca.fxco.moreculling.mixin", "accessors.BlockModelShaperAccessor"),
]:
    config = dict(required=True, package=package, mixins=[mixin], minVersion="0.8", compatibilityLevel="JAVA_21")
    if file == "b":
        config["plugin"] = "Wire"
    (out / (file + ".json")).write_text(json.dumps(config))
config = json.loads(Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
markers = ["ferritecore.PropertyLayoutMixin", "ferritecore.StateViewsMixin", "ferritecore.ViewFactoryMixin"]
for marker in markers:
    assert config["client"].count(marker) == 1 and marker not in config["mixins"]
selected = {k: config[k] for k in ("required", "minVersion", "package", "plugin", "compatibilityLevel")}
selected["mixins"] = markers
(out / "views.json").write_text(json.dumps(selected))
