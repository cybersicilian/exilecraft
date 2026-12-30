"""Patch only the immutable source templates. Never remap player worlds or held items."""
import sys,hashlib,gzip
from functools import lru_cache
from snapshot import BASE,git
from inventory import ROOT,HERE,REF,json,collections
sys.path.insert(0,str(ROOT/'tools/structures'))
import nbt_patch as nbt
def replacements():
    choices={}
    for p in sorted(REF.glob('mods/**/wayworks/*.json')):
        for key,v in json.loads(p.read_bytes())['fallbacks'].items():
            if key.partition(':')[0] in ['dndecor','stoneworks','decocraft']:
                assert choices.setdefault(key,v)==v
    choices.update({
        'stoneworks:stone_pavers':'minecraft:stone_bricks',
        'stoneworks:sandstone_tiles':'minecraft:cut_sandstone',
        'stoneworks:sandstone_pavers':'minecraft:smooth_sandstone',
        'stoneworks:chiseled_calcite':'minecraft:calcite',
        'decocraft:round_sink_silver':'minecraft:cauldron',
        'decocraft:round_sink_gold':'minecraft:cauldron',
        'decocraft:kotatsu_red':'minecraft:red_wool'})
    return choices
@lru_cache(maxsize=4)
def templates(b,d):
    count=collections.Counter()
    if not b and not d:return {},count
    out={}; mapping=replacements()
    receipt=json.loads((HERE/'evidence/structures.json').read_bytes());index=receipt['hits']
    for name,ids in index.items():
        todo={k for k in ids if (d if k.startswith('decocraft:') else b)}
        if not todo: continue
        assert todo<=mapping.keys()
        raw=(ROOT/name).read_bytes()
        assert hashlib.sha256(raw).hexdigest()==receipt['sources'][name]
        t=nbt.Template(raw)
        assert t.root.get('palette') and t.encode()==t.payload
        before=t.size()
        affected={i:t.state(i)[0] for i in range(len(t.palette())) if t.state(i)[0] in todo}
        assert set(affected.values())==todo
        old={i:t.palette()[i] for i in affected}
        for block in t.blocks():
            idx=block.get('state').value
            if idx in affected:
                assert block.get('nbt') is None,(name,affected[idx])
                count[affected[idx]]+=1
        for i,k in affected.items():
            dst=mapping[k]
            props={'hanging':'true'} if dst=='minecraft:soul_lantern' else None
            t.set_state(i,dst,props)
        encoded=t.pack()
        modified=gzip.decompress(encoded) if t.gzipped else encoded
        assert modified==t.encode() and not any(k.encode() in modified for k in todo)
        for i,tag in old.items():t.palette()[i]=tag
        assert t.encode()==t.payload
        out[name]=encoded
    return out,count
if __name__=='__main__':
    out,counts=templates(True,True)
    print(len(out),'NBT templates round-trip, placements',sum(counts.values()),counts)
