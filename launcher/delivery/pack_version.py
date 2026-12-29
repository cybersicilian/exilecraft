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
