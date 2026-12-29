"""Exact offline content identities for two independent presentation controls. Never install."""
from inventory import *
from paired import encode,sha
def project():
    e=HERE/'evidence'
    plans=json.loads((e/'plans.json').read_bytes())
    native=json.loads((e/'native.json').read_bytes())
    decor=json.loads((e/'decor.json').read_bytes())
    assert not decor['launchable'] and len(decor['held'])==122
    extra=json.loads((e/'native-overlay.json').read_bytes())
    assert extra['arms']==['C','ABC','ABCD'] and not extra['launchable']
    rows=json.loads((e/'inventory.json').read_bytes())['files']
    assert len(rows)==448 and not native['launchable']
    assert set(s for s,d in lost(rows,['creativecore']))=={'ambientsounds','itemphysic-lite'}
    catalog={s:p['download']['hash-format']+':'+p['download']['hash'] for s,p in PINS.items()}
    stock={side:{s:catalog[s] for s,p in PINS.items() if p['side'] in ('both',side)} for side in ['client','server']}
    light={'title','soundPhysics','rain','particular','explosions','horizons'}
    allrows={}
    for control in ('Compact Light','Direct Light','Direct Light quiet without Iris'):
        out=allrows[control]={}
        baseline=light|({'ambience','footsteps','animations','items','creativecore','iris'} if 'quiet' in control else set())
        for name,p in plans.items():
            drop=set(p['clientExcluded'])
            assert p['serverExcluded']==p['clientExcluded'] and p['launchable'] is False
            if 'C' in name:drop.update(C)
            off=baseline|(set(A+['creativecore']) if 'A' in name else set())
            parked={s for k in off for s in GROUP[k]}
            assert not lost(rows,drop|parked)
            pair={side:{s:h for s,h in files.items() if s not in drop and (side!='client' or s not in parked)}
                  for side,files in stock.items()}
            if 'C' in name:
                for side in pair.values():side['native-audit.jar']='sha256:'+native['digest']
            if 'B' in name:
                for side in pair.values():side['decor-audit.jar']='sha256:'+decor['digest']
            client,server=pair['client'],pair['server']
            assert all(client.get(s)==server.get(s) for s,pin in PINS.items() if pin['side']=='both')
            assert '3dskinlayers' in client and all(s in client and s in server for s in AUDIT)
            assert all((s not in client and s not in server)==('C' in name) for s in C)
            assert ('decocraft' not in client)==('D' in name)
            assert all((s not in client)==('B' in name) for s in B)
            delta=sorted(parked-{s for k in baseline for s in GROUP[k]})
            assert len(delta)==((2 if 'quiet' in control else 10) if 'A' in name else 0)
            out[name]=dict(experimentalOnly=True,launchable=False,pairedOmissions=sorted(drop),
               decorFixture=decor['digest'] if 'B' in name else None,
               additionalParked=delta,nativeFixture=native['digest'] if 'C' in name else None,
               contentPatch=sha(encode([p['changes'],p['omittedFromFreshCopy'],extra['changes'] if 'C' in name else {}])),
               nativeOverlay=sha(encode(extra['changes'])) if 'C' in name else None,
               pinSets={k:sha(encode(dict(sorted(v.items())))) for k,v in pair.items()})
        assert out['control']==out['repeat']
        assert len({v['pinSets']['client'] for v in out.values()})==7
        assert out['A']['pinSets']['server']==out['control']['pinSets']['server']
        print(control,'PASS control repeat, A B C D ABC ABCD, exact third-party pair membership, A delta',len(out['A']['additionalParked']))
    (e/'matrix.json').write_bytes(encode(allrows))
if __name__=='__main__':project()
