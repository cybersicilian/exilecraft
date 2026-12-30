"""Check generated references against the exact on-disk model paths. No game loading."""
from inventory import *
def validate(data):
    vanilla=ROOT/'mods/exile-core/build/moddev/artifacts/neoforge-21.1.267-client-extra-aka-minecraft-resources.jar'
    with zipfile.ZipFile(vanilla) as z,zipfile.ZipFile(locate('create')) as create:
        paths=set(z.namelist())|set(create.namelist())
    refs=[];textures=set();paths.update(data)
    for path,raw in data.items():
        if not path.startswith('assets/'):continue
        if '/models/' in path:
            obj=json.loads(raw)
            refs.append(obj['parent'])
            textures.update(t for t in obj.get('textures',{}).values() if not t.startswith('#'))
        if '/blockstates/' in path:
            obj=json.loads(raw)
            for v in obj.get('variants',{}).values():refs.append(v['model'])
            for part in obj.get('multipart',[]):refs.append(part['apply']['model'])
    missing=[]
    for key in refs:
        ns,name=key.split(':')
        if f'assets/{ns}/models/{name}.json' not in paths:missing.append(key)
    for key in textures:
        ns,name=key.split(':')
        if f'assets/{ns}/textures/{name}.png' not in paths:missing.append(key)
    assert not missing,sorted(set(missing))
    print('PASS',len(refs),'model references and',len(textures),'texture keys including generated geometry')
