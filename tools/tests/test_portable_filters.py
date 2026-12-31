"""Check the optional bindings against the exact pack pins without booting the game.

python3 -B tools/tests/test_portable_filters.py [path/to/mods]
"""
import hashlib
import json
from pathlib import Path
import re
import sys
import tomllib
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'tools/worldgen/tests'))
from check_wayworks_bindings import members

MAIN = ROOT / 'mods/exile-compat/src/main'
JAVA = MAIN / 'java/com/cybersicilian/exile/compat'
PINS = {
    'create': 'com.simibubi.create',
    'botania': 'vazkii.botania',
    'numismatics': 'dev.ithundxr.createnumismatics',
    'applied-energistics-2-wireless-terminals': 'de.mari_023.ae2wtlib',
    'create-dreams-and-desires': 'dev.lopyluna.dndesires',
    'petrols-parts': 'petrolpark.mc.petrolsparts',
    'ars-nouveau': 'com.hollingsworth.arsnouveau',
    'ae2': 'appeng',
    'ex-pattern-provider': 'com.glodblock.github.extendedae',
    'modular-golems': 'dev.xkmc.modulargolems',
    'sophisticated-backpacks': 'net.p3pp3rf1y.sophisticatedbackpacks',
    'sophisticated-core': 'net.p3pp3rf1y.sophisticatedcore',
    'minetorio': 'com.projectreddog.minetorio',
}


# Transitive consumers must still pass their samples to the wired engine after a pin changes.
DELEGATES = {
    'botania': {'common/block/block_entity/flower/functional/RannuncarpusBlockEntity':
                ['HopperhockBlockEntity', 'canAcceptItem']},
    'ae2': {'util/prioritylist/IPartitionList$Builder': ['PrecisePriorityList', 'FuzzyPriorityList'],
            'me/cells/BasicCellInventory': ['IPartitionList$Builder'],
            'parts/automation/FormationPlanePart': ['IPartitionList$Builder'],
            'parts/automation/ImportBusPart': ['getFilter', 'IPartitionList']},
    'applied-energistics-2-wireless-terminals': {'wct/magnet_card/MagnetHost': ['IPartitionList$Builder']},
    'ex-pattern-provider': {'common/tileentities/TileVacuumInterface': ['IPartitionList$Builder'],
                            'common/parts/PartActiveFormationPlane': ['IPartitionList$Builder', 'matchesFilter'],
                            'common/parts/PartSmartAnnihilationPlane': ['IPartitionList$Builder', 'matchesFilter']},
    'ars-nouveau': {'common/block/tile/RepositoryCatalogTile': ['setNewScroll', 'addFilterScroll'],
                    'common/block/tile/ControllerInv': ['allowedByFilter', 'addFilterScroll']},
    'create-dreams-and-desires': {'content/blocks/logistics/smart_hopper/SmartHopperBE': ['FilteringBehaviour', 'test']},
    'petrols-parts': {'content/processing/brassDepot/BrassDepotBlockEntity': ['FilteringBehaviour', 'test']},
    'sophisticated-core': {f'upgrades/{path}': ['matchesFilter'] for path in (
        'cooking/AutoCookingUpgradeWrapper', 'compacting/CompactingUpgradeWrapper', 'voiding/VoidUpgradeWrapper')},
}


def check_tiers():
    data = ROOT / 'datapacks/exile-progression/data'
    progression = ROOT / 'mods/exile-core/src/main/resources/data/exile_core/exile/progression'
    active = {'create:filter': (1, 5), 'create:package_filter': (4, 22)}
    legacy = {'create:attribute_filter', 'ars_nouveau:allow_scroll', 'ars_nouveau:deny_scroll',
              'ars_nouveau:mimic_scroll'}
    rows = {row['id']: row for family in ('ars', 'create-core')
            for row in json.loads((progression / (family + '.json')).read_text())['entries']}
    hidden = {row['id'] for row in json.loads((data / 'c/tags/item/hidden_from_recipe_viewers.json')
                                               .read_text())['values']}
    rules = json.loads((data / 'exile_core/exile/recipe_rules/portable_filters.json').read_text())
    assert legacy == set(rules['remove_outputs']) and legacy <= hidden and not hidden.intersection(active)
    assert all(rows[item]['change'] == 'hide' for item in legacy)
    # CutGear clears hidden stacks on opening a chest or loading a frame unless explicitly preserved.
    saved = json.loads((data / 'exile_core/tags/item/retired_keepsakes.json').read_text())
    assert legacy <= {row['id'] for row in saved['values'] if row.get('required') is False}
    for item, gate in active.items():
        row = rows[item]
        assert row['change'] == 'keep' and row['skill'] == 'engineering'
        assert (row['act'], row['level']) == gate
    glyphs = 0
    for path in data.glob('*/recipe/glyph_filter*.json'):
        ids = {entry.get('item') for entry in json.loads(path.read_text()).get('inputs', [])}
        assert ids.isdisjoint(legacy), path
        glyphs += 'create:filter' in ids
    assert glyphs >= 12, glyphs
    workshop = json.loads((data / 'exile_core/recipe/workshops/attribute_filter.json').read_text())
    assert workshop['results'][0]['id'] == 'create:filter'
    print(f'Two filter tiers, {len(legacy)} legacy outputs retired, {glyphs} glyph recipes checked')


