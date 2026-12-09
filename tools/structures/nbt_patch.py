"""A lossless structure-template (.nbt) patcher (#2621): read a template keeping every tag's type, order and bytes,
change only the palette entries and blocks named, and write it back.

templates.py's reader flattens NBT (bytes, shorts and ints all become int, an empty list loses its element type) and
nbt_write.py writes only blocks, so an override written with them drops chest loot tables, entities and typed NBT. This
module keeps the tree as typed tags:

- every tag is a ``Tag(type, value)``; a compound's value is a list of ``(name, Tag)`` in file order, a list's value
  is ``(element_type, [values])`` (so an empty list keeps its type), strings stay the file's raw (modified UTF-8)
  bytes, floats and doubles stay their raw 4 or 8 bytes, arrays stay as read;
- ``Template.encode()`` writes the payload back byte for byte when nothing changed, and ``Template.pack()`` gzips it
  with the original's own gzip header and the deflate level that reproduces the original stream, when one does
  (``Template.gzip_level``; files not written by zlib keep level 6 and differ only in their compressed bytes). An
  unchanged template is written back as the original file itself.

Edits go through ``Template``: ``state(i)``, ``find_states(name)``, ``add_state(name, props)``, ``set_state(i, name,
props)``, ``block_at(pos)``, ``set_block(pos, name, props)``, ``clear(pos)``. A block that changes to a different block
loses its block-entity ``nbt`` (a furnace's slots mean nothing to a stove) unless ``keep_nbt`` is set; blocks and
entities not named are never touched. ``python3 tools/structures/nbt_patch.py roundtrip <jar|dir|.nbt>...`` proves the
round trip; the reworks themselves are ``station_rework.py``.
"""
from __future__ import annotations

import gzip
import io
import struct
import sys
import zipfile
import zlib
from dataclasses import dataclass
from pathlib import Path
from typing import Iterable, Iterator, Union

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTES, STRING, LIST, COMPOUND, INTS, LONGS = range(13)

Value = Union[int, bytes, tuple, list, "Compound"]
Pos = tuple[int, int, int]
Props = dict[str, str]


@dataclass
class Tag:
    type: int
    value: Value


class Compound(list):
    """A compound's entries, ``(name: bytes, Tag)`` in file order; looked up by ``str`` name."""

    def get(self, name: str) -> Tag | None:
        key = mutf8(name)
        for k, t in self:
            if k == key:
                return t
        return None

    def put(self, name: str, tag: Tag) -> None:
        key = mutf8(name)
        for i, (k, _) in enumerate(self):
            if k == key:
                self[i] = (k, tag)
                return
        self.append((key, tag))

    def drop(self, name: str) -> bool:
        key = mutf8(name)
        for i, (k, _) in enumerate(self):
            if k == key:
                del self[i]
                return True
        return False


def mutf8(s: str) -> bytes:
    """Java's modified UTF-8 (NBT strings): NUL as C0 80, characters past the BMP as surrogate pairs."""
    out = bytearray()
    for ch in s:
        c = ord(ch)
        if c == 0:
            out += b"\xc0\x80"
        elif c < 0x80:
            out.append(c)
        elif c < 0x10000:
            out += ch.encode("utf-8", "surrogatepass")
        else:
            c -= 0x10000
            for half in (0xD800 + (c >> 10), 0xDC00 + (c & 0x3FF)):
                out += chr(half).encode("utf-8", "surrogatepass")
    return bytes(out)


def text(raw: bytes) -> str:
    """An NBT string's bytes as text, for reading names (the bytes themselves are what is written back)."""
    return raw.replace(b"\xc0\x80", b"\x00").decode("utf-8", "surrogatepass")


# ---- reading ----

_FIXED = {BYTE: ">b", SHORT: ">h", INT: ">i", LONG: ">q"}


