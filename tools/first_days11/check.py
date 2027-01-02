#!/usr/bin/env python3
"""Offline first-days guidance and regression-fixture contract checks."""
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
LANG = ROOT / 'mods/exile-core/src/main/resources/assets/exile_core/lang/en_us.json'

# Each tuple is a required concept, not a promise of working gameplay.
GUIDANCE = {
    'exile_core.ledger.offhand.assay': ('offhand', 'mineral', 'main hand'),
    'exile_core.process.forge.step.1': ('ingots', 'anvil', 'hammer'),
    'exile_core.guide.crucible.1': ('fire', 'campfire', 'pit kiln'),
    'exile_core.hint.first_copper': ('copper', 'crucible', 'mould'),
    'exile_core.adv.landfall.hot_meal.desc': ('campfire', 'eat'),
    'exile_core.adv.operation.tconstruct.smeltery_controller.run': ('lava', 'metal', 'faucet'),
    'exile_core.adv.smithing.steel.desc': ('blast furnace', 'smeltery'),
}
FIXTURES = {
    'mods/exile-core/src/main/java/com/cybersicilian/exile_core/pottery/CrucibleGameTest.java':
        ('coolAndRemelt', 'rawCopperToPickHead', 'partialLiftAndShortPour'),
    'mods/exile-core/src/main/java/com/cybersicilian/exile_core/pottery/KilnGameTest.java':
        ('aBuiltKilnFiresAWholeBatch', 'aGapInTheWallStopsTheKiln', 'firebricksNeedABuiltKiln'),
}


def check(root: Path) -> list[str]:
    """Return actionable failures without writing to the checkout."""
    errors = []
    try:
        lang = json.loads((root / LANG.relative_to(ROOT)).read_text())
    except (OSError, ValueError) as exc:
        return [f'language file: {exc}']
    for key, words in GUIDANCE.items():
        value = lang.get(key)
        if not isinstance(value, str):
            errors.append(f'{key}: missing text')
            continue
        missing = [word for word in words if word not in value.lower()]
        if missing:
            errors.append(f'{key}: missing {", ".join(missing)}')
    for path, names in FIXTURES.items():
        try:
            source = (root / path).read_text()
        except OSError as exc:
            errors.append(f'{path}: {exc}')
            continue
        for name in names:
            if f'void {name}(' not in source:
                errors.append(f'{path}: missing GameTest {name}')
    return errors


if __name__ == '__main__':
    failures = check(ROOT)
    if failures:
        print('\n'.join(failures), file=sys.stderr)
        sys.exit(1)
    print(f'PASS: {len(GUIDANCE)} guidance contracts and {sum(map(len, FIXTURES.values()))} GameTest fixtures present')
