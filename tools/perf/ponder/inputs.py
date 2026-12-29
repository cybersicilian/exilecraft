"""Resolve the pinned dependencies and client marker for the Ponder callbacks."""
import hashlib
import json
from pathlib import Path
import sys
import tomllib
from zipfile import ZipFile

source, root, game, out = map(Path, sys.argv[1:5])
sys.path.insert(0, str(root / "tools/perf/state-memory"))
from stack import published

pins = published(Path(sys.argv[5]), out)
config = json.loads((source / "mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
marker = "registry.SceneSuppliersMixin"
assert config["client"].count(marker) == 1 and marker not in config["mixins"]
selected = {k: config[k] for k in ("required", "minVersion", "package", "plugin", "compatibilityLevel")}
selected["mixins"] = [marker]
(out / "scenes.json").write_text(json.dumps(selected))
owners = {
    "create-dragons-plus": [("plus/dragons/createdragonsplus/client/ponder/CDPPonderScenes", 6)],
    "numismatics": [("dev/ithundxr/createnumismatics/registry/NumismaticsPonderScenes", 11)],
    "create": [("com/simibubi/create/infrastructure/ponder/AllCreatePonderScenes", 179)],
    "create-enchantment-industry": [("plus/dragons/createenchantmentindustry/client/ponder/CEIPonderScenes", 17), ("plus/dragons/createenchantmentindustry/integration/apothic_enchanting/client/ponder/CEIAPonderScenes", 5)],
    "create-integrated-farming": [("plus/dragons/createintegratedfarming/client/ponder/CIFPonderScenes", 8)],
    "create-advanced-electricity-addon": [("de/nightstudio/light_bulb_addon_create_crafts_and__addions/client/ponder/ModPonderPlugin", 10)],
    "hypertube": [("com/pedrorok/hypertube/ponder/HypertubesPonderScenes", 5)],
    "create-mobile-packages": [("de/theidler/create_mobile_packages/index/ponder/CMPPonderScenes", 6)],
    "create-train-parts": [("com/tiestoettoet/create_train_parts/infrastructure/ponder/AllCreateTrainPartsPonderScenes", 11)],
    "createaddition": [("com/mrh0/createaddition/index/CAPonders", 17)],
    "create-big-cannons": [("rbasamoyai/createbigcannons/ponder/CBCPonderScenes", 37)],
    "create-diesel-generators": [("com/jesz/createdieselgenerators/ponder/CDGPonderPlugin", 10)],
    "create-propulsion-simulated": [("dev/propulsionteam/propulsionsimulated/ponder/DeltaPonderPlugin", 22)],
    "kaleidoscope-cookery": [("com/github/ysbbbbbb/kaleidoscopecookery/compat/ponder/init/KitchenBlockPonderScreen", 8)],
    "petrolpark": [("petrolpark/mc/library/compat/create/core/client/ponder/PetrolparkCreatePonderScenes", 14)],
    "petrols-parts": [("petrolpark/mc/petrolsparts/core/ponder/PetrolsPartsPonderPlugin", 22)],
    "create-steam-n-rails-1.21.1": [("com/railwayteam/railways/ponder/CRPonderIndex", 7)],
}

with (out / "inputs").open("w") as inputs, (out / "targets").open("w") as targets:
    for name in sorted(owners.keys() | {"superb-warfare", "create-aeronautics"}):
        pin = tomllib.loads((root / "pack/mods" / (name + ".pw.toml")).read_text())
        key = "mods/" + pin["filename"]
        jar = game / key
        algorithm, expected = pins[key]
        with jar.open("rb") as stream:
            if hashlib.file_digest(stream, algorithm).hexdigest() != expected:
                raise ValueError("changed .8 mod " + name)
        with ZipFile(jar) as z:
            if name == "create-aeronautics":
                nested = out / "simulated.jar"
                nested.write_bytes(z.read("META-INF/jarjar/dev.simulated_team.simulated.simulated-neoforge-1.21.1-1.3.3.jar"))
                print(nested, file=inputs)
                continue
            if name == "superb-warfare":
                runtime = out / "ponder.jar"
                runtime.write_bytes(z.read("META-INF/jarjar/ponder-neoforge-1.0.87+mc1.21.1.jar"))
                print(runtime, file=inputs)
                continue
            print(jar, file=inputs)
            mod = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())["mods"][0]
            for cls, count in owners[name]:
                z.getinfo(cls + ".class")
                print(cls, mod["modId"], mod["version"], count, sep="\t", file=targets)
