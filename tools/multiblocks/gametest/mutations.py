"""Negative controls for the Minecraft dual-trace reader. The measured run is never edited."""
from pathlib import Path
from contextlib import redirect_stdout
from io import StringIO
from tempfile import TemporaryDirectory
import argparse, re
from compare import compare
from native_compare import check

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('original',type=Path)
    p.add_argument('simulation',type=Path)
    args=p.parse_args()
    raw=(args.original/'console.log').read_text()
    lines=raw.splitlines(keepends=True)
    sim=args.simulation.resolve()
    def change(key, column, value):
        line=next(line for line in lines if line.startswith(key))
        row=line.rstrip().split(',')
        assert row[column]!=value
        row[column]=value
        return raw.replace(line,','.join(row)+'\n',1)
    full='M3845-TICK lumber_factory_full,130,'
    native='M3845-NATIVE pulverizer,400,'
    def edit(key, count):
        line=next(line for line in lines if line.startswith(key))
        return raw.replace(line,line*count,1)
    cases=[
        ('dropped tick',compare,edit(full,0)),
        ('duplicate native observation',check,edit(native,2)),
        ('wrong receiving balance',compare,change(full,6,'3199')),
        ('silent restart',compare,change('M3845-TICK lumber_factory,100,',11,'WORKING')),
        ('missing transition',check,change(native,7,'1')),
        ('substituted material',check,change(native,4,'0')),
        ('wrong setup',compare,change('M3845-CONFIG machine_shop,',4,'0')),
        ('missing server result',check,re.sub(r'All \d+ required tests passed','',raw)),
    ]
    with TemporaryDirectory() as work:
        d=Path(work)
        for f in ['exit','launch.json']:
            (d/f).write_bytes((args.original/f).read_bytes())
        for name,run,log in [('live',compare,raw),('native',check,raw),*cases]:
            (d/'console.log').write_text(log)
            with redirect_stdout(StringIO()):
                ok=run(d,sim)
            if ok != (log==raw):
                raise SystemExit('Incorrect result for '+name)
    print('Accepted both original traces and rejected all',len(cases),'mutations.')

if __name__=='__main__':
    main()
