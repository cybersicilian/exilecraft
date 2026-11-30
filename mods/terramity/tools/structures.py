"""Ports Terramity's structures for port_assets.py: worldgen JSON to 1.21.1, template NBT with cut content swapped out,
and the chest loot they name with cut items dropped.

keep.json's "structures" object drives it:
  keep            structure ids to port (each needs worldgen/structure/<id>.json upstream)
  replace_blocks  cut block id -> {"Name": new id, "be": block entity id to keep a LootTable under (optional)}
  replace_entities cut entity id -> vanilla entity id placed instead (fresh, persistent)
A structure whose pieces still hold a Terramity block or entity that is neither kept nor replaced is held back and
reported as waiting, so a structure never ships with air where a later slice's block should be.
"""
import nbt

NS = 'terramity'
FORGE_TO_C = {'#forge:is_swamp': '#c:is_swamp', '#forge:is_snowy': '#c:is_snowy', '#forge:is_plains': '#c:is_plains',
              '#forge:is_coniferous': '#c:is_coniferous_tree', '#forge:is_desert': '#c:is_desert',
              '#forge:is_hot/overworld': '#c:is_hot/overworld'}


def _pool_locations(jar, pool_id, seen_pools, pieces):
    """Follows a template pool and the pools its jigsaws name, collecting piece ids."""
    if pool_id in seen_pools or not pool_id.startswith(NS + ':'):
        return
    seen_pools.add(pool_id)
    path = f'data/{NS}/worldgen/template_pool/{pool_id.split(":", 1)[1]}.json'
    pool = jar.json(path)
    for el in pool['elements']:
        loc = el['element'].get('location')
        if loc:
            pieces.add(loc)
    for loc in list(pieces):
        piece = f'data/{NS}/structures/{loc.split(":", 1)[1]}.nbt'
        if not jar.has(piece):
            continue
        name, root = _load_nbt(jar, piece)
        for s in nbt.walk_strings(root):
            if s.startswith(NS + ':') and _is_pool(jar, s):
                _pool_locations(jar, s, seen_pools, pieces)


def _is_pool(jar, rid):
    return jar.has(f'data/{NS}/worldgen/template_pool/{rid.split(":", 1)[1]}.json')


def _load_nbt(jar, member):
    return nbt.loads(jar.read(member))


def _clean_items(value, t, cut_items):
    """Empties any item stack ({id: cut item, ...}) anywhere in an entity's NBT; returns how many it emptied."""
    n = 0
    if t == nbt.COMPOUND:
        idt = value.get('id')
        if idt and idt[0] == nbt.STRING and idt[1] in cut_items and ('count' in value or 'Count' in value):
            value.clear()
            return 1
        for ct, cv in value.values():
            n += _clean_items(cv, ct, cut_items)
    elif t == nbt.LIST:
        for item in value[1]:
            n += _clean_items(item, value[0], cut_items)
    return n


def _rewrite_piece(root, cfg, kept_blocks, kept_entities, loot_refs):
    """Swaps cut blocks and entities in place. Returns the Terramity ids still unresolved."""
    unresolved = set()
    repl_b = cfg.get('replace_blocks', {})
    repl_e = cfg.get('replace_entities', {})
    palettes = [root['palette'][1][1]] if 'palette' in root else [p for _, p in root['palettes'][1][1]]
    replaced_states = set()
    for pal in palettes:
        for i, state in enumerate(pal):
            bid = state['Name'][1]
            if not bid.startswith(NS + ':') and bid not in repl_b:
                continue
            if bid.startswith(NS + ':') and bid[len(NS) + 1:] in kept_blocks:
                continue
            if bid in repl_b:
                state.clear()
                state['Name'] = (nbt.STRING, repl_b[bid]['Name'])
                replaced_states.add(i)
            else:
                unresolved.add(bid)
    for b in root['blocks'][1][1]:
        if 'nbt' not in b:
            continue
        be = b['nbt'][1]
        state_name = palettes[0][b['state'][1]]['Name'][1]
        if b['state'][1] in replaced_states:
            target = next((r for r in repl_b.values() if r['Name'] == state_name), {})
            loot = be.get('LootTable')
            if loot and target.get('be'):
                b['nbt'] = (nbt.COMPOUND, {'id': (nbt.STRING, target['be']), 'LootTable': loot})
            else:
                del b['nbt']
                continue
        lt = be.get('LootTable')
        if lt:
            loot_refs.add(lt[1])
        for s in list(nbt.walk_strings(be)):
            if s.startswith(NS + ':') and s[len(NS) + 1:] not in kept_entities and s in repl_e:
                _replace_string(be, s, repl_e[s])
    ents = root['entities'][1][1]
    keep_ents = []
    for e in ents:
        eid = e['nbt'][1]['id'][1]
        if eid.startswith(NS + ':') and eid[len(NS) + 1:] not in kept_entities:
            if eid in repl_e:
                e['nbt'] = (nbt.COMPOUND, {'id': (nbt.STRING, repl_e[eid]), 'Pos': e['nbt'][1]['Pos'],
                                           'PersistenceRequired': (nbt.BYTE, 1)})
            else:
                unresolved.add(eid)
                continue
        keep_ents.append(e)
    root['entities'] = (nbt.LIST, (nbt.COMPOUND, keep_ents))
    return unresolved


