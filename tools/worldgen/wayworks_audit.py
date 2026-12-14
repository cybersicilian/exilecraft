"""Reconcile a structure_model.py --list inventory with real pools and a live world.

python3 -B tools/worldgen/wayworks_audit.py MODEL.jsonl MODS [--world WORLD] [--registry WORLD/wayworks-registry.jsonl] [--list]
Static eligibility is an estimate using the supplied mod jars, vanilla and repo
resources. Only the live registry includes data injected by mods. Direct plans
still need the pack's pools, templates and processors. Never infer it is safe
to uninstall a provider from an eligible or even a successfully placed start.
"""
import argparse
from collections import Counter, defaultdict
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile

from structure_spread import ROOT, lenient, vanilla_jar
sys.path.insert(0,str(Path(ROOT)/'tools/structures'))
from templates import read_nbt

POOL = re.compile(r'data/([^/]+)/worldgen/template_pool/(.+)\.json$')
TEMPLATE = re.compile(r'data/([^/]+)/structure/(.+)\.nbt$')


def resource(name):
    return name if ':' in name else 'minecraft:'+name


def terminal(data):
    root = read_nbt(data)
    palettes = root.get('palettes', [root.get('palette', [])])
    states = {block['state'] for block in root.get('blocks', [])}
    return bool(states and palettes) and all(
        0 <= i < len(palette) and palette[i]['Name'] != 'minecraft:jigsaw'
        for palette in palettes for i in states)


def assets(mods, wanted):
    """Read only pool JSON and NBT reached by a start. Flag ambiguous overrides."""
    pools, files = defaultdict(list), defaultdict(list)
    ranks={}
    def collect(path, name, read, local=None,rank=0):
        match = POOL.fullmatch(name)
        if match:
            key = ':'.join(match.groups())
            if key in wanted and rank>=ranks.get(key,-1):
                if rank>ranks.get(key,-1):
                    pools[key].clear()
                    ranks[key]=rank
                try:
                    pools[key].append(lenient(read().decode('utf-8-sig')))
                except (ValueError, UnicodeError):
                    pools[key].append(None)
        elif match := TEMPLATE.fullmatch(name):
            files[':'.join(match.groups())].append((path,local or name))

    vanilla = vanilla_jar(str(mods.parent))
    jars = ([Path(vanilla)] if vanilla else []) + sorted(mods.glob('*.jar'))
    for path in jars:
        with ZipFile(path) as archive:
            for name in archive.namelist():
                if name.startswith('data/'):
                    collect(path,name,lambda: archive.read(name))
    for rank,pattern in enumerate(('mods/*/src/main/resources/data','datapacks/*/data'),1):
        for root in sorted(Path(ROOT).glob(pattern)):
            for mask in ('*/worldgen/template_pool/**/*.json','*/structure/**/*.nbt'):
                for path in root.glob(mask):
                    collect(None,path.relative_to(root.parent).as_posix(),path.read_bytes,path,rank)

    wanted_files = {resource(item['element']['location']) for options in pools.values()
                    for pool in options if isinstance(pool,dict) for item in pool.get('elements',[])
                    if isinstance(item.get('element',{}).get('location'),str)}
    by_jar = defaultdict(list)
    for key in wanted_files:
        for path,name in files.get(key,[]):
            by_jar[path].append((key,name))
    answers = defaultdict(set)
    def evaluate(key,raw):
        try:
            answers[key].add(terminal(raw))
        except (OSError, EOFError, ValueError, IndexError, KeyError, TypeError):
            answers[key].add(None)
    for jar, entries in by_jar.items():
        if jar is None:
            for key,name in entries:
                evaluate(key,Path(name).read_bytes())
        else:
            with ZipFile(jar) as archive:
                for key,name in entries:
                    evaluate(key,archive.read(name))
    return pools,answers


def classify(spec,pools,templates):
    if spec.get('type')!='minecraft:jigsaw':
        return 'other builder'
    if spec.get('size',0)<=0 or spec.get('pool_aliases') or spec.get('start_jigsaw_name'):
        return 'special start'
    key = spec.get('start_pool')
    if not isinstance(key,str):
        return 'inline pool'
    variants = pools.get(resource(key),[])
    if not variants or not isinstance(variants[0],dict):
        return 'unresolved pool'
    if any(pool!=variants[0] for pool in variants):
        return 'pool conflict'
    entries=variants[0].get('elements',[])
    if not 0 < sum(e.get('weight',1) for e in entries) <= 64:
        return 'pool size'
    seen=False
    for item in entries:
        element=item['element']
        kind=element.get('element_type')
        if kind=='minecraft:empty_pool_element':
            continue
        if kind not in ('minecraft:single_pool_element','minecraft:legacy_single_pool_element'):
            return 'custom or compound'
        name=element.get('location')
        result=templates.get(resource(name)) if isinstance(name,str) else None
        if not result or None in result or len(result)>1:
            return 'unresolved template'
        if False in result:
            return 'connector or empty'
        seen=True
    return 'direct candidate' if seen else 'empty pool'


