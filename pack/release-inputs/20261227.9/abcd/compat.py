"""Offline-only typed fixtures. No save paths, level loaders or editing of player data."""
from bridge import *
from templates_trial import nbt
import io

def packed(compound):
    body=[]
    nbt._write(body,nbt.COMPOUND,compound)
    return b''.join(body)

def unpack(raw):
    f=io.BytesIO(raw)
    root=nbt._read(f,nbt.COMPOUND)
    if f.read(1) or packed(root)!=raw:raise ValueError("ambiguous tag stream")
    return root

def compound(**items):
    c=nbt.Compound()
    for name,tag in items.items():c.put(name,tag)
    return c

def preview(raw,styles):
    # Review alternate styles for a single, closed box, without recrafting or unpacking.
    stack=unpack(raw)
    names=[k for k,v in stack]
    if len(names)!=len(set(names)) or stack.get('count')!=nbt.Tag(nbt.INT,1):raise ValueError('stack')
    if not stack.get('id') or stack.get('id').type!=nbt.STRING:raise ValueError('missing item')
    name=nbt.text(stack.get('id').value)
    if name not in styles:raise ValueError('inactive package style')
    w,h,offset=styles[name]
    key=f'create:cardboard_package_{w}x{h}'
    if key not in INV['create']['items']:raise ValueError('unsupported shape')
    # The actual B bridge preserves the original key. This separate fallback may lose colour.
    parts=stack.get('components')
    if not parts or parts.type!=nbt.COMPOUND:raise ValueError('missing components')
    if any(k.startswith((b'ntgl:',b'createframed:',b'voltaic:')) for k,v in parts.value):
        raise ValueError('old codec')
    stack.put('id',nbt.string(key))
    result=packed(stack)
    return result,(name,sha(result),sha(raw))

def inverse(raw,transaction):
    key,current,initial=transaction
    if sha(raw)!=current:raise ValueError('edited package')
    c=unpack(raw);c.put('id',nbt.string(key))
    out=packed(c)
    if sha(out)!=initial:raise ValueError('incorrect rollback')
    return out

def parcels():
    styles=json.loads((HERE/'evidence/decor.json').read_bytes())['styles']
    assert set(styles)==groups()['PARCELS']
    checks=0
    for key in sorted(styles):
        for count in range(10):
            slots=[compound(id=nbt.string('minecraft:map'),count=nbt.Tag(nbt.INT,i+1),
                slot=nbt.Tag(nbt.BYTE,i)) for i in range(count)]
            data=compound(**{'create:package_contents':nbt.Tag(nbt.LIST,(nbt.COMPOUND,slots)),
                'create:package_address':nbt.string('Depot 🛠 A\x00B'),
                'create:package_order_data':nbt.Tag(nbt.COMPOUND,compound(order=nbt.Tag(nbt.LONG,2**48+7))),
                'minecraft:custom_data':nbt.Tag(nbt.COMPOUND,compound(flags=nbt.Tag(nbt.BYTES,b'\x8f\x00')))})
            original=packed(compound(id=nbt.string(key),count=nbt.Tag(nbt.INT,1),components=nbt.Tag(nbt.COMPOUND,data)))
            alt,receipt=preview(original,styles)
            assert unpack(alt).get('components').value==data and inverse(alt,receipt)==original
            for fail,args in [(inverse,(alt+b'!',receipt)),(preview,(alt,styles)),(preview,(original+b'!',styles))]:
                try:fail(*args)
                except ValueError:pass
                else:raise AssertionError("unsafe inverse")
            checks+=1
    return checks

def signature(jar,key):
    path='assets/'+key.replace(':','/blockstates/')+'.json'
    variants=json.loads(jar.read(path)).get('variants',{})
    return {tuple(sorted(k.split(','))) for k in variants if k}
def audit_machines():
    flags={};matches=0
    with zipfile.ZipFile(locate('create')) as target:
        for slug in B[:2]:
            with zipfile.ZipFile(locate(slug)) as source:
                for key,dest in KIN.items():
                    if key not in INV[slug]['blocks']:continue
                    src,dst=signature(source,key),signature(target,dest)
                    label='no variant proof' if not src or not dst else 'different state keys' if src!=dst else 'same model selectors only'
                    flags[key]={'target':dest,'result':label,'autoConvert':False}
    assert flags.keys()==KIN.keys()
    return flags

def check():
    count=parcels()
    review=audit_machines()
    counts=Counter(v['result'] for v in review.values())
    print('PASS',count,'synthetic typed package fallbacks with exact inverse and rejection of edits')
    print('Kinetic model selector comparison',counts,'zero automatic conversions')
    results={}
    covered=retained()
    for family in ['decor','create-core','burnt','nuclear','guns']:
        for e in load(CORE+'progression/'+family+'.json')['entries']:
            key=e['id'];ns=key.split(':')[0]
            if ns not in NS+['burnt','burnt_dt','cgs','ntgl','nuclearscience','voltaic','electrodynamics']:continue
            if e['change'] in ('hide','cut','merge') or '/rigging/' in key:continue
            results[key]='B bridge' if key in covered else 'reverse redirect' if key in RESTORE else 'review only' if key in review else 'unclassified'
    native=json.loads((HERE/'evidence/native.json').read_bytes())
    for key in results:
        prefix='assets/'+key.replace(':','/models/item/')+'.json'
        if prefix in native['resources'] or key=='nuclearscience:decontaminationfoam':results[key]='C fixture'
        if key=='cgs:guano_block' and 'assets/cgs/blockstates/guano_block.json' in native['resources']:results[key]='placed block only'
        if key in native['inactive']:results[key]='no pinned registration'
    totals={ns:Counter(v for k,v in results.items() if k.startswith(ns+':')) for ns in sorted({k.partition(':')[0] for k in results})}
    print('Ledger counts, not live registration',totals)
    (HERE/'evidence/compat.json').write_bytes(encode(dict(typedParcelCases=count,ledger=results,summary=totals,
        candidates=review,automaticConversions=0,saveCompatible=False)))
if __name__=='__main__':check()
