#!/usr/bin/env python3
"""Compare workshop and market data in a local .mrpack with its intended source checkout.

Run before accepting a release cut. No server, extraction, Gradle or downloads.
This checks resource contents and class presence. Run the recipe replay and loaded
registry probes as well to exercise Java behaviour and generated compatibility.
"""
from __future__ import annotations

from collections import Counter
import hashlib
from io import BytesIO
import json
from pathlib import Path
import sys
from zipfile import BadZipFile, ZipFile

ROOT = Path(__file__).resolve().parents[2]
GLOBAL = "moonlight-global-datapacks/exile-progression/data"
CORE = "mods/exile_core.jar"
COMMONS = "mods/exile_commons.jar"
# A side override replaces a whole JAR, but only one file in a loose datapack.
GROUPS = {
    CORE: ("recipe/manufacturing", "recipe/joinery", "recipe/workshop",
           "tags/item/boat_fasteners.json", "tags/item/boat_paddles.json",
           "tags/item/fasteners.json", "tags/item/seals.json"),
    COMMONS: ("exile/economy", "exile/room_types.json", "tags/item/commodities"),
    "": ("exile_core/exile/recipe_rules/manufacturing.json", "exile_core/recipe/recycling",
         "exile_core/tags/item/board_hanging_signs.json", "tconstruct/recipe/smeltery/melting",
         "createdieselgenerators/recipe/crushing/wood_chip_hanging_signs.json",
         "delightfulcreators/recipe/deploying/cabbage_rolls.json",
         "delightfulcreators/recipe/sequenced_assembly/mushroom_rice.json",
         "farmersdelight/recipe/cutting/gravel.json", "rocketnautics/recipe/crushing/lunar_regolith.json",
         "rocketnautics/recipe/crushing/lunar_shattered_regolith.json"),
}
CLASSES = {
    CORE: ("crafting/rules", ("Assembly", "ConstructionRecipes", "DecorativeJoinery", "Fabrication",
                               "FittedRecipes", "GeneratedTimber", "Household", "Recovery",
                               "ShelterUpgrades", "WorkshopParts", "WorkshopRecipes")),
    COMMONS: ("economy", ("ShopLots", "TownWants", "TradePrices", "WorkshopCatalog")),
}

# One container maps entry names to JSON files. None denotes an expected class.
Inventory = dict[str, dict[str, Path | None]]


def inventory(root: Path) -> Inventory:
    result: Inventory = {}
    for jar, groups in GROUPS.items():
        entries = result[jar] = {}
        if jar:
            name = Path(jar).stem
            prefix = f"data/{name}"
            base = root / "mods" / name.replace("_", "-") / "src/main/resources" / prefix
            package, classes = CLASSES[jar]
            for cls in classes:
                entries[f"com/cybersicilian/{name}/{package}/{cls}.class"] = None
        else:
            prefix = GLOBAL
            base = root / "datapacks/exile-progression/data"
        for group in groups:
            path = base / group
            paths = [path] if path.is_file() else sorted(path.rglob("*.json"))
            if not paths:
                raise ValueError(f"No source files in {path}")
            for child in paths:
                entries[f"{prefix}/{child.relative_to(base).as_posix()}"] = child
    return result


def resolved(entries: Counter[str], path: str) -> set[str]:
    """Read shared resources once, and separately inspect either side that shadows one."""
    shared = f"overrides/{path}"
    return {side if side in entries else shared for side in (f"client-{shared}", f"server-{shared}")}


def compare(entry: str, archive: ZipFile, names: Counter[str], source: Path | None) -> str | None:
    if names[entry] != 1:
        return "duplicate" if names[entry] else "missing"
    raw = archive.read(entry)
    if source is None:
        return None if raw.startswith(b"\xca\xfe\xba\xbe") else "invalid class"
    expected = source.read_bytes()
    # Key order and whitespace do not affect JSON. Preserve array order and value types.
    try:
        if json.dumps(json.loads(raw), sort_keys=True) == json.dumps(json.loads(expected), sort_keys=True):
            return None
    except (UnicodeError, ValueError):
        return "invalid JSON"
    return "changed"


def differences(pack: ZipFile, required: Inventory) -> list[str]:
    names = Counter(pack.namelist())
    findings = []
    for jar, resources in required.items():
        if not jar:
            for path, source in resources.items():
                for entry in sorted(resolved(names, path)):
                    if reason := compare(entry, pack, names, source):
                        findings.append(f"{reason} {entry}")
            continue
        for entry in sorted(resolved(names, jar)):
            if names[entry] != 1:
                findings.append(("duplicate " if names[entry] else "missing ") + entry)
                continue
            with ZipFile(BytesIO(pack.read(entry))) as nested:
                jar_names = Counter(nested.namelist())
                for path, source in resources.items():
                    if reason := compare(path, nested, jar_names, source):
                        findings.append(f"{reason} {entry}!/{path}")
    return findings


def main(path: Path) -> int:
    required = inventory(ROOT)
    with path.open("rb") as stream, ZipFile(stream) as pack:
        version = json.loads(pack.read("modrinth.index.json"))["versionId"]
        problems = differences(pack, required)
        stream.seek(0)
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    count = sum(len(group) for group in required.values())
    print(f"{version} • {digest} • {count} source entries • {len(problems)} differences")
    for problem in problems:
        print(problem)
    return int(bool(problems))


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("Usage: python3 -B pack/tools/verify_manufacturing.py PATH.mrpack")
    try:
        raise SystemExit(main(Path(sys.argv[1])))
    except (OSError, ValueError, KeyError, BadZipFile) as error:
        raise SystemExit(f"Cannot verify manufacturing resources: {error}") from error
