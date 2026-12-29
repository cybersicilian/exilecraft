"""Construct disposable source overlays. No installation, loader, account, world or network access."""
from inventory import *
from pathlib import Path
import re, tempfile, fnmatch, csv, sys
from copy import deepcopy
from collections import Counter
from hashlib import sha256
from functools import lru_cache
CORE='mods/exile-core/src/main/resources/data/exile_core/exile/'
PACK='datapacks/exile-progression/data/'
INV=json.loads((HERE/'evidence/inventory.json').read_text())['files']
NS=['createcasing','dndecor','createframed','stoneworks']
def load(path): return json.loads((REF/path).read_text())
def encode(obj): return (json.dumps(obj,indent=2,ensure_ascii=False)+'\n').encode()
def sha(b): return sha256(b).hexdigest()
def get_prior():
    # Use the original precedence and reason predicate. Never activate the pruning tracks.
    path=Path(os.environ.get('EARLIER',HERE.parents[2]/'how/work/direct7'))
    sys.path.insert(0,str(path))
    from reconcile import selected,fingerprint
    cuts=load('pack/config/exile_compat/unload.json')
    cut={ns+':'+i for ns,keys in cuts['cut'].items() for i in keys}-set(cuts['keep'])
    hidden={i if isinstance(i,str) else i['id'] for i in load(PACK+'c/tags/item/hidden_from_recipe_viewers.json')['values']}-cut
    winners={}
    for file in ['food','decor']:
        with (REF/('docs/progression/ledger/'+file+'.csv')).open() as fp:
            for r in csv.DictReader(fp):
                pat=r['item']
                if pat.partition(':')[0] in {'mcwfurnitures','displaydelight','dndecor','createframed','stoneworks','create'}:
                    for key in fnmatch.filter(hidden,pat): winners[key]=r
    a=set(json.loads((path/'cuts/candidates-a.json').read_text()))
    b={i for i,r in winners.items() if selected(r)}
    assert fingerprint(a)=='5a885bf0a990db57bfc71d3f99389bc161d83439575c20bf00a6f7707e08c59f'
    assert fingerprint(b)=='922ed1f38a152474e03a9b0dcaa521d4dfd40a4a847d83d3b2a133cf07442e4f'
    return [Counter(k.partition(':')[0] for k in ids) for ids in (a,b)]
def restore():
    swaps=load(CORE+'structure_rewrites/ledger.json')['swaps']
    targets={v:k for k,v in swaps.items() if (k.startswith('goety:') and v.startswith('stoneworks:'))
             or (k.startswith('quark:') and v.startswith('createframed:'))}
    assert len(targets)==41
    for old,new in targets.items():
        assert new in INV[new.partition(':')[0]]['blocks']
        assert old in INV['stoneworks' if old.startswith('stoneworks:') else 'create-framed']['blocks']
    return targets
RESTORE=restore()
RESUME=set(RESTORE.values())
def proposals():
    kin={}
    for s in B[:2]:
        for id in INV[s]['blocks']:
            key=id.split(':')[1]
            if 'automatic_clutch' in key or 'configurable_gearbox' in key:continue
            suffixes="""adjustable_chain_gearshift chain_conveyor deployer encased_chain_drive mechanical_drill
                mechanical_harvester mechanical_plough mechanical_roller mechanical_saw portable_fluid_interface
                portable_storage_interface gearshift mixer press fluid_valve hose_pulley item_drain spout
                steam_whistle valve_handle smart_fluid_pipe glass_fluid_pipe encased_fluid_pipe fluid_pipe
                crushing_wheel millstone encased_fan depot gearbox fluid_tank steam_engine flywheel
                display_board mechanical_pump clutch large_cogwheel cogwheel shaft""".split()
            if 'large_industrial_cogwheel' in key:key=key.replace('large_industrial_cogwheel','large_cogwheel')
            for suffix in suffixes:
                if not key.endswith('_'+suffix):continue
                base={'press':'mechanical_press','mixer':'mechanical_mixer','valve_handle':'copper_valve_handle'}.get(suffix,suffix)
                if suffix in ('large_cogwheel','cogwheel','shaft') and '_encased_' in key:
                    base=('brass' if key.startswith('brass_') else 'andesite')+'_encased_'+suffix
                dst='create:'+base
                if dst in INV['create']['blocks']:kin[id]=dst
                break
    return kin
KIN=proposals()
@lru_cache(maxsize=1)
def inputs():
    paths=[]
    for root in ['mods','datapacks']:
        for p in sorted((REF/root).rglob('*.json')):
            path=p.relative_to(REF).as_posix()
            text=p.read_text()
            if any(k+':' in text or '/'+k+'/' in path for k in NS+['decocraft']) or path.endswith(
             ('/progression/goety.json','/progression/quark.json','/recipe_rules/ledger_cuts.json','/recipe_rules/pillars_arcana.json')):
                paths.append((path,json.loads(text)))
    return paths