def _read(f: io.BytesIO, tag: int) -> Value:
    if tag in _FIXED:
        fmt = _FIXED[tag]
        return struct.unpack(fmt, f.read(struct.calcsize(fmt)))[0]
    if tag == FLOAT:
        return f.read(4)
    if tag == DOUBLE:
        return f.read(8)
    if tag == BYTES:
        (n,) = struct.unpack(">i", f.read(4))
        return f.read(n)
    if tag == STRING:
        (n,) = struct.unpack(">H", f.read(2))
        return f.read(n)
    if tag == LIST:
        inner = f.read(1)[0]
        (n,) = struct.unpack(">i", f.read(4))
        return (inner, [_read(f, inner) for _ in range(n)])
    if tag == COMPOUND:
        out = Compound()
        while True:
            t = f.read(1)[0]
            if t == END:
                return out
            (n,) = struct.unpack(">H", f.read(2))
            name = f.read(n)
            out.append((name, Tag(t, _read(f, t))))
    if tag == INTS:
        (n,) = struct.unpack(">i", f.read(4))
        return struct.unpack(f">{n}i", f.read(4 * n))
    if tag == LONGS:
        (n,) = struct.unpack(">i", f.read(4))
        return struct.unpack(f">{n}q", f.read(8 * n))
    raise ValueError(f"bad NBT tag {tag}")


def _write(out: list[bytes], tag: int, value: Value) -> None:
    if tag in _FIXED:
        out.append(struct.pack(_FIXED[tag], value))
    elif tag in (FLOAT, DOUBLE):
        out.append(value)  # type: ignore[arg-type]
    elif tag == BYTES:
        out.append(struct.pack(">i", len(value)))  # type: ignore[arg-type]
        out.append(value)  # type: ignore[arg-type]
    elif tag == STRING:
        out.append(struct.pack(">H", len(value)))  # type: ignore[arg-type]
        out.append(value)  # type: ignore[arg-type]
    elif tag == LIST:
        inner, items = value  # type: ignore[misc]
        out.append(bytes([inner]))
        out.append(struct.pack(">i", len(items)))
        for item in items:
            _write(out, inner, item)
    elif tag == COMPOUND:
        for name, t in value:  # type: ignore[union-attr]
            out.append(bytes([t.type]))
            out.append(struct.pack(">H", len(name)))
            out.append(name)
            _write(out, t.type, t.value)
        out.append(b"\x00")
    elif tag == INTS:
        out.append(struct.pack(f">i{len(value)}i", len(value), *value))  # type: ignore[arg-type]
    elif tag == LONGS:
        out.append(struct.pack(f">i{len(value)}q", len(value), *value))  # type: ignore[arg-type]
    else:
        raise ValueError(f"bad NBT tag {tag}")


# ---- helpers for building tags ----

def string(s: str) -> Tag:
    return Tag(STRING, mutf8(s))


def state_tag(name: str, props: Props | None) -> Tag:
    """A palette entry, written as Minecraft writes one: Name, then Properties if there are any."""
    c = Compound()
    c.put("Name", string(name))
    if props:
        p = Compound()
        for k, v in sorted(props.items()):
            p.put(k, string(v))
        c.put("Properties", Tag(COMPOUND, p))
    return Tag(COMPOUND, c)


def parse_state(spec: str) -> tuple[str, Props]:
    """``"ns:block[facing=south,lit=false]"`` as a name and its properties."""
    if "[" not in spec:
        return spec, {}
    name, rest = spec.split("[", 1)
    props = dict(kv.split("=", 1) for kv in rest.rstrip("]").split(",") if kv)
    return name, props


# ---- the template ----

