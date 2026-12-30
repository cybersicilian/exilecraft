#!/usr/bin/env python3
"""Check player-visible currency copy, including boons, skills, dialogue and lore.

Internal IDs, tag paths and translation keys stay stable across saves.
Copper is a crafting material. Only flag monetary phrases.
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OLD = re.compile(r"\b(?:coins?|coinage|penn(?:y|ies)|coppers)\b|"
                 r"(?:%(?:\d+\$)?s|forty|40|extra|your|one) copper\b(?! (?:ingot|sheet|block|rod|wire|ore|nugget|coil|plate|casing))", re.I)
VISIBLE = {"name", "text", "how", "needs", "say", "title", "kit_text", "keepsake_text", "flaw_text"}


def copy(data, path="", flat=False):
    if isinstance(data, list):
        for i, value in enumerate(data):
            yield from copy(value, f"{path}[{i}]")
    elif isinstance(data, dict):
        for key, value in data.items():
            at = f"{path}.{key}"
            if isinstance(value, str) and (flat or key in VISIBLE):
                yield at, value
            elif not isinstance(value, str):
                yield from copy(value, at)


def coin_lines():
    out = {}
    for pattern, flat in [
        ("assets/*/lang/en_us.json", True),
        ("resourcepacks/*/assets/*/lang/en_us.json", True),
        ("assets/*/ponder/*.json", False),
        ("data/*/exile/emporium/prices.json", True),
        *((f"data/*/exile/{folder}/*.json", False)
          for folder in ("skills", "feats", "characters", "backgrounds")),
    ]:
        for file in ROOT.glob("mods/*/src/main/resources/" + pattern):
            for key, text in copy(json.loads(file.read_text(encoding="utf-8")), flat=flat):
                if OLD.search(text):
                    out[f"{file.relative_to(ROOT)}{key}"] = text
    return out


if __name__ == "__main__":
    wrong = coin_lines()
    for where, line in sorted(wrong.items()):
        print(f"{where}: {line}")
    print(f"{len(wrong)} obsolete currency references")
    raise SystemExit(int(bool(wrong)))
