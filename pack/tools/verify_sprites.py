"""Check the sprites the launcher will install, including when export.sh reuses old JARs."""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import sys
from collections import defaultdict
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/artifacts"))
from part_ids import drawing_library  # noqa: E402

# These sprites are assembled at runtime. A JAR can contain the PNGs but lack the
# renderer for transferred gear, animated stand-ins or the original relic.
RENDERERS = {
    "exile_core.jar": ("exile/rules/artifact/HeirloomStyle", "exile_core/artefact/HeirloomData"),
    "exile_legends.jar": ("exile_legends/heirloom/client/HeirloomRenderer",),
    "exile_tinkers.jar": ("exile_tinkers/forge/client/HeirloomInlay", "exile_tinkers/forge/client/MarkedModels",
                          "exile_tinkers/look/client/HeldAs"),
}


def required(root: Path) -> dict[str, dict[str, Path]]:
    """Map each mod JAR to its required resource names and their source files."""
    jars = defaultdict(dict)

    def include(ns: str, name: str) -> Path:
        resource = f"assets/{ns}/{name}"
        source = root / "mods" / ns.replace("_", "-") / "src/main/resources" / resource
        jars[f"{ns}.jar"][resource] = source
        return source

    sheets = json.loads((root / "tools/textures/item_drafts/sheets.json").read_text())
    for cell in sheets["standins_12"]["cells"]:
        for identifier in cell:
            ns, item = identifier.split(":")
            model = include(ns, f"models/{item}.json")
            if json.loads(model.read_text())["textures"]["layer0"] != identifier:
                raise ValueError(f"{model} no longer selects {identifier}")
            include(ns, f"textures/{item}.png")

    for ids in drawing_library(root).values():
        for part in ids:
            include("exile_legends", f"textures/artifact/{part}.png")
    include("exile_legends", "textures/item/heirloom.png")
    include("exile_legends", "models/item/heirloom.json")

    for name in ("body_plates.json", "hud_figures.json", "textures/ledger/body/crustfolk.png",
                 "textures/gui/sprites/species/crustfolk/verb.png", "textures/gui/sprites/species/crustfolk/price.png"):
        include("exile_core", name)
    mapping = include("exile_tinkers", "tinkering/modifier_icons.json")
    assets = mapping.parent.parent
    for folder in ("textures/gui/modifiers", "textures/item/artefact"):
        for png in (assets / folder).rglob("*.png"):
            include("exile_tinkers", png.relative_to(assets).as_posix())
    return dict(jars)


def advancement_resources(root: Path) -> dict[str, dict[str, Path]]:
    """The server supplies the tree, including icons, to the Ledger. Use the generated tab inventory."""
    jars = defaultdict(dict)
    index = root / "mods/exile-core/src/main/resources/assets/exile_core/progress/tabs.json"
    for row in json.loads(index.read_text()):
        ns, tab_root = row["root"].split(":")
        tab = tab_root.removesuffix("/root")
        resources = root / "mods" / ns.replace("_", "-") / "src/main/resources"
        tree = json.loads((resources / f"data/{ns}/exile/tabs/{tab}.json").read_text())
        for rid in [row["root"], *tree["nodes"]]:
            path = "data/" + rid.replace(":", "/advancement/") + ".json"
            jars[f"{ns}.jar"][path] = resources / path
    return dict(jars)


def verify(pack: ZipFile, expected: dict[str, dict[str, Path]], side: str = "client") -> int:
    """A side-specific JAR replaces the entire shared JAR for that side."""
    count = 0
    entries = set(pack.namelist())
    for name, assets in expected.items():
        entry = f"{side}-overrides/mods/{name}"
        if entry not in entries:
            entry = f"overrides/mods/{name}"
        if entry not in entries:
            raise ValueError(f"Missing {side} mod {name}")
        with ZipFile(io.BytesIO(pack.read(entry))) as jar:
            resources = set(jar.namelist())
            for renderer in RENDERERS.get(name, ()):
                if f"com/cybersicilian/{renderer}.class" not in resources:
                    raise ValueError(f"Missing heirloom renderer {renderer} in {entry}. Rebuild {name}.")
            for path, source in assets.items():
                if path not in resources or jar.read(path) != source.read_bytes():
                    raise ValueError(f"Missing or outdated sprite resource in {entry}: {path}. Rebuild {name}.")
                count += 1
    return count


# Nightly .7 (#3726), reviewed at bd6d26408d. Hash the sorted, LF-terminated
# resource names so even a same-size substitution in the recipe tables fails.
NIGHTLY_7 = "0.1.0-alpha.20261227.7"
REVIEWED_PATHS = "400a2c74dc858f19b88c56b08ebf8ed87af7ec0fc3706d794c2606ba3b92edc7"


def heirloom_count(version: str, assets: dict[str, Path]) -> int:
    layers = sorted(p for p in assets if p.startswith("assets/exile_legends/textures/artifact/"))
    if version == NIGHTLY_7:
        names = "".join(p + "\n" for p in layers).encode()
        if len(layers) != 543 or hashlib.sha256(names).hexdigest() != REVIEWED_PATHS:
            raise ValueError(f"{version} requires the 543 reviewed heirloom paths from bd6d26408d. "
                             f"Check the inventory ({len(layers)} paths) before release.")
    return len(layers)


def verify_archive(path: Path) -> str:
    expected = required(ROOT)
    with path.open("rb") as archive, ZipFile(archive) as pack:
        version = json.loads(pack.read("modrinth.index.json"))["versionId"]
        layers = heirloom_count(version, expected["exile_legends.jar"])
        total = verify(pack, expected)
        # Keep the historical .7 check independent of later advancement data.
        advancement_count = 0
        if version != NIGHTLY_7:
            trees = advancement_resources(ROOT)
            advancement_count = verify(pack, trees)
            verify(pack, trees, side="server")
        archive.seek(0)
        digest = hashlib.sha256()
        for chunk in iter(lambda: archive.read(1024 * 1024), b""):
            digest.update(chunk)
    trees_note = f"{advancement_count} advancements verified on both sides. " if advancement_count else ""
    return (f"{version} verified {layers}/{layers} heirloom sprites and {total} total client resources. "
            f"{trees_note}Archive SHA-256 {digest.hexdigest()}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    args = parser.parse_args()
    print(verify_archive(args.archive))
