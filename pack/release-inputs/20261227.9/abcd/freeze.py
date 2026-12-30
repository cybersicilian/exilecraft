"""Compare source inputs with local main without changing any checkout or launcher."""
from snapshot import git,BASE
from paired import *
def compare():
    head=git('rev-parse','main').decode().strip()
    paths=['pack','launcher','datapacks','tools/structures','docs/progression/ledger','tools/perf/playbench',
        'mods/exile-tinkers','mods/exile-core/src/main/java/com/cybersicilian/exile_core/contamination',
        'mods/exile-core/src/main/java/com/cybersicilian/exile_core/compat/TreeWork.java',
        'mods/exile-command/src/main/java/com/cybersicilian/exile_command/mixin/BurntCharMixin.java',
        ':(glob)mods/*/src/main/resources/data/**']
    changed=git('diff','--name-only',BASE,head,'--',*paths).decode().splitlines()
    collisions=sorted(p for p in changed if (REF/p).exists() or p.endswith('.nbt'))
    pattern='|'.join(ns+':' for ns in NS+['decocraft','electrodynamics','voltaic','nuclearscience','burnt','burnt_dt','cgs','ntgl'])
    lines=git('diff','-U0',BASE,head,'--',*paths).decode(errors='replace').splitlines()
    refs=sum(1 for l in lines if l.startswith(('+','-')) and re.search(pattern,l))
    receipt=dict(archive=BASE,compared=head,scope=paths,changes=changed,snapshotOverlap=collisions,
        changedNamespaceLines=refs,releaseVerified=False)
    (HERE/'evidence/freeze.json').write_bytes(encode(receipt))
    print('Frozen',BASE[:10],'local main',head[:10],len(changed),'changed paths, overlap',len(collisions),'changed namespace lines',refs)
    if collisions or refs:raise ValueError('fresh integration review required')
if __name__=='__main__':compare()
