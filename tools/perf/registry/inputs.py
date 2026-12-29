"""Resolve only the pinned registry dependencies and the one client marker."""
import hashlib
import json
from email.parser import BytesParser
from pathlib import Path
import re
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
extra = """
aether alexs-caves-continued aquamirae bellsandwhistles burnt-dynamic-trees cgs complicated-bees
crabbers-delight cultural-delights deeperdarker delightful-creators dropthemeat dusty-decorations
enderman-overhaul expanded-delight farmers-delight farmers-spell fossils-and-archaeology-legacy
goety goetydelight handcrafted iceandfire-ce kaleidoscope-cookery legendary-monsters
lets-do-alpine-whispers lets-do-bakery-farmcharm-compat lets-do-beachparty lets-do-bloomingnature
lets-do-candlelight-farmcharm-compat lets-do-farm-charm lets-do-hearth-timber lets-do-lilis-pottery
lets-do-meadow lets-do-vinery lets-do-wildernature lets-do-wok-bowl mystical-agradditions
mystical-agriculture naturalist nuclear-science oceans-delight rustic-delight seed-delight spawn-mod
species the-twilight-forest the-undergarden trailtales-delight
""".split()
# Read target names from the marker. Each must exist in exactly one selected, verified file.
source = Path("mods/exile-core/src/main/java/com/cybersicilian/exile_core/mixin/compat/registry")
owners = set(re.findall(r'^\s*"([\w.$]+)"', (source / "RegistrySuppliersMixin.java").read_text(), re.M))
assert len(owners) == 92
found = set()
with (out / "inputs").open("w") as inputs, (out / "targets").open("w") as targets:
    for name in sorted(names) + extra:
        pin = tomllib.loads((root / "pack/mods" / (name + ".pw.toml")).read_text())
        jar = game / "mods" / pin["filename"]
        expected = pin["download"]
        with jar.open("rb") as f:
            if hashlib.file_digest(f, expected["hash-format"]).hexdigest() != expected["hash"]:
                raise ValueError("changed mod " + name)
        with ZipFile(jar) as z:
            [info] = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())["mods"]
            version = info["version"]
            if "$" in version:
                version = BytesParser().parsebytes(z.read("META-INF/MANIFEST.MF"))["Implementation-Version"]
            archive = set(z.namelist())
            entries = {owner for owner in owners if owner.replace(".", "/") + ".class" in archive}
            assert entries and entries.isdisjoint(found), name
            for owner in sorted(entries):
                print(owner.replace(".", "/"), info["modId"], version, sep="\t", file=targets)
            found.update(entries)
        print(jar, file=inputs)
assert found == owners, owners - found
