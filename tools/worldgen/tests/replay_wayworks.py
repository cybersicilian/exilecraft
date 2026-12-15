"""Exercise the Java selection and piece index against a staged model and an existing save.

python3 -B tools/worldgen/tests/replay_wayworks.py MODEL.jsonl WORLD
No game or game classes are loaded. This compares existing piece bounds, not new geometry.
"""
from collections import defaultdict
import json
from pathlib import Path
import subprocess
import sys
import tempfile

HERE=Path(__file__).resolve().parent
SOURCE=HERE.parents[2]/'mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/wayworks'
sys.path.insert(0,str(HERE.parent))
from wayworks_audit import saved_starts


def footprint(piece):
    if piece.get('id')!='minecraft:jigsaw' or 'BB' not in piece:
        return '-'
    return ','.join(str(piece['BB'][i]>>4) for i in (0,2,3,5))


def replay(model,world):
    groups=defaultdict(list)
    for row in map(json.loads,model.read_text().splitlines()):
        for group in row['sets']:
            if not group['disabled']:
                groups[group['set']].append(str(group['weight']))
    with tempfile.TemporaryDirectory() as tmp:
        weights=Path(tmp)/'weights'
        bounds=Path(tmp)/'bounds'
        weights.write_text(''.join(' '.join(group)+'\n' for group in groups.values()))
        with bounds.open('w') as out:
            for _,_,_,pieces in saved_starts(world):
                print(' '.join(map(footprint,pieces)),file=out)
        if not bounds.stat().st_size:
            raise ValueError('Expected saved structure starts')
        subprocess.run(['javac','-proc:none','-d',tmp,SOURCE/'PieceSpace.java',SOURCE/'PiecePlan.java',
                        SOURCE/'StartChoices.java',HERE/'MigrationProbe.java'],check=True)
        subprocess.run(['java','-Xmx160m','-cp',tmp,'com.cybersicilian.exile_wilderness.world.wayworks.MigrationProbe',
                        weights,bounds],check=True)


if __name__=='__main__':
    replay(Path(sys.argv[1]),Path(sys.argv[2]))
