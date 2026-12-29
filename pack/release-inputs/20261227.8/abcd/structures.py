"""Raw namespace search in the actual committed template stream, including entities and palettes."""
from snapshot import BASE,git
from inventory import *
import gzip, re, subprocess
from collections import Counter
pattern=re.compile(rb'(?:createcasing|dndecor|createframed|stoneworks|decocraft|burnt|burnt_dt|nuclearscience|voltaic|electrodynamics|ntgl|cgs):[a-z_0-9./-]+')
def scan():
    hits={};sources={}
    n=0
    with subprocess.Popen(['git','-C',ROOT,'cat-file','--batch'],stdin=subprocess.PIPE,stdout=subprocess.PIPE) as read:
        for line in git('ls-tree','-r',BASE,'mods','datapacks').splitlines():
            if not line.endswith(b'.nbt') or not re.search(rb'/(?:structures?|wayworks)/',line): continue
            meta,name=line.split(b'\t',1)
            if not meta.startswith(b'100644 blob '):continue
            read.stdin.write(meta.split()[2]+b'\n');read.stdin.flush()
            size=int(read.stdout.readline().split()[2])
            assert size<16_000_000
            raw=read.stdout.read(size)
            assert read.stdout.read(1)==b'\n'
            digest=hashlib.sha256(raw).hexdigest()
            if raw.startswith(b'\x1f\x8b'):
                with gzip.GzipFile(fileobj=io.BytesIO(raw)) as src:raw=src.read(32_000_001)
            assert len(raw)<=32_000_000
            ids=set(pattern.findall(raw))
            if ids:sources[name.decode()]=digest;hits[name.decode()]=sorted(x.decode() for x in ids)
            n+=1
        read.stdin.close()
        assert read.wait()==0
    counts=Counter(k.partition(':')[0] for v in hits.values() for k in set(x.partition(':')[0] for x in v))
    print(n,'committed NBT templates,',len(hits),'matches',dict(counts))
    (HERE/'evidence/structures.json').write_text(json.dumps(dict(count=n,byNamespace=counts,hits=hits,sources=sources),indent=2))
if __name__=='__main__':scan()
