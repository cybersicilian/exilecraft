"""Local generated references to existing models. Never export textures or mod binaries."""
from paired import *
def visuals(data,models,blocks,conditions=None):
    language={}
    for key,model in sorted(models.items()):
        ns,name=key.split(':')
        language.setdefault(ns,{})[('block.' if key in blocks else 'item.')+ns+'.'+name]=name.replace('_',' ').title()
        data[f'assets/{ns}/models/item/{name}.json']=encode({'parent':model})
        if key not in blocks:continue
        data[f'assets/{ns}/blockstates/{name}.json']=encode({'variants':{'':{'model':model}}})
        path=f'data/{ns}/loot_table/blocks/{name}.json'
        checks=[{'condition':'minecraft:survives_explosion'}]
        if conditions and key in conditions:checks.extend(conditions[key])
        data.setdefault(path,encode({'type':'minecraft:block','pools':[dict(rolls=1,conditions=checks,
            entries=[dict(type='minecraft:item',name=key)])]}))
    for ns,entries in language.items():data['assets/'+ns+'/lang/en_us.json']=encode(entries)
def audit(folder,name,mods,data,extra):
    from links import validate
    validate(data)
    meta='modLoader="javafml"\nloaderVersion="[4,)"\nlicense="Private trial"\n'
    for ns in mods:meta+=f'[[mods]]\nmodId="{ns}"\nversion="0.0.1"\ndisplayName="Private {ns} trial"\n'
    data['META-INF/neoforge.mods.toml']=meta.encode()
    target=folder/(name+'.jar')
    with zipfile.ZipFile(target,'w') as z:
        for k,v in sorted(data.items()):z.writestr(zipfile.ZipInfo(k,(2026,12,28,0,0,0)),v,compress_type=zipfile.ZIP_DEFLATED)
    with zipfile.ZipFile(target) as z:
        assert z.testzip() is None and set(data)==set(z.namelist())
        assert [m['modId'] for m in tomllib.loads(z.read('META-INF/neoforge.mods.toml').decode())['mods']]==mods
        for path in z.namelist():
            if path.endswith('.json'):json.loads(z.read(path))
    receipt=dict(digest=sha(target.read_bytes()),resources={k:sha(v) for k,v in sorted(data.items())},launchable=False,**extra)
    (HERE/('evidence/'+name+'.json')).write_bytes(encode(receipt))