def _replace_string(tree, old, new):
    for k, (t, v) in list(tree.items()):
        if t == nbt.STRING and v == old:
            tree[k] = (t, new)
        elif t == nbt.COMPOUND:
            _replace_string(v, old, new)
        elif t == nbt.LIST and v[0] == nbt.COMPOUND:
            for item in v[1]:
                _replace_string(item, old, new)


def filter_loot(table, kept_items):
    """Drops loot entries naming a cut Terramity item; empty pools go too."""
    dropped = []
    for pool in table.get('pools', []):
        entries = []
        for e in pool.get('entries', []):
            name = e.get('name', '')
            if e.get('type') == 'minecraft:item' and name.startswith(NS + ':') and name[len(NS) + 1:] not in kept_items:
                dropped.append(name)
                continue
            entries.append(e)
        pool['entries'] = entries
    table['pools'] = [p for p in table.get('pools', []) if p['entries']]
    return dropped


def port(jar, w, cfg, kept_blocks, kept_entities):
    if not cfg:
        return
    kept_items = set(kept_blocks) | set(cfg.get('loot_items', []))
    cut_items = {s for n in jar.glob(f'assets/{NS}/models/item/', '.json')
                 for s in [f'{NS}:' + n.rsplit('/', 1)[1][:-5]] if s[len(NS) + 1:] not in kept_items}
    loot_refs = set()
    for sid in cfg.get('keep', []):
        st = jar.json(f'data/{NS}/worldgen/structure/{sid}.json')
        pieces, pools = set(), set()
        _pool_locations(jar, st['start_pool'], pools, pieces)
        out_pieces, waiting, refs = {}, set(), set()
        for loc in sorted(pieces):
            member = f'data/{NS}/structures/{loc.split(":", 1)[1]}.nbt'
            name, root = _load_nbt(jar, member)
            waiting |= _rewrite_piece(root, cfg, kept_blocks, kept_entities, refs)
            for e in root['entities'][1][1]:
                _clean_items(e['nbt'][1], nbt.COMPOUND, cut_items)
            out_pieces[loc] = (name, root)
        if waiting:
            print(f'structure {sid}: held back, waiting on {", ".join(sorted(waiting))}')
            continue
        loot_refs |= refs
        for loc, (name, root) in out_pieces.items():
            rel = f'data/{NS}/structure/{loc.split(":", 1)[1]}.nbt'
            nbt.save(w.path(rel), name, root)
        for pool_id in pools:
            path = pool_id.split(':', 1)[1]
            pool = jar.json(f'data/{NS}/worldgen/template_pool/{path}.json')
            pool.pop('name', None)
            w.json(f'data/{NS}/worldgen/template_pool/{path}.json', pool)
        w.json(f'data/{NS}/worldgen/structure/{sid}.json', st)
        w.json(f'data/{NS}/worldgen/structure_set/{sid}.json', jar.json(f'data/{NS}/worldgen/structure_set/{sid}.json'))
        tag = jar.json(f'data/{NS}/tags/worldgen/biome/has_structure/{sid}_biomes.json')
        tag['values'] = [FORGE_TO_C.get(v, v) for v in tag['values']]
        w.json(f'data/{NS}/tags/worldgen/biome/has_structure/{sid}_biomes.json', tag)
    for ref in sorted(loot_refs):
        if not ref.startswith(NS + ':'):
            continue
        path = ref.split(':', 1)[1]
        table = jar.json(f'data/{NS}/loot_tables/{path}.json')
        dropped = filter_loot(table, kept_items)
        if dropped:
            print(f'loot {path}: dropped {len(dropped)} cut entries')
        w.json(f'data/{NS}/loot_table/{path}.json', table)