def project(b,d):
    drop=set((NS if b else [])+(['decocraft'] if d else []))
    from bridge import retained
    kept=retained() if b else set()
    restore=RESTORE if b else {}
    recovered=set(restore.values())
    def gone(k):
        return isinstance(k,str) and k.lstrip('#').partition(':')[0] in drop and k not in kept
    def clean(x):
        if isinstance(x,dict):
            if any(gone(x.get(k)) for k in ['item','id','block']): return None
            return {k:o for k,v in x.items() if not gone(k) and (o:=clean(v)) is not None}
        if isinstance(x,list): return [o for v in x if (o:=clean(v)) is not None]
        return None if gone(x) else x
    out={}; deleted=[]; summary=Counter()
    for p,orig in inputs():
        if p.startswith(PACK) and p[len(PACK):].split('/')[0] in drop:
            if b and '/createframed/recipe/dye_blowing/' in p and p.endswith('/package.json'):
                assert all(i in kept for i in re.findall(r'createframed:[a-z_]+',json.dumps(orig)))
                summary['packageDyes']+=1
                continue
            deleted.append(p); continue
        x=deepcopy(orig)
        if '/wayworks/' in p:
            # These are missing-block defaults, not dependencies. Retain the fallback map.
            if d:
                fall=x['fallbacks']
                summary['wayworksDefaults']+=sum(gone(k) for k in fall)
                assert not any(gone(v) for v in fall.values())
            continue
        if '/recipe_rules/' in p:
            if b and p.endswith('pillars_arcana.json'):
                old=x['remove']
                x['remove']=[i for i in old if not i.startswith('goety:end/')]
                summary['restoredGoetyRecipes']=len(old)-len(x['remove'])
            if b and 'remove_outputs' in x:
                x['remove_outputs']=[i for i in x['remove_outputs'] if i not in recovered]
            x=clean(x)
        elif p.endswith('/hidden_from_recipe_viewers.json'):
            x['values']=[v for v in x['values'] if (v if isinstance(v,str) else v['id']) not in recovered]
            x=clean(x)
        elif '/progression/' in p and 'entries' in x:
            for e in x['entries']:
                if e['id'] in recovered:
                    e['change']='keep';summary['restoredProgression']+=1
            x=clean(x)
        elif '/road_surfaces/' in p and b:
            for k,v in x['surfaces'].items():
                if gone(v):
                    x['surfaces'][k]='mcwpaths:stone_flagstone'
                    summary['roadVariantsLost']+=1
        elif '/swaps/' in p or 'swaps' in x:
            x['swaps']={k:v for k,v in x['swaps'].items() if not gone(k) and not gone(v)}
        elif '/loot_table/' in p or '/recipe/' in p or '/block_growths/' in p:
            if not any(ns+':' in json.dumps(x) for ns in drop): continue
            if '/goety/' in p or '/quark/' in p:
                def swap(o):
                    if isinstance(o,dict): return {k:swap(v) for k,v in o.items()}
                    if isinstance(o,list): return list(map(swap,o))
                    if gone(o): return restore[o]
                    return o
                x=swap(x);summary['restoredLootOrRecipe']+=1
            else:
                # Drop only the private override, allowing the surviving mod's original to win.
                deleted.append(p);continue
        elif '/decor_palettes/' in p:
            x=clean(x)
            for name,choices in orig['roles'].items():
                if isinstance(choices,list) and len(choices)!=len(x['roles'][name]):
                    assert any(isinstance(v,dict) and v.get('fallback') for v in x['roles'][name])
                    summary['fallbackRoles']+=1
        elif '/families/' in p:
            x=clean(x)
            assert x['families']['wood']==orig['families']['wood']
        else: x=clean(x)
        if x!=orig: out[p]=encode(x)
    if b:
        assert CORE+'furniture/dndecor.json' not in out
        summary['scoreRowsHeld']=49
        summary['bridgeIds']=len(kept)
        assert summary['restoredProgression']==41 and summary['restoredLootOrRecipe']==45
        cfg='pack/config/quark-common.toml'
        old=(REF/cfg).read_text()
        assert old.count('"Framed Glass" = false')==1
        out[cfg]=old.replace('"Framed Glass" = false','"Framed Glass" = true').encode()
        # An explicit Act 8 source for the original cobble used in smelting and shaped recipes.
        out[PACK+'exile_core/recipe/trial/cobble_end.json']=encode(dict(type='minecraft:stonecutting',
                ingredient={'item':'minecraft:end_stone'},result={'id':'goety:cobbled_end_stone','count':1}))
        for id in recovered:
            if not id.startswith('quark:'): continue
            name=id.split(':')[1]; color=name.split('_framed')[0]
            src='create:framed_glass'+('_pane' if name.endswith('_pane') else '')
            out[PACK+'exile_core/recipe/trial/'+name+'.json']=encode(dict(type='minecraft:crafting_shapeless',
                    ingredients=[{'item':src},{'item':'minecraft:'+color+'_dye'}],result={'id':id,'count':1}))
        cfg='pack/config/exile_compat/unload.json'
        unload=load(cfg);assert unload['enabled']==[]
        for k,ids in unload['cut'].items():unload['cut'][k]=[i for i in ids if k+':'+i not in recovered]
        out[cfg]=encode(unload)
    return out,deleted,summary
