"""Run independently with the JSON lines produced by structure_model.py --list."""
from pathlib import Path
import json
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent

def run(source, rules):
    with tempfile.TemporaryDirectory() as tmp:
        data = Path(tmp) / 'rules'
        data.write_text(''.join(f'{s} {d} {salt} {tri}\n' for s,d,salt,tri in rules))
        subprocess.run(['javac','-proc:none','-d',tmp,source,HERE/'StartProbe.java'],check=True)
        subprocess.run(['java','-Xmx160m','-cp',tmp,
                        'com.cybersicilian.exile_wilderness.world.wayworks.StartProbe',data],check=True)

def rules_from(file):
    sets = {s['set']:s['placement'] for line in file for s in json.loads(line)['sets'] if not s['disabled']}
    for p in sets.values():
        if p['type'] in ('exile_wilderness:globe_spread','minecraft:random_spread'):
            yield p['spacing'],p['separation'],p['salt'],p.get('spread_type')=='triangular'
        else:
            yield 0,0,0,False

if __name__=='__main__':
    run(HERE.parents[2]/'mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/wayworks/StartIndex.java',rules_from(sys.stdin))
