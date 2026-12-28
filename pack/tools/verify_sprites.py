"""Check the sprites the launcher will install, including when export.sh reuses old JARs."""
from __future__ import annotations

import argparse
import io
import json
from collections import defaultdict
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]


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

    for line in (root / "tools/artifacts/library.txt").read_text().splitlines():
        part = line.strip()
        if part and not part.startswith("#"):
            include("exile_legends", f"textures/artifact/{part}.png")

    for name in ("body_plates.json", "hud_figures.json", "textures/ledger/body/crustfolk.png",
                 "textures/gui/sprites/species/crustfolk/verb.png", "textures/gui/sprites/species/crustfolk/price.png"):
        include("exile_core", name)
    mapping = include("exile_tinkers", "tinkering/modifier_icons.json")
    assets = mapping.parent.parent
    for png in (assets / "textures/gui/modifiers").rglob("*.png"):
        include("exile_tinkers", png.relative_to(assets).as_posix())
    return dict(jars)


def verify(pack: ZipFile, expected: dict[str, dict[str, Path]]) -> int:
    """Resolve the same override order as launcher/delivery/publish.py:bundle."""
    count = 0
    entries = set(pack.namelist())
    for name, assets in expected.items():
        entry = f"client-overrides/mods/{name}"
        if entry not in entries:
            entry = f"overrides/mods/{name}"
        if entry not in entries:
            raise ValueError(f"Missing client mod {name}")
        with ZipFile(io.BytesIO(pack.read(entry))) as jar:
            resources = set(jar.namelist())
            for path, source in assets.items():
                if path not in resources or jar.read(path) != source.read_bytes():
                    raise ValueError(f"Missing or outdated sprite resource in {entry}: {path}. Rebuild {name}.")
                count += 1
    return count


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    args = parser.parse_args()
    with ZipFile(args.archive) as pack:
        print(f"Verified {verify(pack, required(ROOT))} sprite resources in the client JARs.")