class Template:
    """A structure template read losslessly; see the module's notes."""

    def __init__(self, raw: bytes):
        self.source = raw
        self.gzipped = raw[:2] == b"\x1f\x8b"
        self.payload = gzip.decompress(raw) if self.gzipped else raw
        f = io.BytesIO(self.payload)
        self.root_type = f.read(1)[0]
        (n,) = struct.unpack(">H", f.read(2))
        self.root_name = f.read(n)
        self.root: Compound = _read(f, self.root_type)  # type: ignore[assignment]
        self.trailing = f.read()  # anything after the root tag, kept as it was
        self.gzip_level = _level_of(raw, self.payload) if self.gzipped else None
        self._index: dict[Pos, int] | None = None

    @classmethod
    def load(cls, path: Path) -> "Template":
        return cls(Path(path).read_bytes())

    # -- writing --

    def encode(self) -> bytes:
        out: list[bytes] = [bytes([self.root_type]), struct.pack(">H", len(self.root_name)), self.root_name]
        _write(out, self.root_type, self.root)
        out.append(self.trailing)
        return b"".join(out)

    def pack(self) -> bytes:
        """The file's bytes. Unchanged, the original file itself; changed, gzipped as the original was (its header, its
        deflate level when one reproduces it, else 6), or plain if it was plain."""
        body = self.encode()
        if body == self.payload:
            return self.source
        return self.deflate(body)

    def deflate(self, body: bytes) -> bytes:
        if not self.gzipped:
            return body
        return _gzip(self.source[:10], body, self.gzip_level or 6)

    def save(self, path: Path) -> None:
        path = Path(path)
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(self.pack())

    # -- reading the structure --

    def _list(self, name: str) -> list:
        tag = self.root.get(name)
        if tag is None or tag.type != LIST:
            raise KeyError(f"template has no list {name!r}")
        return tag.value[1]  # type: ignore[index]

    def palette(self) -> list[Compound]:
        """The palette blocks name (the first of ``palettes`` when a template has several)."""
        if self.root.get("palette") is not None:
            return self._list("palette")
        return self._list("palettes")[0][1]

    def blocks(self) -> list[Compound]:
        return self._list("blocks")

    def size(self) -> Pos:
        return tuple(self.root.get("size").value[1])  # type: ignore[union-attr,index,return-value]

    def state(self, i: int) -> tuple[str, Props]:
        entry = self.palette()[i]
        name = entry.get("Name")
        props = entry.get("Properties")
        return (text(name.value) if name else "minecraft:air",  # type: ignore[arg-type]
                {text(k): text(v.value) for k, v in props.value} if props else {})  # type: ignore[union-attr,arg-type]

    def find_states(self, name: str) -> list[int]:
        return [i for i in range(len(self.palette())) if self.state(i)[0] == name]

    def add_state(self, name: str, props: Props | None = None) -> int:
        """The palette index of ``name[props]``, added at the end if no entry matches exactly."""
        want = (name, dict(props or {}))
        for i in range(len(self.palette())):
            if self.state(i) == want:
                return i
        for pal in self._palettes():
            pal.append(state_tag(name, props).value)
        return len(self.palette()) - 1

    def set_state(self, i: int, name: str, props: Props | None = None) -> None:
        """Every block naming palette entry ``i`` becomes ``name[props]`` (in every palette of a multi-palette file)."""
        for pal in self._palettes():
            pal[i] = state_tag(name, props).value

    def _palettes(self) -> list[list]:
        if self.root.get("palette") is not None:
            return [self._list("palette")]
        return [p[1] for p in self._list("palettes")]

    def _pos(self, block: Compound) -> Pos:
        return tuple(block.get("pos").value[1])  # type: ignore[union-attr,index,return-value]

    def index(self) -> dict[Pos, int]:
        if self._index is None:
            self._index = {self._pos(b): i for i, b in enumerate(self.blocks())}
        return self._index

    def block_at(self, pos: Pos) -> tuple[str, Props] | None:
        i = self.index().get(tuple(pos))  # type: ignore[arg-type]
        if i is None:
            return None
        return self.state(self.blocks()[i].get("state").value)  # type: ignore[union-attr,arg-type]

    def nbt_at(self, pos: Pos) -> Compound | None:
        i = self.index().get(tuple(pos))  # type: ignore[arg-type]
        if i is None:
            return None
        tag = self.blocks()[i].get("nbt")
        return tag.value if tag else None  # type: ignore[return-value]

    def set_block(self, pos: Pos, name: str, props: Props | None = None, keep_nbt: bool = False) -> None:
        """Places ``name[props]`` at ``pos`` (a block entry added if there was none, a structure-void cell)."""
        pos = tuple(pos)  # type: ignore[assignment]
        state = self.add_state(name, props)
        i = self.index().get(pos)
        if i is None:
            b = Compound()
            b.put("pos", Tag(LIST, (INT, list(pos))))
            b.put("state", Tag(INT, state))
            self.blocks().append(b)
            self._index[pos] = len(self.blocks()) - 1  # type: ignore[index]
            return
        b = self.blocks()[i]
        was = self.state(b.get("state").value)[0]  # type: ignore[union-attr,arg-type]
        b.put("state", Tag(INT, state))
        if was != name and not keep_nbt:
            b.drop("nbt")

    def clear(self, pos: Pos) -> None:
        """Air at ``pos`` (placed air, so the cell is emptied in the world, not left to the terrain)."""
        self.set_block(pos, "minecraft:air")

    def where(self, names: Iterable[str]) -> Iterator[tuple[Pos, str, Props]]:
        want = set(names)
        for b in self.blocks():
            name, props = self.state(b.get("state").value)  # type: ignore[union-attr,arg-type]
            if name in want:
                yield self._pos(b), name, props


