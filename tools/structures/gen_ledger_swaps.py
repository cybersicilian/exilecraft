"""Writes the ledger's block swaps for structures: data/exile_core/exile/structure_rewrites/ledger.json.

Every ledger row that cuts, merges or hides a block and names one block that replaces it becomes a swap, so structures
from every mod build with the pack's blocks (docs/structure-rewrites.md). A glob row maps glob to glob
(mcwfurnitures:*_chair -> handcrafted:*_chair keeps the wood). Rows are left out when:
  - the replacement is not one registered block (a mechanism, a tag, a list, "see the specific rows");
  - the block works where structures put it (pistons, dispensers and observers in temple traps, spawners, jigsaws,
    infested stone, locked dungeon blocks): DENY below; or the replacement would break it there: WRONG_IN_PLACE;
  - a curated rule in stations.json places it by context instead (crafting tables, furnaces, brewing stands): CURATED.

Usage (blocks.json from tools/decor/block_ids.py over the client's mods folder):
  python3 -I tools/decor/block_ids.py pack-run/client/mods OUT/blocks.json
  python3 -I tools/structures/gen_ledger_swaps.py REPO OUT/blocks.json [--vanilla CLIENT_JAR] [--report PICKLE]
The vanilla client jar defaults to Loom's 1.21.1 cache; PICKLE is tools/structures/census.py's --save output.
"""
import csv
import fnmatch
import glob
import json
import os
import re
import sys

OUT = 'mods/exile-core/src/main/resources/data/exile_core/exile/structure_rewrites/ledger.json'
ID = re.compile(r'^[a-z0-9_.-]+:[a-z0-9_/.*-]+$')

DENY = [
    'minecraft:jigsaw', 'minecraft:structure_void', 'minecraft:structure_block', 'minecraft:barrier',
    'minecraft:bedrock', 'minecraft:light', 'minecraft:spawner', 'minecraft:trial_spawner', 'minecraft:vault',
    'minecraft:reinforced_deepslate', 'minecraft:nether_portal', 'minecraft:end_portal*', 'minecraft:end_gateway',
    # Temple traps' redstone parts have traps of pack parts since 2026-12-11 (#1878): Exile Wilderness's
    # structure_rewrites/traps.json swaps dispensers, observers, pistons, droppers and crafters, and loads after the
    # ledger, so they are off this list. The piston head and moving piston stay: a ram trap carries vanilla's head.
    'minecraft:piston_head', 'minecraft:moving_piston',
    'minecraft:*command_block', 'minecraft:infested_*', '*:*copycat*', '*:locked_*', '*:boss_doorway_*',
    '*:*indestructible*', '*:*spawner*',
]
# Swaps the ledger names that would break what structures put there (judged against the templates, 2026-12-02).
WRONG_IN_PLACE = {
    'minecraft:redstone_wire': 'a bundle item cannot preserve a placed trace and its connections',
    'minecraft:repeater': 'a periodic timer cannot preserve a directional delay in a structure',
    'minecraft:comparator': 'a threshold switch cannot preserve a graded output in a structure',
    'supplementaries:sack': 'sacks hold their loot table; a backpack block would drop it',
    'twilightforest:keepsake_casket': 'a casket holds its contents; a gravestone does not',
    'supplementaries:cannon': 'a cannon mount is not a cannon',
    'create:experience_block': 'the replacement is a fluid, not a block to build with',
    'ars_nouveau:imbuement_chamber': 'a mana pool is a working Botania station, not decor',
    'supplementaries:pulley_block': 'a rope pulley needs rotation; the pulley is decor in place',
    'naturalist:knapsack': 'a knapsack holds its contents, as a sack does',
    'naturalist:knapsack_filled': 'a knapsack holds its contents, as a sack does',
    'twilightforest:uncrafting_table': 'a crushing wheel is a machine part, not a table',
}
# A structure's store stays vanilla in the template (#3437): world/rewrite/LootHolds turns a vanilla chest or barrel
# into a find (its loot table and items ride the vanilla block entity) and judges a trapped chest by its trap. So the
# retired vanilla stores are not swapped, and a row that names the pack's chest or barrel swaps to the vanilla one.
STORES = ['minecraft:chest', 'minecraft:trapped_chest', 'minecraft:barrel']


def in_structures(block, target):
    """The block a structure gets for `target`: the vanilla store where the ledger names the pack's (#3437)."""
    if re.fullmatch(r'exile_core:[a-z0-9_]+_chest', target):
        return 'minecraft:trapped_chest' if 'trapped' in block else 'minecraft:chest'
    if re.fullmatch(r'exile_core:[a-z0-9_]+_barrel', target):
        return 'minecraft:barrel'
    return target


