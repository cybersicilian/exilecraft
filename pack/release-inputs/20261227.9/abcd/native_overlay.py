"""Only the fresh-world C projection receives this replacement for a higher-priority pack tag."""
from paired import *
def plan(data):
    key='burnt/tags/block/burnt_leaves_stick.json'
    old=load(PACK+key)
    known={s[7:-5].replace('/blockstates/',':') for s in data if s.startswith('assets/burnt/blockstates/')}
    assert old['replace']
    retained=[s for s in old['values'] if isinstance(s,str) and (s.startswith('minecraft:') or s in known)]
    for entry in old['values']:
        if isinstance(entry,dict):assert not entry['required'] and entry['id'].startswith('burnt_dt:')
    retained=sorted(set(retained)|{'burnt:burnt_log','burnt:smoldering_log','burnt:smoldering_branch','burnt:burnt_branch'})
    assert all(s.startswith('minecraft:') or s in known for s in retained)
    cleaned=dict(replace=True,values=retained)
    changed={PACK+key:dict(before=sha((REF/(PACK+key)).read_bytes()),after=sha(encode(cleaned)),contents=cleaned)}
    (HERE/'evidence/native-overlay.json').write_bytes(encode(dict(launchable=False,arms=['C','ABC','ABCD'],changes=changed)))
    print('PASS C-only leaf support tag',len(old['values']),'to',len(retained),'valid keys on both sides')
def add(data):
    for k,model in [('door','dark_oak_door_bottom_left'),('trapdoor','dark_oak_trapdoor_bottom')]:
        data['assets/burnt/blockstates/smoldering_'+k+'.json']=encode({'variants':{'':{'model':'minecraft:block/'+model}}})
    mapped=load(PACK+'burnt/burn_mappings/exile_vanilla_species.json')['mappings']
    assert len(mapped)==24
    for r in mapped:
        assert 'assets/burnt/blockstates/'+r['to'][6:]+'.json' in data
    data['data/exile_core/tags/entity_type/projectiles/guns.json']=encode(dict(values=['cgs:trial_round']))
    data['data/burnt/tags/block/burning_logs.json']=encode(dict(values=['burnt:smoldering_log','burnt:smoldering_branch']))
    data['data/burnt/tags/block/active_fire.json']=encode(dict(values=sorted({r['to'] for r in mapped}|{'burnt:smoldering_planks','burnt:smoldering_grass'})))
    print('PASS 24 generic burn mappings, native projectile class tag, cooking heat tags')
    plan(data)
def materialize(folder):
    if folder.exists():raise FileExistsError('use a new private scratch directory')
    spec=json.loads((HERE/'evidence/native-overlay.json').read_bytes())
    for rel,row in spec['changes'].items():
        assert rel==PACK+'burnt/tags/block/burnt_leaves_stick.json'
        assert sha((REF/rel).read_bytes())==row['before'] and sha(encode(row['contents']))==row['after']
    folder.mkdir()
    for rel,row in spec['changes'].items():
        p=folder/rel;p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(encode(row['contents']))
        assert sha(p.read_bytes())==row['after']
if __name__=='__main__':materialize(Path(sys.argv[1]))
