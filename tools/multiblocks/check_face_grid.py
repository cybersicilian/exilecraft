"""Exercise the client grid cutter on every bound model face, without a Minecraft launch."""
import json
import math
from pathlib import Path
import struct
import subprocess
import tempfile

from construction import ROOT, TARGET, slot

PACKAGE = 'com.cybersicilian.exile_core.multiblock.form.client'
CLIENT = ROOT/'mods/exile-core/src/main/java'/PACKAGE.replace('.', '/')
DIRECTIONS = {'west': (0, -1), 'east': (0, 1), 'down': (1, -1),
              'up': (1, 1), 'north': (2, -1), 'south': (2, 1)}


def corner(element, indices, body):
    v = [element['to' if upper else 'from'][axis] for axis, upper in enumerate(indices)]
    if turn := element.get('rotation'):
        angle = math.radians(turn['angle'])
        origin = turn['origin']
        axis = 'xyz'.index(turn['axis'])
        a, b = (axis+1) % 3, (axis+2) % 3
        x, y = v[a]-origin[a], v[b]-origin[b]
        cos, sin = math.cos(angle), math.sin(angle)
        factor = 1/cos if turn.get('rescale') else 1
        v[a] = origin[a] + factor * (x*cos - y*sin)
        v[b] = origin[b] + factor * (x*sin + y*cos)
    return [((x-8)*body.get('scale', 1)+pivot)/16
            for x, pivot in zip(v, body.get('at', [8, 8, 8]))]


def faces(model, bindings, body):
    for element in model['elements']:
        for side, face in element['faces'].items():
            texture = model['textures'][face['texture'].removeprefix('#')]
            if slot(texture) not in bindings:
                continue
            axis, sign = DIRECTIONS[side]
            normal = [0, 0, 0]
            normal[axis] = sign
            vertices = []
            for a, b in ((0, 0), (1, 0), (1, 1), (0, 1)):
                indices = [False] * 3
                indices[axis] = sign > 0
                indices[(axis+1) % 3] = a
                indices[(axis+2) % 3] = b
                vertices.extend(corner(element, indices, body))
            yield struct.pack('>3i12d', *normal, *vertices)


def write_faces(stream):
    bindings = json.loads(TARGET.read_text())
    tested = set()
    for path in sorted(ROOT.glob('mods/*/src/main/resources/data/*/exile/multiblocks/*.json')):
        form = json.loads(path.read_text()).get('form')
        if not form:
            continue
        key = form['model']
        ns, name = key.split(':')
        source = path.parents[4]/'assets'/ns/'models'/(name+'.json')
        start = stream.tell()
        stream.writelines(faces(json.loads(source.read_text()), bindings[key], form.get('body', {})))
        assert stream.tell() > start, f'No bound geometry in {key}'
        tested.add(key)
    assert tested == bindings.keys() and tested
    print(f'Checking {len(tested)} models', flush=True)


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as tmp:
        data = Path(tmp)/'faces.bin'
        with data.open('wb') as stream:
            write_faces(stream)
        subprocess.run(['javac', '-J-Xmx160m', '-proc:none', '-d', tmp,
                        CLIENT/'BlockFaceGrid.java', Path(__file__).with_name('BlockFaceGridCheck.java')], check=True)
        subprocess.run(['java', '-Xmx96m', '-cp', tmp, PACKAGE+'.BlockFaceGridCheck', data], check=True)