CURATED = [
    'minecraft:crafting_table', 'minecraft:furnace', 'minecraft:blast_furnace', 'minecraft:brewing_stand',
    'quark:*_furnace',
    # the rest of vanilla's work blocks (Ian, 2026-12-05; docs/plans/multiblock-upgrades.md): stations.json places
    # them by context, as multiblocks where it can
    'minecraft:smoker', 'minecraft:smithing_table', 'minecraft:anvil', 'minecraft:chipped_anvil',
    'minecraft:damaged_anvil', 'minecraft:stonecutter', 'minecraft:loom', 'minecraft:cartography_table',
    'minecraft:fletching_table', 'minecraft:grindstone', 'minecraft:enchanting_table',
    'amendments:cauldron_hack',
]


VANILLA = os.path.expanduser('~/.gradle/caches/fabric-loom/1.21.1/minecraft-client.jar')


def registry(repo, blocks_json, vanilla):
    """Block ids: the pack's jars (blocks.json), vanilla's client jar and our own mods' blockstates."""
    import zipfile
    ids = set(json.load(open(blocks_json)))
    for name in zipfile.ZipFile(vanilla).namelist():
        m = re.match(r'assets/minecraft/blockstates/([a-z0-9_]+)\.json$', name)
        if m:
            ids.add('minecraft:' + m.group(1))
    for f in glob.glob(f'{repo}/mods/*/src/main/resources/assets/*/blockstates/*.json'):
        ids.add(f'{f.split("/assets/")[1].split("/")[0]}:{os.path.basename(f)[:-5]}')
    return ids


def rows(repo):
    for f in sorted(glob.glob(f'{repo}/docs/progression/ledger/*.csv')):
        for r in csv.DictReader(open(f)):
            if r.get('change') in ('cut', 'merge', 'hide') and r.get('kind') in ('block', 'item', ''):
                yield r


def swaps(repo, ids):
    out = {}
    for r in rows(repo):
        to = (r.get('replaced_by') or '').strip()
        if not ID.match(to):
            continue
        for src in (s.strip() for s in r['item'].split(';')):
            if not ID.match(src) or src.startswith(('mechanic:', 'recipe:')):
                continue
            for block, target in expand(src, to, ids):
                if target not in ids or block in STORES:
                    continue
                target = in_structures(block, target)
                if block == target:
                    continue
                if block in WRONG_IN_PLACE or any(fnmatch.fnmatch(block, d) for d in DENY + CURATED):
                    continue
                out.setdefault(block, target)
    return dict(sorted(out.items()))


def expand(src, to, ids):
    """(block, replacement) pairs for one ledger row's item and replaced_by."""
    if '*' not in src:
        if '*' not in to:
            yield src, to
        return
    pat = re.compile('^' + re.escape(src).replace(r'\*', '(.*)') + '$')
    for b in ids:
        m = pat.match(b)
        if not m:
            continue
        if '*' not in to:
            yield b, to
        elif src.count('*') == 1 and to.count('*') == 1:
            yield b, to.replace('*', m.group(1))


def report(table, pickle_path):
    """How often structures place each swapped block (tools/structures/census.py's pickle)."""
    import collections
    import pickle
    counts = collections.Counter()
    for _jar, _path, _size, blocks in pickle.load(open(pickle_path, 'rb')):
        for *_xyz, name, _props in blocks:
            if name in table:
                counts[name] += 1
    for name, n in counts.most_common():
        print(f'{n:7} {name} -> {table[name]}')
    print(f'{len(counts)} of {len(table)} swaps appear in templates')


def main():
    repo, blocks_json = sys.argv[1], sys.argv[2]
    vanilla = sys.argv[sys.argv.index('--vanilla') + 1] if '--vanilla' in sys.argv else VANILLA
    table = swaps(repo, registry(repo, blocks_json, vanilla))
    path = os.path.join(repo, OUT)
    with open(path, 'w') as f:
        json.dump({'_comment': 'Generated by tools/structures/gen_ledger_swaps.py from the ledger; do not edit.',
                   'swaps': table}, f, indent=2)
        f.write('\n')
    print(f'{len(table)} swaps -> {OUT}')
    if '--report' in sys.argv:
        report(table, sys.argv[sys.argv.index('--report') + 1])


if __name__ == '__main__':
    main()
