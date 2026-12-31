"""Read the pack-pinned APIs without booting Minecraft. Takes paths to CC, Create and MineTorio jars."""
import hashlib
import json
from pathlib import Path
import sys
import tomllib
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/worldgen/tests"))
from check_wayworks_bindings import members


def check(slug, path, expected):
    pin = tomllib.loads((ROOT / f"pack/mods/{slug}.pw.toml").read_text())["download"]
    with open(path, "rb") as jar:
        assert hashlib.file_digest(jar, pin["hash-format"]).hexdigest() == pin["hash"], slug
    with ZipFile(path) as jar:
        for name, methods in expected.items():
            data = jar.read(name + ".class")
            available = {(m, d.strip()) for t, m, d in members(data) if t == "method"}
            for method, signature in methods.items():
                assert (method, signature) in available, (name, method, signature)
            if name.endswith("StationPeripheral"):
                assert b"camelCaseToSnakeCase" in data and b"snakeCaseToCamelCase" in data
    print(f"{slug}: pin and {sum(map(len, expected.values()))} method signatures match")


def main(cc, create, minetorio):
    check("cc-tweaked", cc, {
        "dan200/computercraft/api/lua/IComputerSystem": {"getLevel": "()ServerLevel", "getPosition": "()BlockPos"},
        "dan200/computercraft/api/lua/ILuaAPI": {"shutdown": "()V", "getNames": "()[String"},
    })
    check("create", create, {
        "com/simibubi/create/compat/computercraft/implementation/peripherals/StationPeripheral": {
            "isTrainPresent": "()Z", "getStationName": "()String", "getTrainName": "()String",
            "hasSchedule": "()Z", "getSchedule": "()CreateLuaTable", "setSchedule": "(IArguments )V",
        },
    })
    base = "com/projectreddog/minetorio/"
    check("minetorio", minetorio, {
        base + "logistics/RoboportBlockEntity": {
            "robotsHeld": "()[I", "takeRobot": "(Item )Z", "charging": "()I", "serverTick": "()V",
            "dispatchBuilders": "(ServerLevel List List )V", "dispatchModules": "(ServerLevel List List JI)I",
            "dispatchDismantlers": "(ServerLevel List List J)I", "inside": "(List BlockPos )Z",
            "count": "(ChestBlockEntity ItemStack )I", "chestsInRange": "(ServerLevel )List",
            "storage": "(List ItemStack BlockPos Z)ChestBlockEntity", "serve": "(ServerLevel RobotCarrier List I)I",
            "robotFrom": "(ServerLevel List Item )RoboportBlockEntity",
        },
        base + "logistics/LogisticNetworks": {"construction": "(RoboportBlockEntity )BoundingBox",
            "logistics": "(RoboportBlockEntity )BoundingBox", "within": "(BoundingBox BlockPos )Z",
            "chests": "(ServerLevel RoboportBlockEntity )List"},
        base + "logistics/LogisticRobotEntity": {"port": "()BlockPos", "personal": "()Z", "isLogistic": "()Z"},
        base + "logistics/RobotCarrier": {"entity": "()Entity"},
        base + "storage/ChestBlockEntity": {"request": "(I)ItemStack", "requestCount": "(I)I",
            "requestsUsed": "()I", "expected": "(I)I", "count": "(ItemStack )I"},
        base + "blueprint/GhostBlockEntity": {"item": "()Item", "wantsRobot": "(J)Z"},
        base + "blueprint/DeconstructionData": {"isMarked": "(BlockPos )Z", "marks": "()MarkSet",
            "upgradeItem": "(ServerLevel BlockPos )Item", "upgradeCount": "(ServerLevel BlockPos )I",
            "moduleMarks": "()LongSet", "moduleSwap": "(ServerLevel BlockPos )[Item", "wantsRobot": "(BlockPos J)Z"},
        base + "blueprint/MarkSet": {"near": "(IIII)LongArrayList"},
        base + "biter/StructureDamage": {"wantingRepair": "(ServerLevel )List"},
        base + "rail/RailData": {"ghostsInChunk": "(J)Set", "canPlace": "(ServerLevel RailPiece )Z",
            "wantsRobot": "(RailPiece J)Z"},
        base + "rail/RailPiece": {"at": "(D)Vec3", "length": "()D", "cost": "()I"},
        base + "train/TrainEntity": {"cars": "()List", "maxHealth": "(TrainEntity$CarType )F"},
        base + "vehicle/SpidertronRemoteItem": {"fromMap": "(ServerPlayer IIZ)V",
            "spidertron": "(ServerLevel ItemStack Player )SpidertronEntity"},
        base + "vehicle/SpidertronEntity": {"waypoints": "()List", "patrolling": "()Z", "isFollowing": "()Z"},
    })
    main_dir = ROOT / "mods/exile-compat/src/main"
    mixins = json.loads((main_dir / "resources/exile_compat.mixins.json").read_text())["mixins"]
    patch = (main_dir / "java/com/cybersicilian/exile/compat/CompatPatch.java").read_text()
    for name in ["FleetOrdersMixin", "SpidertronOrdersMixin"]:
        assert mixins.count("minetorio." + name) == 1 and f'"{name}"' in patch
    print("Both optional mixins registered")


if __name__ == "__main__":
    main(*sys.argv[1:])
