"""Negative controls for the Minecraft dual-trace reader. The measured run is never edited."""
from pathlib import Path
from contextlib import redirect_stdout
from io import StringIO
from tempfile import TemporaryDirectory
import argparse, re
from compare import compare
from native_compare import check
from signal_compare import compare as control
from hand_compare import compare as manual
from rotor_compare import compare as drive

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
    route='M3845-ROUTE celestech:'
    cases=[
        ('uncharged input',check,edit('M3845-NATIVE-FE oritech:',0)),
        ('duplicated FE',check,edit('M3845-NATIVE-FE celestech:',2)),
        ('wrong panel side',check,raw.replace('1 west west west','1 east west west',1)),
        ('extra outlet',check,edit('M3845-NATIVE-TAKEN celestech:',2)),
        ('missing mount',check,edit(route,0)),
        ('swapped account',check,raw.replace(' 1 6114\n',' 1 6115\n',1)),
        ('sideways torque',drive,change('M3845-ROTOR 10,',4,'64')),
        ('stalled work',drive,change('M3845-ROTOR 35,',6,'64')),
        ('erased stress',drive,change('M3845-ROTOR 35,',7,'2')),
        ('free input',drive,change('M3845-DYNAMO 1,',2,'0')),
        ('hot shaft',drive,change('M3845-DYNAMO 45,',5,'10240')),
        ('duplicate conversion',drive,edit('M3845-DYNAMO 209,',2)),
        ('overcharge',drive,change('M3845-DYNAMO 242,',7,'16001')),
        ('unpaid turn',manual,change('M3845-HAND 30,',5,'0')),
        ('fast wooden hopper',manual,change('M3845-HAND 2,',1,'2')),
        ('recovered too soon',manual,change('M3845-HAND 70,',6,'35')),
        ('turn while detached',manual,change('M3845-HAND 106,',5,'4000')),
        ('lost gravel',manual,change('M3845-HAND 118,',2,'1')),
        ('duplicated flint',manual,change('M3845-HAND 196,',4,'5')),
        ('missing turn',manual,edit('M3845-HAND 154,',0)),
        ('doubled signal',control,change('M3845-SIGNAL 105,',6,'2')),
        ('false empty reading',control,change('M3845-SIGNAL 200,',7,'NONE')),
        ('manual hold bypass',control,change('M3845-SIGNAL 300,',11,'1')),
        ('overdrawn reserve',control,change('M3845-SIGNAL 550,',3,'0')),
        ('mistimed latch',control,change('M3845-SIGNAL 120,',10,'1000')),
        ('missing command',control,edit('M3845-SIGNAL 10,',0)),
        ('repeated sample',control,edit('M3845-SIGNAL 12,',2)),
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
        for name,run,log in [('live',compare,raw),('native',check,raw),('controlled',control,raw),('manual',manual,raw),('drive',drive,raw),*cases]:
            (d/'console.log').write_text(log)
            with redirect_stdout(StringIO()):
                ok=run(d,sim)
            if ok != (log==raw):
                raise SystemExit('Incorrect result for '+name)
    print('Accepted all six original trace groups and rejected all',len(cases),'mutations.')

if __name__=='__main__':
    main()
