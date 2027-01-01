"""Copies the kept part of Terramity 0.9.8's assets and data into the port, converted for 1.21.1.

    python3 -I mods/terramity/tools/port_assets.py <terramity-0.9.8-forge-1.20.1.jar>

What is kept comes from two lists: the plain blocks in src/main/resources/terramity/port/blocks.json and everything
else in tools/keep.json (Java blocks, items, entities, sounds, structures). For those ids it copies blockstates,
models (following parents), textures (with .mcmeta), item models, sounds, geo/animation files and the matching lang
keys in every language; converts block loot tables, recipes (only those whose ingredients all survive) and structure
files; and writes the block tags from the table's shapes. The upstream jar is All Rights Reserved and stays out of git;
its files enter the repository only through this script, which records what it wrote in tools/ported-files.txt and
deletes those files again on the next run, so a run is a clean regeneration.
"""
import json
import re
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
MOD = HERE.parent
RES = MOD / 'src/main/resources'
LEDGER = HERE / 'ported-files.txt'
NS = 'terramity'

sys.path.insert(0, str(HERE))
import structures  # noqa: E402


class Jar:
    def __init__(self, path):
        self.zip = zipfile.ZipFile(path)
        self.names = set(self.zip.namelist())

    def has(self, name):
        return name in self.names

    def read(self, name):
        return self.zip.read(name)

    def json(self, name):
        return json.loads(self.read(name).decode('utf-8'))

    def glob(self, prefix, suffix=''):
        return sorted(n for n in self.names if n.startswith(prefix) and n.endswith(suffix))


class Writer:
    """Writes under src/main/resources, except the paths another tool or a person now owns (keep.json "owned")."""

    def __init__(self, owned=()):
        self.written = []
        self.owned = tuple(owned)

    def bytes(self, rel, data):
        if rel.startswith(self.owned):
            return
        out = RES / rel
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_bytes(data)
        self.written.append(rel)

    def path(self, rel):
        """A path to write rel to, recorded in the ledger; for writers that need a file, not bytes."""
        if rel.startswith(self.owned):
            raise SystemExit(f'{rel} is owned elsewhere (keep.json "owned")')
        out = RES / rel
        out.parent.mkdir(parents=True, exist_ok=True)
        self.written.append(rel)
        return out

    def json(self, rel, obj):
        self.bytes(rel, (json.dumps(obj, indent=2, ensure_ascii=False) + '\n').encode('utf-8'))


def clean_previous(owned):
    if not LEDGER.exists():
        return
    for rel in LEDGER.read_text().split():
        if rel.startswith(owned):
            continue
        p = RES / rel
        if p.exists():
            p.unlink()
    for d in sorted({p for p in RES.rglob('*') if p.is_dir()}, key=lambda p: -len(p.parts)):
        if not any(d.iterdir()):
            d.rmdir()


def kept_ids():
    table = json.loads((RES / 'terramity/port/blocks.json').read_text())
    keep = json.loads((HERE / 'keep.json').read_text())
    blocks = [r['id'] for r in table['blocks']] + keep.get('blocks', [])
    return table, keep, blocks, keep.get('items', []), keep.get('entities', [])


def resource_refs(obj):
    """Every namespaced string in a model: parents and textures."""
    if isinstance(obj, dict):
        for v in obj.values():
            yield from resource_refs(v)
    elif isinstance(obj, list):
        for v in obj:
            yield from resource_refs(v)
    elif isinstance(obj, str) and obj.startswith(NS + ':'):
        yield obj[len(NS) + 1:]


def copy_model(jar, w, path, seen):
    """Copy a model, following model parents separately from texture references."""
    if path in seen:
        return
    seen.add(path)
    name = f'assets/{NS}/models/{path}.json'
    if not jar.has(name):
        return
    model = jar.json(name)
    if model.get('loader') == 'forge:fluid_container':
        model['loader'] = 'neoforge:fluid_container'
    if model.get('parent') == 'forge:item/bucket_drip':
        model['parent'] = 'neoforge:item/bucket_drip'
    w.json(name, model)
    parent = model.get('parent', '')
    if parent.startswith(NS + ':'):
        copy_model(jar, w, parent[len(NS) + 1:], seen)
    for ref in resource_refs(model.get('textures', {})):
        tex = f'assets/{NS}/textures/{ref}.png'
        if jar.has(tex):
            w.bytes(tex, jar.read(tex))
            if jar.has(tex + '.mcmeta'):
                w.bytes(tex + '.mcmeta', jar.read(tex + '.mcmeta'))


