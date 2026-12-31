"""Generate construction stock, service-cap effects and build notes from the common installation catalogue.

python3 -B tools/multiblocks/installations.py --check [--mods /path/to/mods]
Use the installed jar check after updating a mod. To add a family, name its live recipe ids (including
mechanical mirrors), the symbol being wrapped and its existing ingredient first in stock. For a loader
structure, give the controller id and the number of subassemblies consumed on the first build.
"""
import argparse
from collections import Counter, defaultdict
import csv
import io
import fnmatch
import re
import json
import engineering
from pathlib import Path
import sys
import zipfile
from installation_models import DIALS, STYLES, meter, model

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
MAIN = ROOT/'mods/exile-core/src/main/resources'
DATA = MAIN/'data/exile_core'
ART = MAIN/'assets/exile_core'
SPECS = json.loads((ART/'installations.json').read_text())
LEVEL = [1,5,10,15,22,30,38,46,55,65,75]
# C is the original ingredient. One part replaces one occupied cell, preserving batch sizes.
GRIDS = [
    ['AC',' B'], ['ACA',' B '], ['ABA',' C '], [' A ','BCB',' A '],
    ['ABA',' C ',' A '], ['ABA',' C ','ABA'], ['ABA','BCB',' A '],
    ['ABA','BCB','B B'], ['ABA','BCB','ABA'], ['BAB','ACA','BAB'], ['ABA','BCB','ABA']
]
CAPS = {'speed':.25, 'efficiency':.20}


def title(value):
    return value.split(':')[-1].replace('_',' ').title()


def ingredient(value):
    return {'tag':value[1:]} if value.startswith('#') else {'item':value}


def recipe(plan):
    act = plan['act']
    station = 'stump' if act < 2 else ('engineering_bench' if act >= 5 and
               plan['skill'] == 'engineering' else 'workbench')
    path = 'working_part/'+station+'/installation_'+plan['part']
    stock = dict(zip('CAB',plan['stock'],strict=True))
    pattern = GRIDS[act]
    if 'included' in plan:
        pattern = [*pattern,plan['included']['row']]
    pattern = engineering.joinery(plan['part'], pattern, stock) if 'included' not in plan else pattern
    kind = engineering.serializer(pattern)
    return path, {'type':kind,'category':'building',
                  'pattern':pattern, 'key':{k:ingredient(v) for k,v in stock.items()},
                  'result':{'id':'exile_core:installation_'+plan['part'],'count':1}}


