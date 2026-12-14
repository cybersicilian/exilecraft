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


def audit(records,mods):
    wanted = {resource(o['definition']['start_pool']) for o in records
              if o['type']=='minecraft:jigsaw' and isinstance(o['definition'].get('start_pool'),str)
              and o['provider']=='external'}
    pools,templates=assets(mods,wanted)
    for item in records:
        route = classify(item['definition'],pools,templates) if item['provider']=='external' else item['provider']
        yield dict(id=item['id'],type=item['type'],provider=item['provider'],route=route,sets=item['sets'])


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
        if row['terraces'] and (record['route']=='direct candidate')!=row['direct']:
            issues.append(['route',*actual,record['route'],row['direct']])
    absent=sorted(set(expected)-{key[1:] for key in seen})
    return dict(memberships=len(seen),differences=issues,unobserved=absent,features=features)


def compare_save(records,world):
    """Overworld only. Piece counts are a falsification check, not visual evidence."""
    from check_town import read_chunks
    if not (world/'region').is_dir():
        raise ValueError('Expected a saved world with an Overworld region directory')
    routes = {row['id']:row['route'] for row in records}
    seen=Counter()
    issues=[]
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
                seen[key]+=1
                route=routes.get(key)
                if route in (None,'conditional (inactive)','disabled','unresolved','no data set'):
                    issues.append(['unexpected start',key,x,z])
                elif route=='direct candidate' and (len(pieces)!=1 or pieces[0].get('id')!='minecraft:jigsaw'):
                    issues.append(['unexpected layout',key,x,z,len(pieces)])
    direct={key:n for key,n in seen.items() if routes.get(key)=='direct candidate'}
    return dict(overworld_starts=sum(seen.values()),ids=len(seen),direct_starts=sum(direct.values()),
                direct_ids=len(direct),differences=issues,observed=seen)



def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('model',type=Path)
    parser.add_argument('mods',type=Path)
    parser.add_argument('--registry',type=Path)
    parser.add_argument('--world',type=Path)
    parser.add_argument('--list',action='store_true')
    args=parser.parse_args()
    records=list(map(json.loads,args.model.read_text().splitlines()))
    if not records or not any(args.mods.glob('*.jar')):
        parser.error('Supply a populated model and staged mod folder')
    report=list(audit(records,args.mods))
    if args.list:
        for row in report:
            print(json.dumps(row,sort_keys=True))
    else:
        print(json.dumps(Counter(r['route'] for r in report),sort_keys=True))
    failed=False
    if args.world:
        saved=compare_save(report,args.world)
        print(json.dumps(saved,sort_keys=True))
        failed=bool(saved['differences']) or not saved['overworld_starts']
    if args.registry:
        live=list(map(json.loads,args.registry.read_text().splitlines()))
        if not live:
            parser.error('Registry is empty')
        result=reconcile(report,live)
        print(json.dumps(result,sort_keys=True))
        failed |= bool(result['differences'] or result['unobserved'])
    return int(failed)


if __name__=='__main__':
    raise SystemExit(main())