def check(mods):
    check_tiers()
    mixins = json.loads((MAIN / 'resources/exile_compat.mixins.json').read_text())['mixins']
    gates = (JAVA / 'CompatPatch.java').read_text()
    adapters = {p.stem: p.read_text() for p in (JAVA / 'mixin/filters').glob('*.java')}
    assert {'filters.' + k for k in adapters} == {m for m in mixins if m.startswith('filters.')}
    targets = {}
    for stem, source in adapters.items():
        assert gates.count('"' + stem + '"') == 1, stem
        annotation = source.split('@Mixin(', 1)[1].split(')', 1)[0]
        names = re.findall('"([^"]+)"', annotation)
        if not names:
            short = re.search(r'value = (\w+)\.class', annotation)[1]
            names = [re.search(r'import ([\w.]+\.' + short + r');', source)[1]]
        for name in names:
            targets.setdefault(name, []).append(source)

    for pin, prefix in PINS.items():
        spec = tomllib.loads((ROOT / 'pack/mods' / (pin + '.pw.toml')).read_text())
        jar = mods / spec['filename']
        download = spec['download']
        assert hashlib.new(download['hash-format'], jar.read_bytes()).hexdigest() == download['hash'], jar
        with ZipFile(jar) as z:
            for path, calls in DELEGATES.get(pin, {}).items():
                raw = z.read(prefix.replace('.', '/') + '/' + path + '.class')
                for call in calls:
                    assert call.encode() in raw, (pin, path, call)
            for name in list(targets):
                if not name.startswith(prefix + '.'):
                    continue
                raw = z.read(name.replace('.', '/') + '.class')
                table = list(members(raw))
                methods = {member for kind, member, _ in table if kind == 'method'}
                fields = {member for kind, member, _ in table if kind == 'field'}
                for source in targets.pop(name):
                    for invoker in re.findall(r'@Invoker\("([^"]+)"\)', source):
                        assert invoker in methods, (name, invoker)
                    for group in re.findall(r'method = \{([^}]+)\}', source):
                        for selector in re.findall('"([^"]+)"', group):
                            assert selector.split('(')[0] in methods, (name, selector)
                    if 'this$0' in source:
                        assert b'this$0' in raw and b'appeng/parts/reporting/AbstractMonitorPart' in raw
                    for method in re.findall(r'method = "([^"]+)"', source):
                        if method.startswith('lambda$'):
                            # The shared reader omits synthetic members. Check their stable pinned names separately.
                            peer = {b'lambda$isValidReward$0': b'isValidReward',
                                    b'lambda$refillItemFor$2': b'tryRefillFilter'}.get(method.encode(), b'stackMatchesFilter')
                            assert method.encode() in raw and peer in raw, (name, method)
                        else:
                            assert method.split('(')[0] in methods, (name, method)
                    for field in re.findall(r'@Accessor\("([^"]+)"\)', source):
                        assert field in fields, (name, field)
                    for field in re.findall(r'@Shadow [^;\n(]+ (\w+);', source):
                        assert field in fields, (name, field)
                    for owner, method, desc in re.findall(r'target = "L([^;]+);(\w+)(\([^"]+)"', source):
                        assert all(s.encode() in raw for s in (owner, method, desc)), (name, method, desc)
                print('Checked', name)
    assert not targets, targets
    print(f'{len(adapters)} adapters registered and gated, {len(PINS)} pinned jars verified')


if __name__ == '__main__':
    check(Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'pack-run/client/mods')
