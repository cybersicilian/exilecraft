"""Compare disposable GL fixtures in balanced order on macOS. Only sample our child JVMs."""
import json
import os
from statistics import median
import subprocess
import sys
import time
from playbench.mac import MacCounters


def measure(cp, mode, compact=True):
    state = str(mode).lower()
    cmd = ['java', '-XstartOnFirstThread', '-Xms192m', '-Xmx192m', '-XX:+AlwaysPreTouch',
           '-XX:ActiveProcessorCount=1', '-XX:+UseSerialGC', '-ea', '-Djava.awt.headless=true',
           '-Dexilecraft.compact='+str(compact).lower(), '-Dexilecraft.experiment.cloud='+state,
           '-cp', cp, 'com.cybersicilian.exile_wilderness.client.sky.CheckDeck', str(mode and compact).lower()]
    obs = {}
    with subprocess.Popen(cmd, stdout=subprocess.PIPE, stdin=subprocess.PIPE, text=True) as p:
        sample = MacCounters(p.pid, 'cloud-vbo')
        for line in p.stdout:
            if line.startswith('SNAP '):
                name = line.split()[1]
                values = []
                for _ in range(5):
                    values.append(sample.sample()['physicalBytes'])
                    time.sleep(.04)
                obs[name] = median(values)
                p.stdin.write('x')
                p.stdin.flush()
            elif line.startswith('UPLOAD '):
                sizes = list(map(int,line.split()[1:]))
            elif line.startswith('DRIVER '):
                driver = line.strip()
            else:
                print(line.strip(),file=sys.stderr)
        if p.wait() or list(obs)!=['empty','both','oneIdle','bothIdle','returned','closed']:
            raise SystemExit('Incomplete cloud check')
    return dict(compact=compact,flag=mode,sizes=sizes,physical=obs,driver=driver)


if __name__ == '__main__':
    if sys.platform != 'darwin':
        raise SystemExit('macOS only')
    cp = sys.argv[1]
    # Confirm the switch is inert in Standard before running Compact pairs.
    control = measure(cp,True,False)
    records = [measure(cp,on) for on in (False, True, True, False)*2]
    if not all(x['sizes']==control['sizes'] and x['driver']==control['driver'] for x in records):
        raise SystemExit('driver or mesh size changed')
    deltas = {}
    for phase in ['oneIdle','bothIdle','returned','closed']:
        adjusted = [r['physical']['both'] - r['physical'][phase] for r in records]
        pairs = [adjusted[on]-adjusted[off] for on,off in [(1,0),(2,3),(5,4),(6,7)]]
        deltas[phase] = dict(extraBytesReleased=pairs,median=median(pairs))
    print(json.dumps(dict(standard=control,compact=records,releaseDeltas=deltas),indent=2))