# ---- gzip as the original wrote it ----

def _gzip(header: bytes, body: bytes, level: int) -> bytes:
    """A gzip member with ``header``'s ten fixed bytes (mtime, OS) and a raw deflate stream at ``level``."""
    flags = header[3]
    head = header[:3] + b"\x00" + header[4:10] if flags else header[:10]  # names and comments are not kept
    comp = zlib.compressobj(level, zlib.DEFLATED, -15, 8)
    data = comp.compress(body) + comp.flush()
    return head + data + struct.pack("<II", zlib.crc32(body) & 0xFFFFFFFF, len(body) & 0xFFFFFFFF)


def _level_of(raw: bytes, payload: bytes) -> int | None:
    """The deflate level that reproduces ``raw`` from ``payload`` with its own header, or None if none does."""
    for level in (6, 9, 1, 2, 3, 4, 5, 7, 8):
        if _gzip(raw[:10], payload, level) == raw:
            return level
    return None


# ---- round trip ----

def _templates(target: Path) -> Iterator[tuple[str, bytes]]:
    if target.suffix == ".jar":
        with zipfile.ZipFile(target) as z:
            for n in z.namelist():
                if n.endswith(".nbt") and "/structure" in n:
                    yield f"{target.name}!{n}", z.read(n)
    elif target.is_dir():
        for p in sorted(target.rglob("*.nbt")):
            yield str(p), p.read_bytes()
    else:
        yield str(target), target.read_bytes()


def roundtrip(targets: list[str]) -> int:
    """Reads and rewrites every template unchanged; prints payload and file identity. Exit 1 if any payload differs."""
    files = payload_same = file_same = redeflated = failed = 0
    for t in targets:
        for name, raw in _templates(Path(t)):
            files += 1
            try:
                tpl = Template(raw)
            except Exception as e:  # noqa: BLE001: a template the reader cannot parse is a finding, not a crash
                failed += 1
                print(f"UNREADABLE {name}: {e}")
                continue
            if tpl.encode() == tpl.payload:
                payload_same += 1
            else:
                failed += 1
                print(f"PAYLOAD DIFFERS {name}")
            if tpl.pack() == raw:
                file_same += 1
            if tpl.gzip_level is not None or not tpl.gzipped:
                redeflated += 1
    print(f"{files} templates: NBT payload re-encoded byte-identical {payload_same}; file written back byte-identical "
          f"{file_same}; re-compressed from the tree byte-identical {redeflated} (the rest were not written by zlib "
          f"at a standard level, so a changed file differs from them in its deflate bytes only); failed {failed}")
    return 1 if failed else 0


if __name__ == "__main__":
    if len(sys.argv) < 3 or sys.argv[1] != "roundtrip":
        print(__doc__)
        sys.exit(2)
    sys.exit(roundtrip(sys.argv[2:]))
