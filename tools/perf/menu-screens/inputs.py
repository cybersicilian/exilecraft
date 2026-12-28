"""Resolve only the pinned menu dependencies and the one client marker."""
import hashlib
import json
from pathlib import Path
import sys
import tomllib
from zipfile import ZipFile
from email.parser import BytesParser

source, root, game, out = map(Path, sys.argv[1:])
config = json.loads((source / "mods/exile-core/src/main/resources/exile_core.compat.mixins.json").read_text())
marker = "registry.MenuScreensMixin"
assert config["client"].count(marker) == 1 and marker not in config["mixins"]
selected = {k: config[k] for k in ("required", "minVersion", "package", "plugin", "compatibilityLevel")}
selected["mixins"] = [marker]
(out / "screens.json").write_text(json.dumps(selected))
owners = {
    "electrodynamics": ("electrodynamics/client/ElectrodynamicsClientRegister", 60),
    "celestech": ("com/crist/celestech/CelesTechClient", 32),
    "immersiveengineering": ("blusunrize/immersiveengineering/client/ClientProxy", 27),
    "nuclear-science": ("nuclearscience/client/NuclearScienceClientRegister", 21),
    "complicated-bees": ("com/accbdd/complicated_bees/ComplicatedBees$ClientModEvents", 17),
    "neovitae": ("com/breakinblocks/neovitae/client/event/ClientModEventHandler", 16),
    "re-avaritia": ("committee/nova/mods/avaritia/init/registry/ModMenus", 15),
    "vampirism": ("de/teamlapen/vampirism/client/core/ModScreens", 14),
    "draconic-evolution": ("com/brandon3055/draconicevolution/init/DEClient", 13),
    "minetorio": ("com/projectreddog/minetorio/client/ClientSetup$ModBus", 12),
    "superb-warfare": ("com/atsuishio/superbwarfare/init/ModScreens", 11),
    "iceandfire-ce": ("com/iafenvoy/iceandfire/registry/IafMenus", 7),
    "mystical-agriculture": ("com/blakebr0/mysticalagriculture/client/ModMenuScreens", 7),
    "goety": ("com/Polarice3/Goety/init/ClientInitEvents", 7),
    "storagedrawers": ("com/jaquadro/minecraft/storagedrawers/client/ClientModBusSubscriber", 6),
    "exposure": ("io/github/mortuusars/exposure/neoforge/event/NeoForgeClientEvents$ModBus", 6),
    "apotheosis": ("dev/shadowsoffire/apotheosis/client/AdventureModuleClient", 5),
    "cyberspace": ("cyberspace/init/CyberspaceModScreens", 5),
    "neotinkers": ("slimeknights/tconstruct/tables/TableClientEvents", 5),
    "aether": ("com/aetherteam/aether/inventory/menu/AetherMenuTypes", 5),
    "create-advanced-electricity-addon": ("de/nightstudio/light_bulb_addon_create_crafts_and__addions/client/ClientSetup", 5),
    "voltaic": ("voltaic/client/VoltaicClientRegister", 5),
    "ex-pattern-provider": ("com/glodblock/github/extendedae/client/ClientRegistryHandler", 4),
}
dependencies = {"ae2", "brandons-core", "codechicken-lib-1-8", "cucumber", "neomantle", "placebo", "accessories",
                "owo-lib", "architectury-api", "curios", "geckolib", "patchouli", "resourceful-lib", "create",
                "uranus", "jupiter", "guideme", "kotlin-for-forge", "createaddition"}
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
        with ZipFile(jar) as z:
            info = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())["mods"][0]
            version = info["version"]
            if "$" in version:
                version = BytesParser().parsebytes(z.read("META-INF/MANIFEST.MF"))["Implementation-Version"]
            cls, count = owners[name]
            z.getinfo(cls + ".class")
            if name == "iceandfire-ce":
                at = z.read("META-INF/accesstransformer.cfg").decode().splitlines()
                [rule] = [x for x in at if x.startswith("public-f net.minecraft.world.entity.LivingEntity getDimensions(")]
                (out / "access").write_text(rule.strip())
            print(cls, info["modId"], version, count, sep="\t", file=targets)
