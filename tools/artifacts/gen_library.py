#!/usr/bin/env python3
"""Generate and verify tools/artifacts/library.txt from the pack's artifact materials data (#1425, #3288).

Matches ArtLibrary.required(ArtifactMaterials.all()) in exact form/part/material/motif/wear order, and verifies every
material in data/exile_legends/legends/artifacts/materials.json has drawing words and valid palette ramps in
tools/artifacts/materials.json (checked against tools/textures/palette.json).

Usage:
  python3 tools/artifacts/gen_library.py --write   # regenerate tools/artifacts/library.txt
  python3 tools/artifacts/gen_library.py --check   # exit 1 if library.txt or materials.json is out of step
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
PACK_MATERIALS = ROOT / "mods/exile-legends/src/main/resources/data/exile_legends/legends/artifacts/materials.json"
ART_MATERIALS = HERE / "materials.json"
PALETTE = ROOT / "tools/textures/palette.json"
LIBRARY = HERE / "library.txt"

# Must stay in exact declaration order of ArtifactForm.java, ArtRecipe.java, ArtLibrary.java
FORMS: list[tuple[str, list[str], bool]] = [
    ("blade", ["head", "binding", "handle"], True),
    ("axe", ["head", "binding", "handle"], False),
    ("helm", ["plate", "binding"], True),
    ("ring", ["setting"], True),
    ("amulet", ["setting", "binding"], True),
    ("crown", ["setting"], True),
    ("chalice", ["setting"], True),
    ("idol", ["plate"], True),
    ("banner", ["cloth", "handle"], False),
    ("book", ["cloth", "setting"], False),
    ("instrument", ["frame", "setting"], False),
]
MOTIFS = ["house_mark", "battle", "knot", "chain", "star"]
ENGRAVING_VARIANTS = 4
WEARS = ["worn", "battered", "tarnished"]
VALID_FAMILIES = {"all", "arms", "armour", "accessory", "regalia"}
VALID_PARTS = {"head", "binding", "handle", "plate", "setting", "cloth", "frame", "gem"}
FORM_VERBS = {"cut", "fell", "ward", "bind", "keep", "command", "purify", "hallow", "steady", "recall", "rally"}


def validate(materials: list[dict], art_mats: dict, palette_ramps: set[str]) -> list[str]:
    errors: list[str] = []
    seen_ids: set[str] = set()
    seen_traits: set[str] = set()
    for m in materials:
        mid = m.get("id", "")
        if not mid:
            errors.append("material entry missing id")
            continue
        if mid in seen_ids:
            errors.append(f"duplicate material id: {mid}")
        seen_ids.add(mid)
        trait = m.get("trait", "")
        if not trait:
            errors.append(f"{mid}: missing trait")
        elif trait in seen_traits:
            errors.append(f"{mid}: duplicate trait '{trait}'")
        elif trait in FORM_VERBS:
            errors.append(f"{mid}: trait '{trait}' collides with form verb")
        seen_traits.add(trait)
        uses = m.get("uses")
        if not isinstance(uses, dict) or not uses:
            errors.append(f"{mid}: missing uses map")
        else:
            for k in uses:
                if k not in VALID_FAMILIES:
                    errors.append(f"{mid}: unknown family '{k}'")
        parts = m.get("parts")
        if not isinstance(parts, list) or not parts:
            errors.append(f"{mid}: missing parts list")
        else:
            for p in parts:
                if p not in VALID_PARTS:
                    errors.append(f"{mid}: unknown part '{p}'")
        if mid not in art_mats:
            errors.append(f"{mid}: missing drawing entry in tools/artifacts/materials.json")
        else:
            entry = art_mats[mid]
            if not entry.get("words"):
                errors.append(f"{mid}: missing words in tools/artifacts/materials.json")
            ramps = entry.get("ramps") or []
            if not ramps:
                errors.append(f"{mid}: missing ramps in tools/artifacts/materials.json")
            for r in ramps:
                if r not in palette_ramps:
                    errors.append(f"{mid}: unknown palette ramp '{r}' (not in tools/textures/palette.json)")
    return errors


def render_library(materials: list[dict]) -> str:
    lines = [
        "# The artifact parts library (#1425, #3288): every part a recipe can name with the pack material table.",
        "# Generated from ArtLibrary.required / tools/artifacts/gen_library.py; ArtSpriteTest checks it. One id per line, by form.",
    ]
    for form_id, base_parts, takes_gem in FORMS:
        lines.append("")
        parts = list(base_parts) + (["gem"] if takes_gem else [])
        for part in parts:
            for m in materials:
                if part in m["parts"]:
                    lines.append(f"{form_id}/{part}/{m['id']}")
        for motif in MOTIFS:
            for v in range(ENGRAVING_VARIANTS):
                lines.append(f"{form_id}/engraving/{motif}_{v}")
        for wear in WEARS:
            lines.append(f"{form_id}/wear/{wear}")
    return "\n".join(lines) + "\n"


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--write", action="store_true", help="Write tools/artifacts/library.txt")
    ap.add_argument("--check", action="store_true", help="Verify materials.json and library.txt are in sync")
    args = ap.parse_args()
    if not args.write and not args.check:
        args.check = True

    pack = json.loads(PACK_MATERIALS.read_text())
    materials = pack["materials"]
    art_mats = json.loads(ART_MATERIALS.read_text())
    pal_raw = json.loads(PALETTE.read_text())
    palette_ramps = set((pal_raw.get("ramps") or pal_raw).keys())

    errors = validate(materials, art_mats, palette_ramps)
    if errors:
        for e in errors:
            print(f"ERROR: {e}", file=sys.stderr)
        return 1

    rendered = render_library(materials)
    if args.write:
        LIBRARY.write_text(rendered)
        ids = [l for l in rendered.splitlines() if l and not l.startswith("#")]
        print(f"Wrote {LIBRARY.relative_to(ROOT)}: {len(materials)} materials, {len(ids)} library ids")
        return 0

    current = LIBRARY.read_text() if LIBRARY.exists() else ""
    want_ids = [l.strip() for l in rendered.splitlines() if l.strip() and not l.strip().startswith("#")]
    got_ids = [l.strip() for l in current.splitlines() if l.strip() and not l.strip().startswith("#")]
    if want_ids != got_ids:
        print(f"ERROR: {LIBRARY.relative_to(ROOT)} is out of sync ({len(got_ids)} ids vs {len(want_ids)} expected); run python3 tools/artifacts/gen_library.py --write", file=sys.stderr)
        return 1
    print(f"OK: artifact materials ({len(materials)} materials, {len(want_ids)} library ids, all ramps valid)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
