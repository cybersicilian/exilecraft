#!/usr/bin/env python3
"""Check player-visible currency copy, including boons, skills, dialogue and lore.

Internal IDs, tag paths and translation keys stay stable across saves.
Copper is a crafting material. Only flag monetary phrases.
"""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
# Item counts, alloy ratios and parts (including Copper Casings) also use numbers.
# Require a payment context for ambiguous quantities such as "3 copper for bronze".
MATERIAL = r"(?! (?:ingot|sheet|block|rod|wire|ore|nugget|coil|plate|casing|spring|foil|gear|pipe|grate|stair|spool|bar|lantern|hood))"
PRICE = re.compile(
    r"\b(?:coppers|copper well spent|copper per piece|copper prices?)\b"
    r"|\b(?:prices? (?:(?:are|its owner sets) )?in|earns?|pays?) copper\b" + MATERIAL +
    r"|(?:%(?:\d+\$)?[sd]|\b(?:forty|40|extra|your|one)) copper\b" + MATERIAL +
    r"|\b(?:costs?|worth|pays?|paid|charge[sd]?|saves?|spend|earns?|fee of|for) \d[\d,]* copper\b" + MATERIAL +
    r"|\b\d[\d,]*-copper (?:good|fee|price|toll|payment|reward)\b"
    r"|(?<!Act )\b\d[\d,]* copper\b(?=$|[.!?*\"|]| (?:a day|a shard|at base|apiece|each|per|ready-made|in your purse)\b)",
    re.IGNORECASE,
)
OLD = re.compile(r"\b(?:coins?|coinage|penn(?:y|ies))\b|" + PRICE.pattern, re.IGNORECASE)
VISIBLE = {"name", "text", "how", "needs", "say", "title", "kit_text", "keepsake_text", "flaw_text"}


def copy(data, path="", flat=False, visible=VISIBLE):
    if isinstance(data, list):
        for i, value in enumerate(data):
            yield from copy(value, f"{path}[{i}]", visible=visible)
    elif isinstance(data, dict):
        for key, value in data.items():
            at = f"{path}.{key}"
            if isinstance(value, str) and (flat or key in visible):
                yield at, value
            elif not isinstance(value, str):
                yield from copy(value, at, visible=visible)


# Check actual command words and invocations separately from tag and translation identifiers.
COMMAND = re.compile(r'\bCommands\.literal\(\s*"coins?"\s*\)|\bexile\s+coins?\b', re.IGNORECASE)


def command_lines():
    for pattern in ("mods/*/src/main/java/**/*Command*.java", "tools/diegetics/processes.json",
                    "tools/diegetics/gen_processes.py", "tools/diegetics/pack/**/*.mcfunction"):
        for file in ROOT.glob(pattern):
            for number, line in enumerate(file.read_text(encoding="utf-8").splitlines(), 1):
                if COMMAND.search(line):
                    yield f"{file.relative_to(ROOT)}:{number}", line.strip()


def coin_lines():
    out = dict(command_lines())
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
    # Matrix display text is distinct from item IDs and subsystem keys.
    for file in ROOT.glob("docs/progression/matrix/*.json"):
        fields = {"name", "role", "what", "about", "leaf"}
        for key, text in copy(json.loads(file.read_text(encoding="utf-8")), visible=fields):
            if OLD.search(text):
                out[f"{file.relative_to(ROOT)}{key}"] = text
    # Guide links and media names can contain legacy identifiers. Check price
    # phrases without mistaking paths such as field-coin-turret for currency.
    for pattern in ("docs/economy.md", "docs/dialogue/favours.md", "docs/progression/manufacturing.md",
                    "docs/progression/artefacts.md", "tools/wiki/player/*.md", "tools/wiki/field/comparisons.json",
                    "tools/wiki/field/sections/*.json", "docs/progression/ledger/*.csv",
                    "docs/master-list/mods/*.md", "docs/progression/map/*.json"):
        for file in ROOT.glob(pattern):
            for number, text in enumerate(file.read_text(encoding="utf-8").splitlines(), 1):
                if "copper" in text.lower() and (match := PRICE.search(text)):
                    out[f"{file.relative_to(ROOT)}:{number}"] = text[max(0, match.start() - 35):match.end() + 35]
    return out


if __name__ == "__main__":
    wrong = coin_lines()
    for where, line in sorted(wrong.items()):
        print(f"{where}: {line}")
    print(f"{len(wrong)} obsolete currency references")
    raise SystemExit(int(bool(wrong)))
