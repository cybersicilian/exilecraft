"""Version shared by local release feeds and private channel manifests."""
import re


def pack_version(index):
    version = index.get("versionId", "")
    if not isinstance(version, str) or len(version) > 64 or not re.fullmatch(
            r"[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?", version):
        raise ValueError("Set a numeric pack versionId, for example 0.1.0-alpha.1")
    return version


def stage_label(source, game):
    """Give direct imports the same one-line label as launcher installs."""
    if source.suffix == ".mrpack":
        import json
        from zipfile import ZipFile
        with ZipFile(source) as archive:
            version = pack_version(json.loads(archive.read("modrinth.index.json")))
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
