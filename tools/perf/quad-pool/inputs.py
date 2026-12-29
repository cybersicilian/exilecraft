"""Pin the real geometry provider, FerriteCore and the client's hook selection."""
import hashlib
import json
from pathlib import Path
import sys
import tomllib
import zipfile

root, game, out = map(Path, sys.argv[1:4])


def pinned(name):
    pin = tomllib.loads((root / "pack/mods" / (name + ".pw.toml")).read_text())
    jar = game / "mods" / pin["filename"]
    expected = pin["download"]
    if hashlib.new(expected["hash-format"], jar.read_bytes()).hexdigest() != expected["hash"]:
        raise ValueError("Changed pin for " + name)
    return jar


def subset(jar, file, hook, dest):
    with zipfile.ZipFile(jar) as source:
        config = json.loads(source.read(file + ".json"))
    assert hook in config["client"]
    selected = dict(package=config["package"], compatibilityLevel="JAVA_21", minVersion="0.8",
                    required=True, mixins=[hook])
    (out / (dest + ".json")).write_text(json.dumps(selected))


if not tomllib.loads((game / "config/ferritecore-mixin.toml").read_text())["bakedQuadDeduplication"]:
    raise ValueError("Replay requires FerriteCore quad sharing")
if "--generated" in sys.argv:
    pinned("every-compat")
models, ferrite = pinned("handcrafted"), pinned("ferrite-core")
(out / "models").write_text(str(models))
(out / "jar").write_text(str(ferrite))
subset(ferrite, "ferritecore.accessors.mixin", "BakedQuadAccess", "access")
subset(ferrite, "ferritecore.dedupbakedquad.mixin", "SimpleModelBuilderMixin", "builder")
subset(models, "handcrafted-common.mixins", "common.BlockElementMixin", "angles")
sodium, more = out / "sodium.jar", pinned("moreculling")
with zipfile.ZipFile(pinned("sodium")) as archive:
    [nested] = [s for s in archive.namelist() if s.endswith("-mod.jar") and "caffeinemc.sodium" in s]
    sodium.write_bytes(archive.read(nested))
subset(sodium, "sodium-neoforge.mixins", "core.model.quad.BakedQuadMixin", "sodium")
subset(more, "moreculling.mixins", "BakedQuad_cacheMixin", "more")
extra = [sodium, more]
if sys.argv[4] == "true":
    sift = pinned("mielons-the-sift")
    subset(sift, "the_sift.client.mixins", "SiftElementRotationMixin", "element")
    subset(sift, "the_sift.client.mixins", "SiftFaceRotationMixin", "rotation")
    extra.append(sift)
(out / "extra").write_text(":".join(map(str, extra)))
config = json.loads(Path("mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
hooks = ["neoforge.FaceBytesMixin", "ferritecore.QuadFacesMixin", "neoforge.FaceOrderMixin", "neoforge.ElementFacesMixin"]
for hook in hooks:
    assert config["client"].count(hook) == 1 and hook not in config["mixins"]
selected = {k: config[k] for k in ("required", "minVersion", "package", "plugin", "compatibilityLevel")}
selected["mixins"] = hooks
(out / "pool.json").write_text(json.dumps(selected))
