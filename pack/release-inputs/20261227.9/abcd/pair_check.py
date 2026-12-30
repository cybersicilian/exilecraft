"""Prove that each scratch pair gets identical replacement providers and no overlapping ones."""
from paired import *
def verify(root):
    manifests={}
    rows=json.loads((HERE/'evidence/plans.json').read_bytes())
    fixtures={'B':('decor',B,set(NS[:3])),'C':('native',C,{'burnt','nuclearscience','cgs','electrodynamics'})}
    results={}
    for name,(kind,slugs,ids) in fixtures.items():
        file=root/(kind+'.jar')
        receipt=json.loads((HERE/f'evidence/{kind}.json').read_bytes())
        assert not receipt['launchable'] and sha(file.read_bytes())==receipt['digest']
        with zipfile.ZipFile(file) as jar:
            assert {p:sha(jar.read(p)) for p in jar.namelist()}==receipt['resources']
            providers={m['modId'] for m in tomllib.loads(jar.read('META-INF/neoforge.mods.toml').decode())['mods']}
            assert providers==ids
            for path in jar.namelist():
                if not path.endswith('.class'):continue
                fields=jar.read(path)
                for prefix in [b'com/nukateam/',b'dev/lopyluna/dndecor/',b'net/dakotapride/createframed/',b'fr/iglee42/createcasing/',
                               b'net/pixelbank/burnt/',b'Lnuclearscience/',b'Lelectrodynamics/',b'Lvoltaic/']:
                    assert prefix not in fields,(path,prefix)
                if kind=='decor':assert b'Ltrial/' not in fields
                if kind=='native':assert b'Ldecor/' not in fields
        manifests[name]=dict(sha256=receipt['digest'],provides=sorted(ids),excludes=slugs)
    for name,plan in rows.items():
        assert not plan['launchable']
        assert plan['clientExcluded']==plan['serverExcluded']
        drop=set(plan['clientExcluded'])
        if 'C' in name:drop.update(C)
        assert not lost(INV,drop)
        pair={}
        for side in ('client','server'):
            providers={}
            for arm,m in manifests.items():
                if arm not in name:continue
                assert set(m['excludes'])<=drop
                for key in m['provides']:
                    assert key not in providers
                    assert not any(key in v['ids'] for k,v in INV.items() if k not in drop)
                    providers[key]=m['sha256']
            pair[side+'Providers']=providers
        assert pair['clientProviders']==pair['serverProviders']
        results[name]=dict(**pair,originalPinsAbsent=sorted(drop),launchable=False,
                           matchesSourceOverlay='C' not in name,physicalMeasurements=[])
    assert results['control']==results['repeat']
    assert results['ABC']['serverProviders']==results['ABCD']['serverProviders']
    assert set(results['ABCD']['originalPinsAbsent'])-set(results['ABC']['originalPinsAbsent'])=={'decocraft'}
    (HERE/'evidence/providers.json').write_bytes(encode(dict(fixtures=manifests,projections=results)))
    print('PASS scratch readback, cross-package linkage and provider projections for eight pairs')
if __name__=='__main__':verify(Path(sys.argv[1]))