def port_assets(jar, w, blocks, items, entities, skip=()):
    seen = set()
    for bid in blocks:
        bs = f'assets/{NS}/blockstates/{bid}.json'
        if not jar.has(bs):
            raise SystemExit(f'{bid}: no blockstate upstream')
        state = jar.json(bs)
        w.json(bs, state)
        for ref in resource_refs(state):
            copy_model(jar, w, ref, seen)
    for iid in blocks + items:
        copy_model(jar, w, f'item/{iid}', seen)
    for eid in entities:
        # The entity's own files only: gob.geo.json and gob_2.png, not super_sniffers_pelt.png for super_sniffer.
        for kind in ('geo', 'animations'):
            for n in jar.glob(f'assets/{NS}/{kind}/{eid}.'):
                w.bytes(n, jar.read(n))
        for n in jar.glob(f'assets/{NS}/textures/entities/{eid}'):
            rest = n.rsplit('/', 1)[1][len(eid):]
            if rest[:1] in ('.', '_') and not any(n.startswith(f'assets/{NS}/{s}') for s in skip):
                w.bytes(n, jar.read(n))


def port_lang(jar, w, blocks, items, entities, extra_keys):
    wanted = {f'block.{NS}.{b}' for b in blocks} | {f'item.{NS}.{i}' for i in items}
    wanted |= {f'entity.{NS}.{e}' for e in entities} | set(extra_keys)
    for n in jar.glob(f'assets/{NS}/lang/', '.json'):
        lang = jar.json(n)
        out = {k: v for k, v in lang.items() if k in wanted}
        if n.endswith('en_us.json'):
            out['itemGroup.terramity'] = 'Terramity'
            missing = sorted(k for k in wanted if k not in out)
            if missing:
                print('lang: no en_us name for', ', '.join(missing))
        if out:
            w.json(n, dict(sorted(out.items())))


def to_121_result(r):
    if isinstance(r, str):
        return {'id': r}
    out = {'id': r.get('item') or r.get('id')}
    if r.get('count', 1) != 1:
        out['count'] = r['count']
    return out


def port_recipes(jar, w, kept):
    """A recipe survives when its result and every terramity ingredient are kept."""
    kept_full = {f'{NS}:{k}' for k in kept}
    skipped = []
    for n in jar.glob(f'data/{NS}/recipes/', '.json'):
        r = jar.json(n)
        res = r.get('result')
        rid = res if isinstance(res, str) else (res or {}).get('item')
        if not rid or not rid.startswith(NS + ':') or rid not in kept_full:
            continue
        refs = set(re.findall(r'"(terramity:[a-z0-9_/]+)"', json.dumps({k: v for k, v in r.items() if k != 'result'})))
        if refs - kept_full:
            skipped.append(f'{Path(n).stem} (needs {", ".join(sorted(refs - kept_full))})')
            continue
        if r['type'] == 'minecraft:stonecutting':
            r['result'] = {'id': rid, 'count': r.pop('count', 1)}
        else:
            r['result'] = to_121_result(res)
        w.json(f'data/{NS}/recipe/{Path(n).name}', r)
    if skipped:
        print('recipes left out (ingredient cut):', '; '.join(skipped))


def self_drop(bid):
    return {'type': 'minecraft:block', 'random_sequence': f'{NS}:blocks/{bid}', 'pools': [{
        'rolls': 1.0, 'conditions': [{'condition': 'minecraft:survives_explosion'}],
        'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{bid}'}]}]}


def port_block_loot(jar, w, blocks, kept):
    """Upstream's block tables, less cut drops; a block whose only drop was cut drops itself instead."""
    for bid in blocks:
        n = f'data/{NS}/loot_tables/blocks/{bid}.json'
        table = jar.json(n) if jar.has(n) else None
        if table is not None:
            dropped = structures.filter_loot(table, kept)
            if dropped and not table['pools']:
                print(f'loot blocks/{bid}: drops itself (its drop {", ".join(dropped)} is cut)')
                table = None
        w.json(f'data/{NS}/loot_table/blocks/{bid}.json', table or self_drop(bid))