def paired(name,outdir):
    if name not in ['control','A','B','C','D','ABC','ABCD','repeat']: raise ValueError(name)
    b,d='B' in name,'D' in name
    excluded=(B if b else [])+(D if d else [])
    assert not lost(INV,excluded)
    assert all(PINS[k]['side']=='both' for k in excluded)
    out,deleted,stats=project(b,d)
    if excluded:
        idx=(REF/'pack/index.toml').read_text()
        head,*files=idx.split('[[files]]')
        for slug in excluded:
            entry='mods/'+slug+'.pw.toml'
            deleted.append('pack/'+entry)
            assert idx.count('file = "'+entry+'"')==1
            files=[part for part in files if 'file = "'+entry+'"' not in part]
        idx='[[files]]'.join([head,*files])
        for path,raw in list(out.items()):
            if path.startswith('pack/'):
                old=sha((REF/path).read_bytes())
                assert idx.count(old)==1
                idx=idx.replace(old,sha(raw))
        out['pack/index.toml']=idx.encode()
        pack=(REF/'pack/pack.toml').read_text()
        previous=tomllib.loads(pack)['index']['hash']
        assert previous==sha((REF/'pack/index.toml').read_bytes())
        out['pack/pack.toml']=pack.replace(previous,sha(idx.encode())).encode()
        for file in tomllib.loads(idx)['files']:
            p='pack/'+file['file']
            assert p not in deleted and file['hash']==sha(out[p] if p in out else (REF/p).read_bytes()),p
    from templates_trial import templates
    nbt,counts=templates(b,d)
    out.update(nbt)
    stats.update(nbtTemplates=len(nbt),placedBlocks=sum(counts.values()))
    from bridge import retained
    permitted=retained() if b else set()
    for path,raw in inputs():
        if path in deleted or '/wayworks/' in path:continue
        text=out.get(path,encode(raw)).decode()
        for ns in ((NS if b else [])+(['decocraft'] if d else [])):
            unresolved=set(re.findall(r'"#?('+ns+r':[a-z0-9_./]+)',text))-permitted
            assert not unresolved,(path,unresolved)
    receipt=dict(name=name,base=(HERE/'BASE').read_text().strip(),clientExcluded=excluded,serverExcluded=excluded,
        presentation='A' in name,keepOriginals=C,requiresNativeParity='C' in name,launchable=False,
        omittedFromFreshCopy=sorted(deleted),changes={p:sha(v) for p,v in out.items()},stats=stats)
    outdir.mkdir()
    for p,v in out.items():
        dest=outdir/p; dest.parent.mkdir(parents=True,exist_ok=True);dest.write_bytes(v)
    (outdir/'plan.json').write_bytes(encode(receipt))
    return receipt
def verify():
    prior=get_prior()
    print('Earlier tracks',prior)
    stats={}
    for mod in ['decocraft','dndecor']:
        rows=load(CORE+'furniture/'+mod+'.json')
        stats[mod]=dict(count=len(rows),categories=Counter(v['category'] for v in rows.values()),
                        nominalValue=sum(v['value'] for v in rows.values()))
    print('Scoring',stats)
    from bridge import groups
    packages=sorted(groups()['PARCELS'])
    assert not set(packages)&(RESTORE.keys()|KIN.keys())
    print('Retained package IDs',len(packages),'kinetic candidates',len(KIN))
    (HERE/'evidence/mappings.json').write_bytes(encode(dict(scoring=stats,registeredPackages=packages,restored=RESTORE,
        reviewOnly=KIN,earlierTracks=prior)))
    from templates_trial import replacements,templates
    _,counts=templates(True,True)
    (HERE/'evidence/template-mappings.json').write_bytes(encode({k:dict(places=v,destination=replacements()[k]) for k,v in sorted(counts.items())}))
    with tempfile.TemporaryDirectory(dir=HERE.parent) as tmp:
        path=Path(tmp)
        runs={}
        for name in ['control','A','B','C','D','ABC','ABCD','repeat']:
            r=runs[name]=paired(name,path/name)
            print(name,len(r['changes']),len(r['omittedFromFreshCopy']),dict(r['stats']))
            assert not set(AUDIT+C)&set(r['clientExcluded'])
            assert ('decocraft' in r['clientExcluded'])==('D' in name)
        assert runs['ABC']['changes']==runs['B']['changes']
        assert not runs['repeat']['changes'] and not runs['control']['omittedFromFreshCopy']
        (HERE/'evidence/plans.json').write_bytes(encode(runs))
if __name__=='__main__':
    if not __debug__: raise RuntimeError('Checks required')
    if len(sys.argv)==1:verify()
    elif len(sys.argv)==3:
        print(paired(sys.argv[1],Path(sys.argv[2]))['stats'])
    else:raise ValueError('Use NAME NEW_EMPTY_OUTPUT_PATH')
