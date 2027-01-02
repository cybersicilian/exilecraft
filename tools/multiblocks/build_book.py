"""Generate a portable construction viewer directly from the installed source patterns."""
import argparse
import json
from collections import Counter
from pathlib import Path

import frame_stock

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / 'mods/exile-core/src/main/resources/data/exile_core/exile'
TAGS = {'#minecraft:planks':'minecraft:spruce_planks', '#minecraft:logs':'minecraft:spruce_log',
        '#exile_core:factory_shell':'minecraft:bricks'}


def read(file):
    return json.loads(file.read_text())


def pattern(data):
    keys = dict(data['keys'])
    ctrl = data.get('controller')
    if ctrl and ctrl not in keys:
        keys[ctrl] = data['properties']['plan']['controller']
    layers = data['layers']
    depth, width = len(layers[0]), len(layers[0][0])
    assert all(len(layer)==depth and all(len(s)==width for s in layer) for layer in layers)
    options = {k: v if isinstance(v,list) else [v] for k,v in keys.items()}
    grid = {(x,y,z):key for y,layer in enumerate(layers) for z,row in enumerate(layer)
            for x,key in enumerate(row) if key != ' '}
    if ctrl:
        assert list(grid.values()).count(ctrl)==1
    elif "step" not in data:
        assert width%2 and (width//2,0,0) in grid and len(grid)<=2048
    choices = {}
    for key in dict.fromkeys(grid.values()):
        v = options[key]
        if v == ['minecraft:air']:
            v = ['air']
        item = TAGS.get(v[0], v[0])
        assert not item.startswith('#'), item
        choices[key] = item
    counts = Counter()
    doors = 0
    for (x,y,z),key in grid.items():
        item = choices[key]
        if item in ('any','air'):
            continue
        if item.endswith('_door') and grid.get((x,y-1,z))==key:
            doors += 1
            continue
        counts[item] += 1
    return dict(layers=layers, keys=options, choices=choices, counts=counts,
                size=[width,depth,len(layers)], total=sum(counts.values())+doors, ctrl=ctrl)


def supplies():
    """Reuse the field directions and working-part definitions from the in-game Ledger."""
    parts = frame_stock.parts
    leads = frame_stock.sources()
    patterns = {}
    for _, row, age in parts.records():
        patterns[parts.identifier(row["id"])] = dict(
            name=row["name"], skill=parts.skill(age), level=parts.LEVELS[age],
            station=parts.station(age), pattern=parts.part_recipe(row)["pattern"], key=row["key"])
    internal = frame_stock.internals
    for _, age, name, _, pattern, key in internal.recipes(internal.catalog()[1]):
        patterns[parts.identifier(name)] = dict(
            name=internal.title(name), skill=parts.skill(age), level=parts.LEVELS[age],
            station=parts.station(age), pattern=pattern, key=key)
    for spec in frame_stock.installation.fittings():
        path_id, recipe = frame_stock.installation.installations.recipe(spec)
        key = {k:v for k,v in zip("CAB", spec["stock"])}
        patterns[recipe["result"]["id"]] = dict(name=internal.title(spec["part"]),
            skill=spec["skill"], level=parts.LEVELS[spec["act"]], pattern=recipe["pattern"],
            station=path_id.split("/")[1].replace("stump", "crafting_stump"), key=key)
    for entry in patterns.values():
        side = max(len(entry["pattern"]), len(entry["pattern"][0]))
        if side == 6:
            entry["station"] = "grand_assembly_table"
        elif side == 5:
            entry["station"] = "engineering_bench"
        elif side == 4 and entry["station"] != "engineering_bench":
            entry["station"] = "workbench"
    known = {**patterns, "create:content_observer":{"name":"Smart Observer"},
             "minecraft:redstone":{"name":"Cinnabar Dust"}, "minecraft:redstone_block":{"name":"Cinnabar Block"}}
    for path in sorted(ROOT.glob("mods/*/src/main/resources/assets/*/lang/en_us.json")):
        for key, name in read(path).items():
            kind, _, address = key.partition(".")
            if kind in {"block", "item"} and (item := address.replace(".", ":", 1)) in leads:
                known.setdefault(item, {"name": name})
    return {item: dict(hint=row["hint"], **known.get(item, {})) for item, row in leads.items()}


def book():
    services = read(DATA/'machine_services/main.json')
    yards = read(DATA/'service_yards/structures.json')
    fittings = read(DATA/'fittings/works.json')
    machines = []
    frames = frame_stock.frames()
    for path in sorted(ROOT.glob('mods/*/src/main/resources/data/*/exile/multiblocks/*.json')):
        data = frames[path.stem]
        form = data.get('form', {})
        group = form.get('group', path.stem)
        host = path.parents[2].name + ':' + group
        act = data.get('act',data.get('upgrades',{}).get('act'))
        caps = {name:v['cap'] for name,v in services['assemblies'].items()
                if any(host in services['groups'][g] for g in v['groups'])}
        yard = yards.get(host)
        if yard:
            assert yard['assembly'] in caps,host
            spec = services['assemblies'][yard['assembly']]
            yard = dict(pattern(yard), name=yard['name'], assembly=yard['assembly'],
                        kind=spec['kind'], value=spec['value'], cores=services['tiers'])
        mounts = fittings.get(host,{}).get('mounts',[])
        mounts = [dict(item,face=item['face'].title()) for item in mounts]
        for role,addon in data.get('addons',{}).items():
            mounts.append(dict(role=role, block=addon['blocks'],part=' / '.join(data['addon_slots']),face='Replace'))
        file = DATA/'bays'/path.name
        bays = []
        if file.exists():
            for role, bay in read(file).items():
                bays.append(dict(pattern(bay), role=role, act=bay.get('act', act), name=bay.get('name',role.title()), start=bay['start'],
                                 step=bay['step'], limit=bay['limit'], effect=bay['effect']))
        machines.append(dict(pattern(data),bays=bays,id=path.stem,host=host,act=act,caps=caps,yard=yard,
                             slots=data.get('upgrades',{}).get('slots'), formed=bool(form), mounts=mounts,
                             bank=data.get('properties', {}).get('bank'),
                             roles=form.get('parts',{}), job=form.get('process'), keep=form.get('keep',[])))
    assert {m['host'] for m in machines if not m['job'] and not m['bank']} == set(yards)
    return sorted(machines,key=lambda row:(row['act'],row['host'],row['total']))


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output',type=Path)
    args=parser.parse_args()
    rows=book()
    html=Path(__file__).with_name('build_book.html').read_text()
    def encoded(value):
        return json.dumps(value, separators=(',', ':')).replace('<', r'\u003c')
    args.output.write_text(html.replace('/*PLANS*/[]', encoded(rows)).replace('/*SOURCES*/{}', encoded(supplies())))
    print(len(rows),'layouts,',len({r['host'] for r in rows}),'families,',len({r['host'] for r in rows if r['yard']}),'optional structures')
