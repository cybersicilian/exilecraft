"""Check two clean Minecraft GameTest boots against a serialized factory line."""
import gzip
import struct
import zlib
import hashlib
import json
from pathlib import Path
import subprocess
import sys

COLUMNS = 'phase,tick,time,controller,charge,inputs,outputs,state,running,next'.split(',')


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def region_chunk(world, x, z):
    path = world/'region'/'r.0.0.mca'
    with path.open('rb') as f:
        f.seek(4*(x+32*z))
        f.seek(int.from_bytes(f.read(3),'big')*4096)
        length, fmt = struct.unpack('>IB',f.read(5))
        if fmt != 2 or length <= 1 or length > 4_194_304:
            raise ValueError('Unexpected fixed fixture region encoding')
        return zlib.decompress(f.read(length-1))


def inspect_world(folder, before):
    """Read the closed private fixture using its fixed chunk coordinates and default zlib format."""
    world = folder/'world'
    data = gzip.decompress((world/'data/exile_unformed_parts.dat').read_bytes())
    def position(x, y, z):
        return x << 38 | z << 12 | y
    pair = (position(344,74,88),position(344,79,88)) if before else ()
    nbt = b'\x0c\x00\x05cells' + struct.pack('>i'+'q'*len(pair),len(pair),*pair)
    if nbt not in data:
        raise ValueError('Pending unform does not match the unloaded part')
    orphan = region_chunk(world,21,5)
    if (b'exile_core:cobalt_power_receiver' in orphan) != before:
        raise ValueError('Paid part missing or duplicated in region')
    # Check the saved entity layer, including a drop that slid into the next chunk.
    # The probe always writes one plain, one-count Cobalt Power Receiver.
    ident = b'exile_core:cobalt_power_receiver'
    observed = 0
    for file in (world/'entities').glob('*.mca'):
        with file.open('rb') as f:
            table = f.read(4096)
            for idx in range(0,4096,4):
                sector = int.from_bytes(table[idx:idx+3],'big')
                if not sector:
                    continue
                f.seek(4096*sector)
                length, fmt = struct.unpack('>IB',f.read(5))
                if fmt!=2 or not 1<length<=4_194_304:
                    raise ValueError('Unexpected entity region encoding')
                payload = zlib.decompress(f.read(length-1))
                occurrences = payload.count(ident)
                if occurrences != payload.count(b'\x03\x00\x05count\x00\x00\x00\x01\x08\x00\x02id\x00\x20'+ident):
                    raise ValueError('Refund stack size changed')
                observed += occurrences
    if observed != (0 if before else 1):
        raise ValueError(f'Unexpected refund count {observed}')
    core = region_chunk(world,5,5)
    for key in ('lumber_factory','brass_power_receiver','bronze_power_receiver','operator_panel',
                'bronze_input_hatch','cobalt_input_hatch','brass_output_hatch'):
        if b'exile_core:'+key.encode() not in core:
            raise ValueError(f'Saved machine is missing {key}')


def read(folder, phase, size):
    log = (folder/'console.log').read_text(errors='replace')
    if ((folder/'exit').read_text().strip() != '0' or 'All 1 required tests passed' not in log
            or 'All dimensions are saved' not in log):
        raise ValueError(f'Unsuccessful game run {folder}')
    if f'M3845-BOOT {phase} OK' not in log:
        raise ValueError('Wrong launch phase')
    rows = [s.removeprefix('M3845-RESTART ').split(',') for s in log.splitlines() if s.startswith('M3845-RESTART ')]
    if len(rows) != size or any(len(r) != len(COLUMNS) or r[:2] != [phase, str(i)] for i, r in enumerate(rows)):
        raise ValueError(f'Bad {phase} sequence')
    return rows


def compare(saved, resumed, binary):
    files = json.loads((resumed/'resume.json').read_text())
    if not any(f.startswith('world/region/') and f.endswith('.mca') for f in files):
        raise ValueError('Missing saved region')
    if 'world/data/exile_unformed_parts.dat' not in files:
        raise ValueError('Missing deferred recovery state')
    if files != {str(p.relative_to(saved)): digest(p) for p in (saved/'world').rglob('*') if p.is_file()}:
        raise ValueError('Source world or copy changed')
    inspect_world(saved,True)
    inspect_world(resumed,False)
    before = read(saved, 'save', 13)
    after = read(resumed, 'resume', 251)
    rows = before + after
    output = subprocess.run([binary, 'restart', before[0][2], after[0][2], before[0][3]],
                            capture_output=True, check=True, text=True).stdout
    oracle = [line.split(',') for line in output.splitlines()]
    for name, series in [('server', rows), ('simulation', oracle)]:
        (resumed/f'restart-{name}.csv').write_text('\n'.join(','.join(r) for r in [COLUMNS, *series])+'\n')
    if len(oracle) != len(rows):
        raise ValueError('Incomplete simulation')
    differences = []
    for live, sim in zip(rows, oracle, strict=True):
        if len(sim) != len(COLUMNS):
            raise ValueError('Malformed prediction')
        bad = {k: [a,b] for k,a,b in zip(COLUMNS,live,sim,strict=True) if a != b}
        if bad:
            differences.append([*live[:2],bad])
        if int(live[4]) != 400*int(live[5]) or int(live[6])+6*int(live[5]) != 18:
            raise ValueError('Resource mismatch')
    summary = dict(copied_files=len(files), observations=len(rows), ticks=len(rows)-2,
                   differences=len(differences), sample=differences[:3], simulation=digest(binary),
                   before=before[-1], after=after[0], final=after[-1])
    (resumed/'restart-comparison.json').write_text(json.dumps(summary,indent=2)+'\n')
    print(summary)
    if differences:
        raise ValueError('Restart mismatch')


if __name__ == '__main__':
    compare(*[Path(p).resolve() for p in sys.argv[1:]])
