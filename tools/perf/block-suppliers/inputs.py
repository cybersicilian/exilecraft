"""Resolve the pinned dependencies and client marker for one factory family."""
import hashlib
import json
from pathlib import Path
import sys
import tomllib
from zipfile import ZipFile
from email.parser import BytesParser

source, root, game, out = map(Path, sys.argv[1:5])
entities = sys.argv[5] == "entities"
pieces = sys.argv[5] == "pieces"
config = json.loads((source / "mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
marker = "registry." + ("Piece" if pieces else "Entity" if entities else "Block") + "SuppliersMixin"
assert config["client"].count(marker) == 1 and marker not in config["mixins"]
selected = {k: config[k] for k in ("required", "minVersion", "package", "plugin", "compatibilityLevel")}
selected["mixins"] = [marker]
(out / "blocks.json").write_text(json.dumps(selected))
owners = {
    "apotheosis": [("dev/shadowsoffire/apotheosis/Apoth$Tiles", 4)],
    "ex-pattern-provider": [("com/glodblock/github/extendedae/common/EAESingletons", 22)],
    "framedblocks": [("xfacthd/framedblocks/common/FBContent", 48)],
    "immersiveengineering": [("blusunrize/immersiveengineering/common/register/IEBlockEntities", 50)],
    "mystical-agriculture": [("com/blakebr0/mysticalagriculture/init/ModTileEntities", 12)],
    "neotinkers": [("slimeknights/tconstruct/smeltery/TinkerSmeltery", 16), ("slimeknights/tconstruct/tables/TinkerTables", 7)],
    "re-avaritia": [("committee/nova/mods/avaritia/init/registry/ModTileEntities", 6)],
    "ars-additions": [("com/github/jarva/arsadditions/setup/registry/AddonBlockRegistry", 5)],
    "ars-nouveau": [("com/hollingsworth/arsnouveau/setup/registry/BlockRegistry", 55)],
    "blueprint": [("com/teamabnormals/blueprint/core/registry/BlueprintBlockEntityTypes", 6)],
    "botania": [("vazkii/botania/common/block/block_entity/BotaniaBlockEntities", 101)],
    "cc-tweaked": [("dan200/computercraft/shared/ModRegistry$BlockEntities", 2)],
    "create-misc-and-things": [("net/mcreator/createatam/init/CreateThingsAndMiscModBlockEntities", 6)],
    "electrodynamics": [("electrodynamics/common/block/subtype/SubtypeMachine", 71)],
    "minetorio": [("com/projectreddog/minetorio/registry/ModBlockEntities", 35)],
    "neovitae": [("com/breakinblocks/neovitae/common/blockentity/NVTiles", 41)],
    "nuclear-science": [("nuclearscience/common/block/subtype/SubtypeNuclearMachine", 32)],
    "oritech": [("rearth/oritech/init/BlockEntitiesContent", 61)],
}
dependencies = {"ae2", "architectury-api", "cucumber", "curios", "geckolib", "glodium", "kotlin-for-forge", "neomantle", "placebo", "voltaic"}
if entities:
    owners = {
        "iceandfire-ce": [("com/iafenvoy/iceandfire/registry/IafEntities", 47)],
        "ars-nouveau": [("com/hollingsworth/arsnouveau/setup/registry/ModEntities", 47)],
        "botania": [("vazkii/botania/common/entity/BotaniaEntities", 18)],
        "create-misc-and-things": [("net/mcreator/createatam/init/CreateThingsAndMiscModEntities", 10)],
        "create-big-cannons": [("rbasamoyai/createbigcannons/index/CBCEntityTypes", 23)],
        "goety": [("com/Polarice3/Goety/common/entities/ModEntityType", 311)],
        "mielons-the-sift": [("mielon/thesift/entity/ModEntities", 20)],
        "tfmg-community-edition": [("com/drmangotea/tfmg/registry/TFMGEntityTypes", 8)],
    }
    dependencies = {"architectury-api", "create", "curios", "geckolib", "kotlin-for-forge", "rpl", "uranus"}
if pieces:
    owners = {
        "aether": [("com/aetherteam/aether/world/structurepiece/AetherStructurePieceTypes", 15)],
        "spawn-mod": [("com/ninni/spawn/registry/SpawnStructurePieceTypes", 6)],
        "the-twilight-forest": [("twilightforest/init/TFStructurePieceTypes", 174)],
    }
    dependencies = set()
archives = []
with (out / "inputs").open("w") as inputs, (out / "targets").open("w") as targets:
    for name in sorted(owners.keys() | dependencies):
        pin = tomllib.loads((root / "pack/mods" / (name + ".pw.toml")).read_text())
        jar = game / "mods" / pin["filename"]
        expected = pin["download"]
        with jar.open("rb") as stream:
            if hashlib.file_digest(stream, expected["hash-format"]).hexdigest() != expected["hash"]:
                raise ValueError("changed mod " + name)
        if name == "kotlin-for-forge":
            with ZipFile(jar) as z:
                jar = out / "kotlin.jar"
                jar.write_bytes(z.read("META-INF/jarjar/kotlin-stdlib-2.4.21.jar"))
        print(jar, file=inputs)
        if name not in owners:
            continue
        archives.append(str(jar))
        with ZipFile(jar) as z:
            info = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())["mods"][0]
            version = info["version"]
            if "$" in version:
                version = BytesParser().parsebytes(z.read("META-INF/MANIFEST.MF"))["Implementation-Version"]
            if name == "ars-nouveau":
                at = z.read("META-INF/accesstransformer.cfg").decode().splitlines()
                [rule] = [x for x in at if x.startswith("public-f net.minecraft.world.entity.Entity setRemoved(")]
                (out / "access").write_text(rule.partition("#")[0].strip())
            if name == "iceandfire-ce":
                at = z.read("META-INF/accesstransformer.cfg").decode().splitlines()
                [rule] = [x for x in at if x.startswith("public-f net.minecraft.world.entity.LivingEntity getDimensions(")]
                (out / "dimensions").write_text(rule.partition("#")[0].strip())
            for cls, count in owners[name]:
                z.getinfo(cls + ".class")
                print(cls, info["modId"], version, count, sep="\t", file=targets)
(out / "owners").write_text("\n".join(archives))