def layout_for(kind,reason):
    # "registered" still needs the provider's generation code. Every route
    # uses the original registry identity for references and locate.
    if kind!='minecraft:jigsaw':
        return 'registered'
    return 'direct' if reason=='direct candidate' else 'connected'


def custom_manifest(records):
    from custom_layouts import MANIFEST, profiles
    expected=profiles(records)
    actual=json.loads(MANIFEST.read_text())
    drift=sorted(key for key in actual.keys() | expected.keys() if actual.get(key)!=expected.get(key))
    if drift:
        raise ValueError(f'Custom layout manifest drift ({len(drift)} IDs): {drift[:5]}')
    return actual


def dispatch_trace(records,lines):
    # Registry coverage alone says nothing about whether the hook ran.
    expected={r['id']:r['layout'].split('/')[1] for r in records if (r.get('layout') or '').startswith('custom/')}
    attempted=set()
    differences=[]
    for line in lines:
        match=re.search(r'Wayworks layout attempted ([^ ]+) via ([^ ]+) at ',line)
        if not match:
            continue
        key,route=match.groups()
        if expected.get(key)!=route:
            differences.append([key,expected.get(key),route])
        else:
            attempted.add(key)
    return dict(attempted=len(attempted),unobserved=sorted(set(expected)-attempted),differences=differences)


def audit(records,mods,custom=False):
    plans=custom_manifest(records) if custom else {}
    wanted = {resource(o['definition']['start_pool']) for o in records
              if o['type']=='minecraft:jigsaw' and isinstance(o['definition'].get('start_pool'),str)
              and o['provider']=='external'}
    pools,templates=assets(mods,wanted)
    for item in records:
        route = classify(item['definition'],pools,templates) if item['provider']=='external' else item['provider']
        external=item['provider']=='external'
        layout=layout_for(item['type'],route) if external else None
        if item['id'] in plans:
            layout='custom/'+plans[item['id']]['layout']
            route='custom candidate'
        yield dict(id=item['id'],type=item['type'],provider=item['provider'],route=route,sets=item['sets'],
                   layout=layout,requires_builder=layout=='registered' if external else None)


def reconcile(records,live):
    expected = {(s['set'],r['id']):(r,s) for r in records for s in r['sets'] if not s['disabled']}
    seen=set()
    issues=[]
    features=[]
    for row in live:
        if 'feature' in row:
            features.append(row)
            continue
        key=(row['set'],row['id'])
        actual=(row['dimension'],*key)
        if actual in seen:
            issues.append(['repeated membership',*actual])
        seen.add(actual)
        if key not in expected:
            issues.append(['unexpected or disabled',*actual])
            continue
        record,group=expected[key]
        fields=dict(type=record['type'],weight=group['weight'],placement=group['placement'].get('type'))
        for field in ('spacing','separation'):
            if field in row:
                fields[field]=group['placement'].get(field)
        for field,expected_value in fields.items():
            if row.get(field)!=expected_value:
                issues.append([field,*actual,expected_value,row.get(field)])
        if 'scheduled' in row:
            if record.get('layout') and not row['scheduled']:
                issues.append(['unscheduled',*actual])
            elif record.get('layout') and row.get('layout')!=record['layout']:
                issues.append(['layout',*actual,record['layout'],row.get('layout')])
        elif row['terraces'] and (record['route']=='direct candidate')!=row['direct']:
            issues.append(['route',*actual,record['route'],row['direct']])
    absent=sorted(set(expected)-{key[1:] for key in seen})
    return dict(memberships=len(seen),differences=issues,unobserved=absent,features=features)


