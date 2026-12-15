"""Structure templates (.nbt) read from mod jars: a small gzip-NBT reader and an iterator over every template's blocks.

Library for tools/structures/*.py; no third-party packages. A template yields (jar, path, size, blocks), where each block
is (x, y, z, name, props) with props a dict of state properties, so a scan can look at a block and its neighbours.
"""
import gzip
import io
import re
import struct
import zipfile

_TEMPLATE = re.compile(r'data/([a-z0-9_.-]+)/structures?/(.+)\.nbt$')


def _read(f, tag):
    if tag == 1:
        return struct.unpack('>b', f.read(1))[0]
    if tag == 2:
        return struct.unpack('>h', f.read(2))[0]
    if tag == 3:
        return struct.unpack('>i', f.read(4))[0]
    if tag == 4:
        return struct.unpack('>q', f.read(8))[0]
    if tag == 5:
        return struct.unpack('>f', f.read(4))[0]
    if tag == 6:
        return struct.unpack('>d', f.read(8))[0]
    if tag == 7:
        n = struct.unpack('>i', f.read(4))[0]
        return f.read(n)
    if tag == 8:
        n = struct.unpack('>H', f.read(2))[0]
        return f.read(n).decode('utf-8', 'replace')
    if tag == 9:
        inner = f.read(1)[0]
        n = struct.unpack('>i', f.read(4))[0]
        return [_read(f, inner) for _ in range(n)]
    if tag == 10:
        out = {}
        while True:
            t = f.read(1)[0]
            if t == 0:
                return out
            n = struct.unpack('>H', f.read(2))[0]
            key = f.read(n).decode('utf-8', 'replace')
            out[key] = _read(f, t)
    if tag == 11:
        n = struct.unpack('>i', f.read(4))[0]
        return list(struct.unpack(f'>{n}i', f.read(4 * n)))
    if tag == 12:
        n = struct.unpack('>i', f.read(4))[0]
        return list(struct.unpack(f'>{n}q', f.read(8 * n)))
    raise ValueError(f'bad NBT tag {tag}')


def read_nbt(raw):
    """The root compound of a gzip (or plain) NBT file."""
    try:
        raw = gzip.decompress(raw)
    except OSError:
        pass
    f = io.BytesIO(raw)
    tag = f.read(1)[0]
    n = struct.unpack('>H', f.read(2))[0]
    f.read(n)
    return _read(f, tag)


def blocks_of(root):
    """A template's blocks as (x, y, z, name, props), from its first palette."""
    palette = root.get('palette') or (root.get('palettes') or [[]])[0]
    states = [(p.get('Name', 'minecraft:air'), p.get('Properties') or {}) for p in palette]
    out = []
    for b in root.get('blocks') or []:
        x, y, z = b['pos']
        name, props = states[b['state']]
        out.append((x, y, z, name, props))
    return out


def templates(jars):
    """Every structure template in the given jars: (jar, 'ns:path', size, blocks). Unreadable files are skipped."""
    for jar in jars:
        try:
            z = zipfile.ZipFile(jar)
        except (zipfile.BadZipFile, OSError):
            continue
        for name in z.namelist():
            m = _TEMPLATE.match(name)
            if not m:
                continue
            try:
                root = read_nbt(z.read(name))
            except (ValueError, IndexError, struct.error, EOFError):
                continue
            if not isinstance(root, dict) or 'blocks' not in root:
                continue
            try:
                blocks = blocks_of(root)
            except (IndexError, KeyError, TypeError):  # a block naming a state past its palette's end
                continue
            yield jar, f'{m.group(1)}:{m.group(2)}', root.get('size'), blocks
