"""Analyze closed evidence offline with the original Direct/Compact reader. No live controls."""
import argparse,copy,json,sys,tempfile,hashlib
from statistics import median
from presentation import D,ROOT,HERE
sys.path.insert(0,str(D/'lab'))
from stage import stage
FULL=('control','A','B','C','D','ABC','ABCD','repeat')
A_ONLY=('control','A','repeat')
OPTIONAL={'iris','firstPerson','thirdPerson','items','animations','ambience','footsteps'}
B_IDS={'createcasing','dndecor','createframed','stoneworks'}
C_IDS={'burnt','burnt_dt','nuclearscience','electrodynamics','voltaic','ntgl','cgs'}
def prepare(dest):
    stage(ROOT,dest)
    perf=dest/'tools/perf'
    reader=perf/'direct_report.py'
    s=reader.read_text()
    assert s.count('def variant(run):')==1
    s=s.replace('def variant(run):','''def variant(run):
    g=run['runtimeGroups']
    if not g['firstPerson'] and not g['thirdPerson']:
        options=run['registration']['options']
        if validate(run['registration'],run['registration']['buildSha256'],set(g))!=g:
            raise ValueError("A unresolved")
        off=AMBIENCE|{'iris','firstPerson','thirdPerson'}
        require({k for k,v in g.items() if not v}==off|LIGHT|{'horizons','creativecore'} and g['skins'],
            "Wrong A groups")
        require({k:o['choice'] for k,o in options.items() if o['choice']!='AUTO'}==
            (dict.fromkeys(off,'OFF')|{'lightEffects':'ON'}),"A changed another override")
        return "presentation"''')
    reader.write_text(s)
    sys.path.insert(0,str(perf))
def require(condition,why):
    if not condition: raise ValueError(why)
def compare(runs,pins,order):
    from playbench.study import matching
    from direct_report import variant
    from playbench.profile import DIGEST
    base=runs[0];last=0
    require(len(runs)==len(order) and order in (FULL,A_ONLY),"Incomplete block")
    require(base['variant'] in ('base','both','quiet','irisOff') and (base['directSha256'] or base['variant']=='base'),"Incorrect control")
    require(pins['cache'] and pins['world'] and pins['client']==base['directSha256'],"Unknown controls")
    def core(run):
        return set(run['loadedModIds'])-{mid for ids in run['featureIds'].values() for mid in ids}
    require(B_IDS|C_IDS|{'decocraft','framedblocks'}<=core(base),'Missing stock content')
    for r,name in zip(runs,order,strict=True):
        p=pins['variants'][name]
        require(last<r['processStartMs']<r['lastSampleMs'] and not r['trimLayers'] and r['comparable']
            and not r['diagnostic'] and not r['problems'] and r['javaVersion'].startswith('21.')
            and r['registration'].get('nativeMemoryTracking','off')=='off','Invalid timing run')
        last=r['lastSampleMs']
        for k in ('directSha256','flags','featureIds','compactHeaders'):
            require(r[k]==base[k],"Changed "+k)
        require(r['variant']==variant(r)==('presentation' if 'A' in name else base['variant']),'Wrong presentation')
        require(p['cache']==pins['cache'] and p['world']==pins['world'] and p['freshWorld'] is True
            and p['isolatedPair'] is True and p['equivalentRoute'] is True,'Unmatched environment')
        require(r['registration']['buildSha256']==p['build'] and r['context']['server']==p['server']
            and DIGEST.fullmatch(p['server']),'Wrong private pair')
        if name in ('A','repeat'):
            require(all(p[k]==pins['variants']['control'][k] for k in ('build','server')),'Changed stock pair')
        if 'B' in name or 'C' in name or 'D' in name:
            require(p['build']!=pins['variants']['control']['build'] and p['server']!=pins['variants']['control']['server'],
                'Content trial lacks paired receipts')
        for arm,label,ids in [('B','decor',B_IDS-{'stoneworks'}),('C','native',C_IDS-{'ntgl','burnt_dt','voltaic'})]:
            if arm not in name:continue
            key=label+'Sha256'
            digest=p.get(key,'')
            require(DIGEST.fullmatch(digest or '') and digest==pins['variants'][arm].get(key),'Unpinned replacement')
            for side in ('clientProviders','serverProviders'):
                providers=p.get(side,{})
                require(all(providers.get(mid)==digest for mid in ids),'Original or unmatched '+side)
        if 'B' in name: require(p.get('mechanicsVerified') is True,'No decor parity')
        if 'D' in name: require(p.get('catalogueLossOnly') is True,'Unexpected losses')
        if 'C' in name:
            require(p.get('parityVerified') is True and DIGEST.fullmatch(p.get('nativeSha256','') or '')
                and p['nativeSha256']==pins['variants']['C']['nativeSha256'],'Unverified C')
        removed=({'stoneworks'} if 'B' in name else set())|({'decocraft'} if 'D' in name else set())|(
            {'ntgl','burnt_dt','voltaic'} if 'C' in name else set())
        require(core(r)==core(base)-removed,'Unrelated content drift or originals still active')
        # Only after exact per-pair verification use the shared reader for all other controls.
        checked=copy.deepcopy(r)
        checked['registration']['buildSha256']=base['registration']['buildSha256']
        checked['context']['server']=base['context']['server']
        matching(base,checked,'iris',extra=OPTIONAL-{'iris'})
        for label in ('play1','play2'):
            v=r['phases'][label]
            require(v['durationMs']==60000 and v['settings']['limit']==60 and v['p99Ms']>0
                and v['covered'] and v['byteResolution']==1,'Incomplete living window')
    def report(i):
        run=runs[i]
        out={'peakMB':run['observedHighWaterBytes']/1e6}
        for visit in ('play1','play2'):
            row=run['phases'][visit]
            controls=[r['phases'][visit]['physicalMedianBytes'] for r in (base,runs[-1])]
            out[visit]=dict(settledMB=row['physicalMedianBytes']/1e6,peakMB=row['physicalPeakBytes']/1e6,
                p99Ms=row['p99Ms'],worstMs=row['worstMs'],gcPauseMs=row['pauseMs'],
                fullGC=row['fullCollections'],spreadMB=abs(controls[0]-controls[1])/1e6,
                savingMB=(median(controls)-row['physicalMedianBytes'])/1e6)
        return out
    out={name:report(i) for i,name in enumerate(order)}
    if order==FULL:
        out['DIncrementMB']={k:out['ABC'][k]['settledMB']-out['ABCD'][k]['settledMB'] for k in ('play1','play2')}
    return out
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('folder',type=__import__('pathlib').Path)
    parser.add_argument('--java',default='java')
    parser.add_argument('--presentation-only',action='store_true')
    args=parser.parse_args()
    order=A_ONLY if args.presentation_only else FULL
    with tempfile.TemporaryDirectory(dir=HERE.parent) as tmp:
        prepare(HERE.parent/tmp/'read')
        from direct_report import report
        pins=json.loads((args.folder/'pins.json').read_text())
        results=[report(args.folder/k,pins['client'],args.java) for k in order]
        print(json.dumps(compare(results,pins,order),indent=2))
if __name__=='__main__':main()