def outputs():
    skills = defaultdict(list)
    groups, caps = {}, {}
    mining = defaultdict(list)
    ledger = io.StringIO()
    rows = csv.writer(ledger,lineterminator='\n')
    rows.writerow('mod item name kind act gate station skill level change mechanism replaced_by notes'.split())
    doc = ['# Building modded installations','',
           'Hold Shift over a part or its construction block for setup advice. The table lists the stock for one crafting batch or one hologram build. Ordinary ingredients outside the fitted slot, machine walls, power, tier upgrades and operating supplies are additional. Each fitting recipe makes one block. A # marks interchangeable tagged materials.','',
           'For a service bonus, craft a spare of the listed part and fit it above a brass machine core. Point a Smart Observer into the controller between the core and machine. External caps leave the controller’s native addon faces free. The figures below are for brass. See [Machine services](machine-services.md) for higher grades.','',
           '| Act | Installation | Station and skill for stock | Fittings | Total stock in fittings | Setup |',
           '| ---: | --- | --- | --- | --- | --- |']
    for style in STYLES:
        yield ART/f'models/block/installation/{style}.json',model(style)
    for style in (*STYLES,*DIALS):
        yield ART/f'textures/block/installation/{style}.png',meter(style)
        yield ART/f'textures/block/installation/{style}.png.mcmeta',{'animation':{'frametime':4}}
    for p in sorted(SPECS,key=lambda p:(p['act'],p['name'])):
        act = p['act']
        note = p['note']
        if 'cores' in p:
            note = f"{p['cores']} × Machine Core. " + note
        if 'part' not in p:
            cost = (f"{p['amount']:,} mB of {title(p['fluid'])}" if 'fluid' in p else
                    'Add one '+title(p['extra']))
            doc.append(f"| {act} | {p['name']} | Native process | {cost} | — | {note} |")
            continue
        part,style = p['part'],p['style']
        name = 'installation_'+part
        path,data = recipe(p)
        skills[p['skill'],act].append('exile_core:'+path)
        yield DATA/f'recipe/{path}.json',data
        yield DATA/f'loot_table/blocks/{name}.json', {'type':'minecraft:block','pools':[
            {'rolls':1,'entries':[{'type':'minecraft:item','name':'exile_core:'+name}],
             'conditions':[{'condition':'minecraft:survives_explosion'}]}]}
        yield ART/f'blockstates/{name}.json', {'variants':{'':{'model':'exile_core:block/'+name}}}
        shell,rim,_ = STYLES[style]
        for material in (shell,rim):
            assert (ART/f'textures/formed/{material}.png').exists(), material
        dial = p.get('dial',style)
        assert dial in STYLES or dial in DIALS
        textures = {'shell':'exile_core:formed/'+shell,'rim':'exile_core:formed/'+rim,
                    'plate':'exile_core:block/mechanisms/'+name,
                    'meter':'exile_core:block/installation/'+dial,'particle':'exile_core:formed/'+shell}
        yield ART/f'models/block/{name}.json', {'parent':'exile_core:block/installation/'+style,'textures':textures}
        yield ART/f'models/item/{name}.json', {'parent':'exile_core:block/'+name}
        if 'cap' in p:
            groups[name] = sorted(set(p['recipes'].values()) | {p['also']})
            kind = p['cap']
            caps[name] = {'cap':'exile_core:'+name,'groups':[name],'kind':kind,'value':CAPS[kind]}
            note += f' Spare cap · +{CAPS[kind]:.0%} {kind}, also on {title(p["also"].removesuffix("_block"))}.'
        amount = p['count']
        counts = Counter()
        for key in ''.join(data['pattern']).replace(' ',''):
            counts[p['stock']['CAB'.index(key)]] += amount
        stock = ', '.join(f'{v} × `{k}`' for k,v in counts.items())
        station_id = path.split('/')[1]
        if station_id == 'stump':
            station_id = 'crafting_stump'
        station_id = engineering.station(part, station_id)
        station = title(station_id)
        skill = p['skill']
        item_id = 'exile_core:'+name
        mining['axe' if style=='timber' else 'pickaxe'].append(item_id)
        rows.writerow(['exile_core',item_id,title(part),'block',act,
                       f"{title(skill)} {LEVEL[act]} at the {station}",'exile:'+station_id,
                       skill,LEVEL[act],'recipe','datapack','',f"Build the {p['name']}."])
        doc.append(f"| {act} | {p['name']} | {station} · {title(p['skill'])} {LEVEL[act]} | "
                   f"{amount} × {title(part)} | {stock} | {note} |")
    yield ROOT/'docs/progression/ledger/installation-parts.csv',ledger.getvalue()
    for tool,items in mining.items():
        yield DATA/f'tags/block/installations/{tool}.json',{'values':sorted(items)}
    for (skill,act),ids in skills.items():
        yield DATA/f'exile/recipe_skills/installations/{skill}_{act}.json', {
            'skill':skill,'level':LEVEL[act],'recipes':ids}
    yield DATA/'exile/machine_services/installations.json',{'groups':groups,'assemblies':caps}
    yield ROOT/'docs/installation-costs.md','\n'.join(doc)+'\n'


def check_specs():
    ledger = {row['item']:row for path in (ROOT/'docs/progression/ledger').glob('*.csv')
              for row in csv.DictReader(path.open())}
    wildcards = sorted((key for key in ledger if '*' in key),key=len,reverse=True)

    def lookup(item):
        if item in ledger:
            return ledger[item]
        return next((ledger[key] for key in wildcards if fnmatch.fnmatchcase(item,key)),None)

    sources = {path.name:path for path in (ROOT/'mods/oritech/common/src/main/java').rglob('*Entity.java')}
    materials = json.loads((ART/'celestech_tables.json').read_text())['pack_materials']
    signatures = set()
    recipes, parts, hosts = set(), set(), set()
    for p in SPECS:
        if 'cores' in p:
            source = sources[p['source']].read_text()
            body = re.search(r'getCorePositions\(\) \{(.*?)\n    }',source,re.S)[1]
            assert len(re.findall(r'new Vec3i\(([^)]*)\)',body)) == p['cores'] > 0,p['name']
        if 'host' in p:
            assert p['host'] not in hosts and p['count'] in range(1,65)
            hosts.add(p['host'])
        else:
            assert p['recipes'] and not recipes.intersection(p['recipes'])
            recipes.update(p['recipes'])
        for target in ([p['host']] if 'host' in p else p['recipes'].values()):
            entry = lookup(target)
            assert entry and entry['change'] not in ('hide','cut','merge'),target
            if entry['act'].isdigit():
                assert int(entry['act']) >= p['act'],target
        if 'part' not in p:
            continue
        assert p['part'] not in parts
        parts.add(p['part'])
        if 'included' in p:
            # Pay for one full row per part at the bench in place of loose stock in the tray.
            charge = p['included']
            row = charge['row']
            path,_ = recipe(p)
            assert p.get('host') and path.startswith('working_part/engineering_bench/')
            assert len(row) == len(GRIDS[p['act']][0]) == 3 and len(set(row)) == 1
            assert materials[charge['item']] == p['stock']['CAB'.index(row[0])]
        grid = tuple(tuple(p['stock']['CAB'.index(c)] if c != ' ' else c for c in row)
                     for row in recipe(p)[1]['pattern'])
        assert grid not in signatures,p['part']
        signatures.update((grid,tuple(row[::-1] for row in grid)))
        for item in p['stock']:
            if item.startswith('#'):
                continue
            entry = lookup(item)
            assert entry and entry['change'] not in ('hide','cut','merge'),item
            if entry['act'].isdigit():
                assert int(entry['act']) <= p['act'],item
    print(len(SPECS),'plans,',len(parts),'unique parts,',len(recipes),'recipe bindings,',len(hosts),'loader bills')