TAG_BY_SHAPE = {'slab': ['minecraft:slabs'], 'stairs': ['minecraft:stairs'], 'wall': ['minecraft:walls'],
                'button': ['minecraft:buttons', 'minecraft:stone_buttons'],
                'pressure_plate': ['minecraft:pressure_plates', 'minecraft:stone_pressure_plates']}


def write_block_tags(w, table, mineable=()):
    tags = {}
    presets = table['presets']
    for row in table['blocks']:
        p = presets[row['preset']]
        full = f'{NS}:{row["id"]}'
        for tag in TAG_BY_SHAPE.get(row.get('shape', 'cube'), []):
            tags.setdefault(tag, []).append(full)
        if p.get('tool'):
            tags.setdefault('minecraft:mineable/pickaxe', []).append(full)
            if p['strength'] >= 30 or p.get('tier') == 'diamond':
                tags.setdefault('minecraft:needs_diamond_tool', []).append(full)
    tags.setdefault('minecraft:mineable/pickaxe', []).extend(f'{NS}:{b}' for b in mineable)
    for tag, values in tags.items():
        ns, path = tag.split(':')
        w.json(f'data/{ns}/tags/block/{path}.json', {'replace': False, 'values': values})
        if ns == 'minecraft' and path in ('slabs', 'stairs', 'walls', 'buttons', 'stone_buttons'):
            w.json(f'data/{ns}/tags/item/{path}.json', {'replace': False, 'values': values})


def port_sounds(jar, w, sounds):
    """Keeps the named sound events: their sounds.json entries and every .ogg they play."""
    if not sounds:
        return
    table = jar.json(f'assets/{NS}/sounds.json')
    out = {}
    for sound in sounds:
        event = table[sound]
        out[sound] = event
        for entry in event['sounds']:
            name = entry['name'] if isinstance(entry, dict) else entry
            ogg = f'assets/{NS}/sounds/{name.split(":", 1)[1]}.ogg'
            w.bytes(ogg, jar.read(ogg))
    w.json(f'assets/{NS}/sounds.json', out)


def port_particles(jar, w, particles):
    """Keeps the named particles: their sprite lists and every sprite (with its .mcmeta) they name."""
    for pid in particles:
        name = f'assets/{NS}/particles/{pid}.json'
        sprites = jar.json(name)
        w.json(name, sprites)
        for tex in sprites['textures']:
            png = f'assets/{NS}/textures/particle/{tex.split(":", 1)[1]}.png'
            w.bytes(png, jar.read(png))
            if jar.has(png + '.mcmeta'):
                w.bytes(png + '.mcmeta', jar.read(png + '.mcmeta'))


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    jar = Jar(sys.argv[1])
    table, keep, blocks, items, entities = kept_ids()
    owned = tuple(keep.get('owned', []))
    clean_previous(owned)
    w = Writer(owned)
    port_assets(jar, w, blocks, items, entities, keep.get('skip', []))
    subtitles = [f'subtitles.{x}' for x in keep.get('sounds', [])]
    port_lang(jar, w, blocks, items, entities, keep.get('lang', []) + subtitles)
    port_recipes(jar, w, blocks + items)
    port_block_loot(jar, w, blocks, set(blocks + items))
    write_block_tags(w, table, keep.get('mineable', []))
    structures.port(jar, w, keep.get('structures', {}), set(blocks) | set(keep.get('fluids', [])), set(entities))
    port_sounds(jar, w, keep.get('sounds', []))
    port_particles(jar, w, keep.get('particles', []))
    for prefix in keep.get('files', []):
        for n in jar.glob(f'assets/{NS}/{prefix}'):
            w.bytes(n, jar.read(n))
    LEDGER.write_text('\n'.join(sorted(set(w.written))) + '\n')
    print(f'wrote {len(set(w.written))} files')


if __name__ == '__main__':
    main()
