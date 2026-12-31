"""Version shared by local release feeds and private channel manifests."""
from hashlib import sha256
from io import BytesIO
import re
from zipfile import BadZipFile, ZipFile


def pack_version(index):
    version = index.get("versionId", "")
    if not isinstance(version, str) or len(version) > 64 or not re.fullmatch(
            r"[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?", version):
        raise ValueError("Set a numeric pack versionId, for example 0.1.0-alpha.1")
    return version


NIGHTLY_9 = "0.1.0-alpha.20261227.9"
NIGHTLY_10 = re.compile(r"0\.1\.0-alpha\.[0-9]{8}\.10")
# Pin the two reviewed shader sources from 67b055d77c, independent of ZIP compression.
LANTERN_9 = {
    "shaders/lib/pbr.glsl": "55fa5faf2d583e641658e3ca3df2697d096cb113216e6fb3ab323fb02165a5cd",
    "shaders/program/gbuffers_lit.glsl": "def5e69578ebe3bd8c229ac0013546256dc90082726f4f394a0b6d51fedad0c6",
}


def archive_version(index, archive):
    """Check the actual client defaults, including archives assembled from an earlier Nightly."""
    version = pack_version(index)
    if version != NIGHTLY_9:
        return version

    entries = set(archive.namelist())

    def client_file(path):
        for prefix in ("client-overrides/", "overrides/"):
            if prefix + path in entries:
                return archive.read(prefix + path)
        return None

    def check_iris(data):
        options = dict(line.split("=", 1) for line in data.decode().splitlines() if "=" in line)
        if options.get("shaderPack") != "ExileLantern.zip" or options.get("enableShaders") != "true":
            raise ValueError("Nightly .9 must default to ExileLantern.zip (#3783)")

    check_iris(client_file("config/defaultoptions/extra/config/iris.properties") or b"")
    direct = client_file("config/iris.properties")
    if direct is not None:
        check_iris(direct)
    try:
        with ZipFile(BytesIO(client_file("shaderpacks/ExileLantern.zip") or b"")) as shader:
            for name, expected in LANTERN_9.items():
                if sha256(shader.read(name)).hexdigest() != expected:
                    raise ValueError(f"Nightly .9 needs the #3783 fix in ExileLantern.zip: {name}")
    except (BadZipFile, KeyError) as error:
        raise ValueError("Missing or incomplete default ExileLantern.zip for Nightly .9 (#3783)") from error
    return version


# .9 can be assembled from .8 with an older shared JAR or a whole-JAR side override.
# Check the Java 21 call sites from eb7a9d2c82, allowing unrelated changes in Exile Core.
_HAND_LOOKUP = b"(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/CraftingInput;)Ljava/util/Optional;"
_LAZY_LINES = b"HandGrid$Host;Ljava/util/function/Function;)Ljava/util/List;"
_DRAG = (b"getQuickcraftHeader", b"batch", b"(Ljava/lang/Runnable;)V")
_INVENTORY_9 = {
    "inventory/HandGrid": (b"pendingResult", b"batchDepth", _HAND_LOOKUP),
    "inventory/HandGrid$1": (b"batch", b"(Ljava/lang/Runnable;)V"),
    "inventory/ExileInventoryMenu": _DRAG,
    "compat/pack/PackInventoryMenu": _DRAG,
    "crafting/StationAssignments": (_HAND_LOOKUP,),
    "mixin/QuickMovePurseMixin": (b"world/SimpleContainer", b"inventory/ChestMenu", b"getContainer", b"EMPTY"),
    # isLocked(player, slot) checks Inventory.isOpen(slot, 0) before looking up perks.
    "storage/InventoryLock": (b"isOpen", b"\x1b\x03\xb8"),  # iload_1, iconst_0, invokestatic
}
_INVENTORY_CLIENT_9 = {
    "inventory/client/InventoryControls": (_LAZY_LINES,),
    "inventory/client/ExileInventoryScreen": (_LAZY_LINES,),
    "compat/pack/client/PackInventoryScreen": (_LAZY_LINES,),
}


def verify_inventory(version, archive):
    if version != NIGHTLY_9:
        return
    entries = archive.namelist()
    checked = set()
    for side in ("client", "server"):
        path = f"{side}-overrides/mods/exile_core.jar"
        if path not in entries:
            path = "overrides/mods/exile_core.jar"
        if path in checked:
            continue  # the client already checked the shared code
        error = f"Nightly .9 requires inventory fixes #3787 in {path}. Rebuild Exile Core from eb7a9d2c82 or later"
        if entries.count(path) != 1 or archive.getinfo(path).file_size > 95 * 1024 * 1024:
            raise ValueError(error)
        required = _INVENTORY_9 | _INVENTORY_CLIENT_9 if side == "client" else _INVENTORY_9
        try:
            with ZipFile(BytesIO(archive.read(path))) as jar:
                for name, markers in required.items():
                    data = jar.read(f"com/cybersicilian/exile_core/{name}.class")
                    if not data.startswith(b"\xca\xfe\xba\xbe") or not all(m in data for m in markers):
                        raise ValueError(f"{error}: outdated {name}")
        except (BadZipFile, KeyError) as exc:
            raise ValueError(f"{error}: {exc}") from exc
        checked.add(path)


def verify_compact(archive):
    """The launcher falls back to Standard (8 GiB) when the effective Core lacks Compact."""
    entries = archive.namelist()
    path = "client-overrides/mods/exile_core.jar"
    if path not in entries:
        path = "overrides/mods/exile_core.jar"
    error = f"Nightly .10 requires a Compact-capable client for 4 GiB in {path}"
    if entries.count(path) != 1 or archive.getinfo(path).file_size > 95 * 1024 * 1024:
        raise ValueError(error)
    try:
        with ZipFile(BytesIO(archive.read(path))) as jar:
            names = jar.namelist()
            for marker in ("compact-v1", "optimizations-v1", "client-features-v1"):
                if names.count("META-INF/exilecraft/" + marker) != 1:
                    raise ValueError(f"{error} ({marker})")
    except BadZipFile as exc:
        raise ValueError(error) from exc


def release_version(index, archive):
    """Only completed packs have mod layers. packwiz stages the version label before adding them."""
    version = archive_version(index, archive)
    verify_inventory(version, archive)
    if NIGHTLY_10.fullmatch(version):
        verify_compact(archive)
    return version


def stage_label(source, game):
    """Give direct imports the same one-line label as launcher installs."""
    if source.suffix == ".mrpack":
        import json
        with ZipFile(source) as archive:
            version = archive_version(json.loads(archive.read("modrinth.index.json")), archive)
    else:
        import tomllib
        version = pack_version({"versionId": tomllib.loads(source.read_text(encoding="utf-8"))["version"]})
    label = game / "config/exile_core/pack_version.txt"
    label.parent.mkdir(parents=True, exist_ok=True)
    label.write_text(f"Exilecraft {version}", encoding="utf-8")


if __name__ == "__main__":
    import sys
    from pathlib import Path
    stage_label(Path(sys.argv[1]), Path(sys.argv[2]))
