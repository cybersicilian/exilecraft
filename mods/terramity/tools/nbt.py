"""Minimal NBT reader and writer (Java edition, big-endian), for structure templates.

Tags are kept as (type_id, value) pairs, so a file read and written back is byte-for-byte the same tree:
compounds are dicts of name -> (type, value), lists are (item_type, [values]). No third-party packages.
"""
import gzip
import io
import struct

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTE_ARRAY, STRING, LIST, COMPOUND, INT_ARRAY, LONG_ARRAY = range(13)

_SCALARS = {BYTE: '>b', SHORT: '>h', INT: '>i', LONG: '>q', FLOAT: '>f', DOUBLE: '>d'}


def _read_string(f):
    (n,) = struct.unpack('>H', f.read(2))
    return f.read(n).decode('utf-8')


def _write_string(f, s):
    b = s.encode('utf-8')
    f.write(struct.pack('>H', len(b)))
    f.write(b)


def _read(f, t):
    if t in _SCALARS:
        fmt = _SCALARS[t]
        return struct.unpack(fmt, f.read(struct.calcsize(fmt)))[0]
    if t == BYTE_ARRAY:
        (n,) = struct.unpack('>i', f.read(4))
        return f.read(n)
    if t == STRING:
        return _read_string(f)
    if t == LIST:
        (it,) = struct.unpack('>b', f.read(1))
        (n,) = struct.unpack('>i', f.read(4))
        return (it, [_read(f, it) for _ in range(n)])
    if t == COMPOUND:
        out = {}
        while True:
            (ct,) = struct.unpack('>b', f.read(1))
            if ct == END:
                return out
            name = _read_string(f)
            out[name] = (ct, _read(f, ct))
    if t in (INT_ARRAY, LONG_ARRAY):
        (n,) = struct.unpack('>i', f.read(4))
        fmt = '>%d%s' % (n, 'i' if t == INT_ARRAY else 'q')
        return list(struct.unpack(fmt, f.read(struct.calcsize(fmt))))
    raise ValueError('unknown tag type %d' % t)


def _write(f, t, v):
    if t in _SCALARS:
        f.write(struct.pack(_SCALARS[t], v))
    elif t == BYTE_ARRAY:
        f.write(struct.pack('>i', len(v)))
        f.write(v)
    elif t == STRING:
        _write_string(f, v)
    elif t == LIST:
        it, items = v
        f.write(struct.pack('>b', it if items else (it or END)))
        f.write(struct.pack('>i', len(items)))
        for item in items:
            _write(f, it, item)
    elif t == COMPOUND:
        for name, (ct, cv) in v.items():
            f.write(struct.pack('>b', ct))
            _write_string(f, name)
            _write(f, ct, cv)
        f.write(struct.pack('>b', END))
    elif t in (INT_ARRAY, LONG_ARRAY):
        f.write(struct.pack('>i', len(v)))
        f.write(struct.pack('>%d%s' % (len(v), 'i' if t == INT_ARRAY else 'q'), *v))
    else:
        raise ValueError('unknown tag type %d' % t)


def load(path):
    """Returns (root_name, root_compound) from a gzipped .nbt file."""
    with open(path, 'rb') as f:
        return loads(f.read())


def loads(data):
    """Returns (root_name, root_compound) from gzipped .nbt bytes."""
    f = io.BytesIO(gzip.decompress(data))
    (t,) = struct.unpack('>b', f.read(1))
    if t != COMPOUND:
        raise ValueError('root is not a compound')
    name = _read_string(f)
    return name, _read(f, COMPOUND)


def save(path, name, root):
    f = io.BytesIO()
    f.write(struct.pack('>b', COMPOUND))
    _write_string(f, name)
    _write(f, COMPOUND, root)
    with gzip.GzipFile(path, 'wb', mtime=0) as g:
        g.write(f.getvalue())


def walk_strings(value, t=COMPOUND):
    """Yields every string tag's value anywhere in the tree (block ids, entity ids, item ids, loot tables)."""
    if t == STRING:
        yield value
    elif t == COMPOUND:
        for ct, cv in value.values():
            yield from walk_strings(cv, ct)
    elif t == LIST:
        it, items = value
        for item in items:
            yield from walk_strings(item, it)
