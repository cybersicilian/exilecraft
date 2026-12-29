"""In-memory compatibility review only. Never reads or rewrites a save.
Original providers remain the only accepted route for pre-existing data.
"""
from compat import *
from dataclasses import dataclass
from struct import pack

@dataclass(frozen=True)
class Change:
    source: str
    destination: str
    before: str
    after: str

def preview_state(raw,rows,selectors):
    entry=unpack(raw)
    if [k for k,t in entry]!=[b'Name',b'Properties']:raise ValueError('attached data')
    name,fields=entry.get('Name'),entry.get('Properties')
    if name.type!=nbt.STRING or fields.type!=nbt.COMPOUND:raise ValueError('bad state')
    key=nbt.text(name.value)
    dst=rows.get(key)
    if not dst or dst in rows:raise ValueError('missing or chained')
    pairs=tuple(sorted(nbt.text(k)+'='+nbt.text(t.value) for k,t in fields.value if t.type==nbt.STRING))
    if not pairs or len(pairs)!=len(fields.value) or pairs not in selectors[key]:raise ValueError('no shared selectors')
    entry.put('Name',nbt.string(dst))
    result=packed(entry)
    return result,Change(key,dst,sha(raw),sha(result))

def undo(raw,tx):
    if sha(raw)!=tx.after or KIN.get(tx.source)!=tx.destination:raise ValueError('edited target')
    n=unpack(raw);n.put('Name',nbt.string(tx.source));out=packed(n)
    if sha(out)!=tx.before:raise ValueError('wrong source')
    return out

def decision(*,fresh,private,paired,providers,expected,confirmed):
    if not (fresh is True and private is True and paired is True):return 'originals'
    if not expected or len(providers)!=2 or any(p!=expected for p in providers):return 'originals'
    if confirmed is not True:return 'hold'
    return 'eligible for operator review'

def check_names():
    # CONSTANT_Utf8 entries in the exact registration classes. Asset paths alone over-count.
    def entries(slug,stem):
        with zipfile.ZipFile(locate(slug)) as jar:
            return jar.read(next(p for p in jar.namelist() if p.endswith('/'+stem+'.class')))
    def has(raw,key):
        return b'\x01'+pack('>H',len(key))+key.encode() in raw
    blocks=entries('burnt-basic','BurntModBlocks')
    items=entries('burnt-basic','BurntModItems')
    ledger=json.loads((HERE/'evidence/compat.json').read_bytes())['ledger']
    aliases=[]
    for key,status in ledger.items():
        if not key.startswith('burnt:'):continue
        name=key[6:];registered=has(items,name) or has(blocks,name)
        if registered:assert status=='C fixture',(key,status)
        else:aliases.append(key)
    assert len(aliases)==6,aliases
    fields={'ntgl':{'NtglComponents':'ammo ammo_count attachments fuel ignore_ammo weapon_component chassis_component fire_mode throw_mode'},
            'cgs':{'CgsComponents':'cock','CgsBlocks':'guano_block'},
            'create-design-n-decor':{'DnDecorBETypes':'stepped_lever breaker_switch text_plate dyed_container flywheel',
                'BreakerSwitchBE':'State ChangeTimer','SteppedLeverBE':'State ChangeTimer'},
            'voltaic':{'ComponentInventory':'machineinventory','ComponentElectrodynamic':'joules',
                       'GenericTile':'propertydata','ComponentProcessor':'operatingTicks'}}
    for slug,records in fields.items():
        for stem,keys in records.items():
            raw=entries(slug,stem)
            for key in keys.split():assert has(raw,key),(slug,stem,key)
    return aliases,fields

def review():
    aliases,fields=check_names()
    shared={};cases=0;reject=0;counts={}
    with zipfile.ZipFile(locate('create')) as jar:
        target={dst:signature(jar,dst) for dst in set(KIN.values())}
    for slug in B[:2]:
        with zipfile.ZipFile(locate(slug)) as jar:
            for key in set(KIN).intersection(INV[slug]['blocks']):
                shared[key]=signature(jar,key)&target[KIN[key]]
    for key,dst in sorted(KIN.items()):
        counts[key]=len(shared[key])
        for selectors in sorted(shared[key]) or [()]:
            props=compound(**{k:nbt.string(value) for k,value in (s.split('=',1) for s in selectors)})
            row=compound(Name=nbt.string(key),Properties=nbt.Tag(nbt.COMPOUND,props))
            raw=packed(row)
            if selectors:
                changed,tx=preview_state(raw,KIN,shared)
                assert undo(changed,tx)==raw and unpack(changed).get('Properties')==row.get('Properties')
                cases+=1
                try:undo(changed+b'!',tx)
                except ValueError:reject+=1
                else:raise AssertionError('accepted edited state')
            else:
                try:preview_state(raw,KIN,shared)
                except ValueError:reject+=1
                else:raise AssertionError('empty evidence')
            row.put('block_entity',nbt.Tag(nbt.COMPOUND,compound(Items=nbt.Tag(nbt.LIST,(nbt.COMPOUND,[])),
                Controller=nbt.Tag(nbt.LONG,2**40+1))))
            try:preview_state(packed(row),KIN,shared)
            except ValueError:reject+=1
            else:raise AssertionError('accepted linked state')
    assert len(counts)==len(KIN)
    providers=json.loads((HERE/'evidence/providers.json').read_bytes())
    from itertools import product
    tests=0
    for b,c,d,confirmed,mismatch in product([True,False],repeat=5):
        expected=providers['projections']['ABC']['clientProviders']
        assert expected==providers['projections']['ABC']['serverProviders'] and len(expected)==7
        pair=[expected,{} if mismatch else expected]
        result=decision(fresh=b,private=c,paired=d,confirmed=confirmed,providers=pair,expected=expected)
        assert (result=='originals')==(not b or not c or not d or mismatch)
        assert (result=='eligible for operator review')==(b and c and d and confirmed and not mismatch)
        tests+=1
    result=dict(allowMigration=False,existingWorld='original providers',release='hold',fields=fields,
        unregisteredBurntModelNames=sorted(aliases),selectorCases=cases,rejections=reject,policyCases=tests,
        counts=counts,legacyTreeKeysRequiringOriginals=sorted(INV['burnt-dynamic-trees']['blocks']))
    (HERE/'evidence/save-policy.json').write_bytes(encode(result))
    print('PASS',cases,'typed palette inverses,',reject,'edited, linked or unsupported inputs rejected,',tests,'routing checks')
    print('PASS pinned component fields and six non-registration names, existing worlds always retain original providers')
if __name__=='__main__':review()
