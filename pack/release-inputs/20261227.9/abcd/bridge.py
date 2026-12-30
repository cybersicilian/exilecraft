"""Generate bridge inputs exclusively from the frozen Packwiz sources. No game startup."""
from paired import *
from itertools import chain
def groups():
    furniture=set(load(CORE+'furniture/dndecor.json'))
    packages={e['id'] for e in load(CORE+'progression/decor.json')['entries'] if e['change'] not in ('cut','merge','hide')
        and e['id'].startswith('createframed:') and e['id'].endswith('_package')}
    machines={x for x in INV[B[0]]['blocks'] if x.endswith(('_automatic_clutch','_configurable_gearbox'))}
    assert len(packages)==19 and len(machines)==20 and len(furniture)==49
    assert packages<=set(INV[B[2]]['items']) and furniture<=set(INV[B[1]]['blocks'])
    fans={e['id'] for e in load(CORE+'progression/decor.json')['entries'] if e['change'] not in ('cut','merge','hide')
        and e['id'].startswith('dndecor:') and e['id'].endswith('large_fan')}
    assert len(fans)==17
    boilers={k for k in INV[B[1]]['blocks'] if k.endswith('_boiler')}
    assert len(boilers)==8
    return dict(BOILERS=boilers,FANS=fans,FURNITURE=furniture,PARCELS=packages,MACHINES=machines)
MATERIALS={'createcasing:'+k for k in ('refined_radiance_sheet','shadow_steel_sheet','weathered_iron_sheet','zinc_casing')}
def retained():
    return set(chain.from_iterable(groups().values()))|MATERIALS|{'createcasing:recaser','dndecor:text_plate','dndecor:boiler_structure','dndecor:stepped_lever','dndecor:breaker_switch'}
def generate(folder):
    text='package decor;\nfinal class Ids {\n'
    base={v.split(':')[1] for k,v in KIN.items() if k.startswith('createcasing:')}
    assert {'fluid_tank','depot','mechanical_mixer','mechanical_press','shaft','andesite_encased_shaft'}<=base
    text+='    static final String[] BASE={'+','.join(map(json.dumps,sorted(base)))+'};\n'
    for name,keys in groups().items():
        text+='    static final String[] '+name+'={\n        '+',\n        '.join(json.dumps(k.split(':')[1]) for k in sorted(keys))+'};\n'
    (HERE/'decor/Ids.java').write_text(text+'}\n')
    with zipfile.ZipFile(locate('create')) as z:
        for n in z.namelist():
            if n.startswith('META-INF/jarjar/') and n.endswith('.jar'):(folder/Path(n).name).write_bytes(z.read(n))
if __name__=='__main__':generate(Path(sys.argv[1]))
