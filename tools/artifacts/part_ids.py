"""Shared heirloom part inventory for the art tools and dependency-free pack export."""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def library(root: Path = ROOT) -> dict[str, list[str]]:
    """library.txt's ids, by form, in order."""
    out: dict[str, list[str]] = {}
    for line in (root / "tools/artifacts/library.txt").read_text().splitlines():
        line = line.strip()
        if line and not line.startswith("#"):
            out.setdefault(line.split("/")[0], []).append(line)
    return out


def drawing_library(root: Path = ROOT) -> dict[str, list[str]]:
    """The regular recipe ids plus each culture's commissioned primary parts."""
    out = library(root)
    # Making takes the culture's material even if it is only a gem in the
    # generic table. Heirlooms.main adds that form's primary slot at runtime.
    # Keep these extra drawings out of the ordinary generator's roll table.
    people = root / "mods/exile-legends/src/main/resources/data/exile_legends/legends/realm/peoples"
    materials = set()
    for path in sorted(people.glob("*.json")):
        for tag in json.loads(path.read_text())["culture"]["materials"] or ["#c:ingots/iron"]:
            materials.add(tag.split(":")[-1].split("/")[-1].lower())
    for form in ("blade", "banner", "crown", "ring", "chalice"):
        ids = out[form]
        prefix = ids[0].rsplit("/", 1)[0]
        for material in sorted(materials):
            pid = f"{prefix}/{material}"
            if pid not in ids:
                ids.append(pid)
    return out
