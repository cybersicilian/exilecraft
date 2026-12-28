"""Resolve only the 15 pinned registry dependencies and the one client marker."""
import hashlib
import json
from pathlib import Path
import sys
import tomllib
from zipfile import ZipFile

root, game, out = map(Path, sys.argv[1:])
config = json.loads((root / "mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
marker = "registry.RegistrySuppliersMixin"
assert config["client"].count(marker) == 1 and marker not in config["mixins"]
selected = {k: config[k] for k in ("required", "minVersion", "package", "plugin", "compatibilityLevel")}
selected["mixins"] = [marker]
(out / "registry.json").write_text(json.dumps(selected))
names = {"macaws-" + x for x in ("bridges", "doors", "furniture", "holidays", "lights-and-lamps",
         "fences-and-walls", "paths-and-pavings", "stairs", "windows", "roofs", "trapdoors")}
names.update("pams-harvestcraft-2-" + x for x in ("food-core", "food-extended", "trees", "crops"))
with (out / "inputs").open("w") as inputs, (out / "targets").open("w") as targets:
    for name in sorted(names):
        pin = tomllib.loads((root / "pack/mods" / (name + ".pw.toml")).read_text())
        jar = game / "mods" / pin["filename"]
        expected = pin["download"]
        if hashlib.new(expected["hash-format"], jar.read_bytes()).hexdigest() != expected["hash"]:
            raise ValueError("changed mod " + name)
        with ZipFile(jar) as z:
            info = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())["mods"][0]
            mod = info["modId"]
            if mod.startswith("mcw"):
                prefix, classes = "com/" + mod + "/kikoz/init/", ("BlockInit", "ItemInit")
            elif mod == "pamhc2trees":
                prefix, classes = "com/pam/" + mod + "/init/", ("BlockRegistration", "ItemRegistration")
            else:
                prefix = "com/pam/" + mod + "/setup/"
                classes = ("ItemRegistration",) if mod == "pamhc2crops" else ("Registration",)
            for suffix in classes:
                z.getinfo(prefix + suffix + ".class")
                print(prefix + suffix, mod, info["version"], sep="\t", file=targets)
        print(jar, file=inputs)