def saved_starts(world):
    """Yield valid starts in one dimension folder without loading block palettes."""
    from check_town import read_chunks
    if not (world/'region').is_dir():
        raise ValueError('Expected a saved dimension with a region directory')
    for path in sorted((world/'region').glob('r.*.*.mca')):
        _,rx,rz=path.stem.split('.')
        with path.open('rb') as f:
            index=f.read(4096)
        chunks=((int(rx)*32+i%32,int(rz)*32+i//32)
                for i in range(1024) if int.from_bytes(index[4*i:4*i+3],'big'))
        for (x,z),chunk in read_chunks(world,chunks,starts_only=True):
            for key,start in chunk.get('structures',{}).get('starts',{}).items():
                pieces=start.get('Children',[])
                if start.get('id')=='INVALID' or not pieces:
                    continue
                yield key,x,z,pieces


def dimensions(world):
    yield 'minecraft:overworld',world
    for path,key in [('DIM-1','the_nether'),('DIM1','the_end')]:
        if (world/path/'region').is_dir():
            yield 'minecraft:'+key,world/path
    for path in sorted((world/'dimensions').glob('*/**/region')):
        parts=path.parent.relative_to(world/'dimensions').parts
        if len(parts)>=2 and path.is_dir():
            yield parts[0]+':'+'/'.join(parts[1:]),path.parent


def compare_save(records,world,custom=False):
    """Piece counts are a falsification check. They cannot establish visual parity."""
    routes={row['id']:row['route'] for row in records}
    plans={row['id']:row.get('layout') for row in records}
    seen=Counter()
    issues=[]
    from custom_layouts import MANIFEST
    specs=json.loads(MANIFEST.read_text()) if custom else {}
    counts=Counter()
    worlds=dimensions(world) if custom else [('minecraft:overworld',world)]
    for dimension,path in worlds:
        for key,x,z,pieces in saved_starts(path):
            seen[key]+=1
            counts[dimension]+=1
            route=routes.get(key)
            if route in (None,'conditional (inactive)','disabled','unresolved','no data set'):
                issues.append(['unexpected start',key,dimension,x,z])
            elif ((route=='direct candidate' and len(pieces)!=1)
                  or (plans.get(key) in ('direct','connected','custom/pool','custom/wing')
                      and any(p.get('id')!='minecraft:jigsaw' for p in pieces))):
                issues.append(['unexpected layout',key,dimension,x,z,len(pieces)])
            terminal=specs.get(key,{}).get('terminal')
            if terminal:
                expected=key.split(':')[0]+':'+terminal
                rooms=[p.get('pool_element',{}).get('location') for p in pieces]
                if not any(isinstance(s,str) and (s==expected or s.startswith(expected+'_')) for s in rooms):
                    issues.append(['missing chamber',key,dimension,x,z,expected])
    layouts=Counter()
    for key,n in seen.items():
        if plans.get(key):
            layouts[plans[key]]+=n
    direct={key:n for key,n in seen.items() if routes.get(key)=='direct candidate'}
    return dict(overworld_starts=counts['minecraft:overworld'],by_dimension=counts,
                custom_unobserved=sorted(specs.keys()-seen.keys()),ids=len(seen),direct_starts=sum(direct.values()),
                direct_ids=len(direct),external_layouts=layouts,differences=issues,observed=seen)



def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('model',type=Path)
    parser.add_argument('mods',type=Path)
    parser.add_argument('--registry',type=Path)
    parser.add_argument('--world',type=Path)
    parser.add_argument('--list',action='store_true')
    parser.add_argument('--custom',action='store_true',help='Expect the opt-in custom layout manifest')
    parser.add_argument('--trace',type=Path,help='Log from a run with custom layouts and audit enabled')
    args=parser.parse_args()
    if args.trace and not args.custom:
        parser.error('--trace requires --custom')
    records=list(map(json.loads,args.model.read_text().splitlines()))
    if not records or not any(args.mods.glob('*.jar')):
        parser.error('Supply a populated model and staged mod folder')
    report=list(audit(records,args.mods,args.custom))
    if args.list:
        for row in report:
            print(json.dumps(row,sort_keys=True))
    else:
        print(json.dumps(Counter(r['route'] for r in report),sort_keys=True))
        print(json.dumps(dict(external_layouts=Counter(r['layout'] for r in report if r['layout']),
                              registered_types=Counter(r['type'] for r in report if r['requires_builder'])),
                         sort_keys=True))
    failed=False
    if args.world:
        saved=compare_save(report,args.world,args.custom)
        print(json.dumps(saved,sort_keys=True))
        failed=bool(saved['differences']) or not saved['overworld_starts']
        if args.trace and saved['custom_unobserved']:
            failed=True
    if args.trace:
        with args.trace.open(errors='replace') as log:
            trace=dispatch_trace(report,log)
        print(json.dumps(trace,sort_keys=True))
        failed |= bool(trace['differences'] or trace['unobserved'] or not trace['attempted'])
    if args.registry:
        live=list(map(json.loads,args.registry.read_text().splitlines()))
        if not live:
            parser.error('Registry is empty')
        if not any('scheduled' in row for row in live):
            parser.error('Registry predates the Wayworks scheduler. Capture a new registry.')
        result=reconcile(report,live)
        print(json.dumps(result,sort_keys=True))
        failed |= bool(result['differences'] or result['unobserved'])
    return int(failed)


if __name__=='__main__':
    raise SystemExit(main())