def check_mods(mods):
    sys.path.insert(0,str(ROOT/'tools/progression'))
    import recipe_rules
    rules = recipe_rules.load()
    bindings = {k:(v,p) for p in SPECS for k,v in p.get('recipes',{}).items()}
    targets = {v for v,p in bindings.values()}
    namespaces = {i.split(':')[0] for i in targets}
    recipes, controllers = {}, set()
    for jar in mods.glob('*.jar'):
        with zipfile.ZipFile(jar) as z:
            for n in z.namelist():
                if n.startswith('assets/celestech/blockstates/') and n.endswith('.json'):
                    controllers.add('celestech:'+Path(n).stem)
                if not n.startswith('data/') or '/recipe/' not in n or not n.endswith('.json'):
                    continue
                ns,path = n[5:-5].split('/recipe/',1)
                if ns in namespaces:
                    try:
                        recipes[ns+':'+path] = json.loads(z.read(n))
                    except json.JSONDecodeError:
                        if ns+':'+path in bindings:
                            raise
    for root in [*ROOT.glob('mods/exile-*/src/main/resources/data'),ROOT/'datapacks/exile-progression/data']:
        for path in root.glob('*/recipe/**/*.json'):
            key = path.relative_to(root).as_posix()[:-5].replace('/recipe/',':')
            if key in bindings or key.split(':')[0] in namespaces:
                recipes[key] = json.loads(path.read_text())
    for p in SPECS:
        if 'host' in p:
            assert p['host'] in controllers,p['host']
    for rid,(target,p) in bindings.items():
        r = recipes[rid]
        assert not rules.removes(rid,r) and target in recipe_rules.result_ids(r),rid
        key = p['key']
        if key == 'fluid':
            assert r['fluid']['tag']==p['fluid'] and r['fluid']['amount'] < p['amount']
        elif key == '+':
            assert len(r['ingredients']) == p['slots'] < 9
        else:
            assert r.get('key',r)[key] == ingredient(p['stock'][0]),rid
            if key != 'catalyst':
                assert ''.join(r['pattern']).count(key) == p['count'],rid
    for rid,r in recipes.items():
        if rid in bindings or not targets.intersection(recipe_rules.result_ids(r)) or rules.removes(rid,r):
            continue
        # Two half-blocks restore one already-paid block.
        assert rid in {'immersiveengineering:crafting/'+x+'_from_slab'
                       for x in ('cokebrick','blastbrick','blastbrick_reinforced')},rid
    print('Installed controller ids, recipe costs, mirrors and removal rules passed')


def run():
    parser = argparse.ArgumentParser()
    parser.add_argument('--check',action='store_true')
    parser.add_argument('--mods',type=Path)
    args = parser.parse_args()
    check_specs()
    if args.mods:
        check_mods(args.mods)
    seen = set()
    for path,value in outputs():
        assert path not in seen,path
        seen.add(path)
        if not isinstance(value,bytes):
            value = (value if isinstance(value,str) else json.dumps(value,indent=2)+'\n').encode()
        if path.exists() and path.read_bytes()==value:
            continue
        if args.check:
            raise SystemExit('Stale installation output '+str(path))
        path.parent.mkdir(parents=True,exist_ok=True)
        path.write_bytes(value)
    print(len(seen),'generated resources checked' if args.check else 'resources generated')


if __name__ == '__main__':
    run()
