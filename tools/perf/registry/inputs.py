"""Resolve only the pinned registry dependencies and the one client marker."""
import hashlib
import json
from email.parser import BytesParser
from pathlib import Path
import re
import sys
import tomllib
from zipfile import ZipFile

root, game, out = map(Path, sys.argv[1:4])
nightly = sys.argv[4] if len(sys.argv) > 4 else ""
pins = {}
# Use the published package only as a read-only input. Keep all three omitted
# archives in the full control, and never put them on the Nightly classpath.
omitted = {"burnt-dynamic-trees", "cgs", "nuclear-science"}
if nightly:
    directory = Path(nightly)
    manifest = (directory / "manifest.json").read_bytes()
    if hashlib.sha256(manifest).hexdigest() != "69531844ea992b77a791329cb9f1b63aa7f716d536911a738040f20cad726aaa":
        raise ValueError("Expected the published Nightly .8 client manifest")
    data = json.loads(manifest)
    pins = {x["path"]: ("sha512", x["hashes"]["sha512"]) for x in data["files"]}
    pins.update({path: ("sha256", sha) for path, sha, _ in data["overrides"]})
    with ZipFile(directory / "Nightly.mrpack") as pack:
        core = pack.read("overrides/mods/exile_core.jar")
    if pins["mods/exile_core.jar"] != ("sha256", hashlib.sha256(core).hexdigest()):
        raise ValueError("Changed .8 core")
    (out / "nightly.jar").write_bytes(core)
config = json.loads((root / "mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
marker = "registry.RegistrySuppliersMixin"
assert config["client"].count(marker) == 1 and marker not in config["mixins"]
selected = {k: config[k] for k in ("required", "minVersion", "package", "plugin", "compatibilityLevel")}
if nightly:
    with ZipFile(out / "nightly.jar") as jar:
        packaged = json.loads(jar.read("exile_core.compat.mixins.json"))
    if any(packaged[key] != value for key, value in selected.items()) or (
        packaged["client"].count(marker) != 1 or marker in packaged["mixins"]
    ):
        raise ValueError("Different packaged registry plugin or marker")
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
alexs-mobs-continued ars-nouveau celestech create-advanced-electricity-addon
create-cafe draconic-evolution irons-spells-n-spellbooks mowzies-mobs
neovitae particular-reforged re-avaritia sophisticated-core
""".split()
# Read target names from the marker. Each must exist in exactly one selected, verified file.
source = Path("mods/exile-core/src/main/java/com/cybersicilian/exile_core/mixin/compat/registry")
owners = set(re.findall(r'^\s*"([\w.$]+)"', (source / "RegistrySuppliersMixin.java").read_text(), re.M))
assert len(owners) == 144
found = set()
missing = set()
assert len(names | set(extra)) == len(names) + len(extra) == 75
with (out / "inputs").open("w") as inputs, (out / "targets").open("w") as targets:
    for name in sorted(names) + extra:
        pin = tomllib.loads((root / "pack/mods" / (name + ".pw.toml")).read_text())
        jar = game / "mods" / pin["filename"]
        if nightly and name in omitted:
            assert "mods/" + jar.name not in pins
            missing.add(name)
            continue
        expected = pin["download"]
        with jar.open("rb") as f:
            if hashlib.file_digest(f, expected["hash-format"]).hexdigest() != expected["hash"]:
                raise ValueError("changed mod " + name)
        if nightly:
            key = "mods/" + jar.name
            algorithm, digest = pins[key]
            with jar.open("rb") as f:
                if hashlib.file_digest(f, algorithm).hexdigest() != digest:
                    raise ValueError("Archive differs from .8 " + name)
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
expected = set()
if nightly:
    assert missing == omitted
    expected = {"net.pixelbank.burnt_dt.block.ModBlocks", "nuclearscience.registers.NuclearScienceItems",
                "com.nukateam.cgs.common.faundation.registry.items.CgsAttachments"}
assert owners - found == expected, owners - found
print("Verified", len(names) + len(extra) - len(missing), "registry archives and", len(found), "owners")
