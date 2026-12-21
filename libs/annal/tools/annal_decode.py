#!/usr/bin/env python3
"""A reference reader for an Annal log folder, written from WAIST.md alone (no Annal code).

    python3 tools/annal_decode.py DIR [--rows] [--branch=NAME]

Prints `rows N segments S head H plain P` (the line `--example fixture` prints) and, with --rows, each row as JSON.
Hashes are checked when the `blake3` module is installed; without it the structure is still checked and the line
says `hashes unchecked`.
"""
import json
import pathlib
import sys

try:
    from blake3 import blake3
except ImportError:
    blake3 = None

M64 = (1 << 64) - 1


class Bad(Exception):
    pass


class Reader:
    def __init__(self, buf):
        self.buf, self.pos = buf, 0

    def left(self):
        return len(self.buf) - self.pos

    def take(self, n):
        if n > self.left():
            raise Bad("cut short")
        out = self.buf[self.pos:self.pos + n]
        self.pos += n
        return out

    def varint(self):
        v = shift = 0
        while True:
            b = self.take(1)[0]
            if shift == 63 and b > 1:
                raise Bad("varint too long")
            v |= (b & 0x7F) << shift
            if not b & 0x80:
                if b == 0 and shift:
                    raise Bad("varint not minimal")
                return v
            shift += 7

    def blob(self):
        return self.take(self.varint())

    def done(self):
        if self.left():
            raise Bad("bytes left over")


def value(r, depth=0):
    if depth > 64:
        raise Bad("too deep")
    tag = r.take(1)[0]
    if tag == 0:
        return None
    if tag in (1, 2):
        return tag == 2
    if tag == 3:
        return r.varint()
    if tag == 4:
        return -(r.varint() + 1)
    if tag == 5:
        return {"fix": int.from_bytes(r.take(8), "little", signed=True)}
    if tag == 6:
        return r.blob()
    if tag == 7:
        return r.blob().decode("utf-8")
    if tag == 8:
        return [value(r, depth + 1) for _ in range(r.varint())]
    if tag == 9:
        out, last = [], None
        for _ in range(r.varint()):
            start = r.pos
            key = value(r, depth + 1)
            enc = r.buf[start:r.pos]
            if last is not None and enc <= last:
                raise Bad("map keys out of order")
            last = enc
            out.append((key, value(r, depth + 1)))
        return {"map": out}
    raise Bad(f"tag {tag}")


def check(row):
    roles, causes = row["roles"], row["causes"]
    if any(a >= b for a, b in zip(roles, roles[1:])) or any(a >= b for a, b in zip(causes, causes[1:])):
        raise Bad("roles or causes out of order")
    if causes and causes[-1] >= row["seq"]:
        raise Bad("a cause does not point backward")
    return row


def back(seq, distance):
    if distance == 0 or distance > seq:
        raise Bad("a cause does not point backward")
    return seq - distance


def row(r):
    seq, kind, time, precision = r.varint(), r.varint(), r.varint(), r.take(1)[0]
    roles = [(r.varint(), r.varint()) for _ in range(r.varint())]
    causes = [back(seq, r.varint()) for _ in range(r.varint())]
    return check(dict(seq=seq, kind=kind, time=time, precision=precision, roles=roles, causes=causes, payload=r.blob()))


def segment(buf):
    r = Reader(buf)
    if r.take(8) != b"ANNALSG1":
        raise Bad("not a segment")
    prev, first, count = r.take(32), r.varint(), r.varint()
    kinds, times, precisions, role_counts, roles, cause_counts, causes, lens, payloads = (Reader(r.blob()) for _ in range(9))
    r.done()
    rows, time = [], 0
    for i in range(count):
        seq = first + i
        zz = times.varint()
        time += (zz >> 1) ^ -(zz & 1)
        rows.append(check(dict(
            seq=seq, kind=kinds.varint(), time=time, precision=precisions.take(1)[0],
            roles=[(roles.varint(), roles.varint()) for _ in range(role_counts.varint())],
            causes=[back(seq, causes.varint()) for _ in range(cause_counts.varint())],
            payload=payloads.take(lens.varint()))))
    for column in (kinds, times, precisions, role_counts, roles, cause_counts, causes, lens, payloads):
        column.done()
    return prev, rows


def read_log(folder, branch=None):
    folder = pathlib.Path(folder)
    rows, head, segments = [], bytes(32), 0
    manifest = folder / "MANIFEST"
    name = branch or "canon"
    if manifest.exists():
        r = Reader(manifest.read_bytes())
        tag, current, branches = value(r)
        r.done()
        if tag != "annal-manifest-1":
            raise Bad("unknown manifest")
        name = branch or current
        entries, _snapshots = dict(branches["map"])[name]
        for entry in entries:
            seg_id, first, count = entry[:3]
            # A compacted segment names the chain id it stands for as a fourth field.
            closes = entry[3] if len(entry) > 3 else seg_id
            buf = (folder / f"seg-{first:016x}-{seg_id.hex()[:16]}").read_bytes()
            if blake3 and blake3(buf).digest() != seg_id:
                raise Bad(f"segment at {first} does not match its id")
            prev, seg_rows = segment(buf)
            if prev != head or first != len(rows) or count != len(seg_rows):
                raise Bad(f"segment at {first} breaks the chain")
            rows += seg_rows
            head, segments = closes, segments + 1
    tail = folder / f"tail-{name}.wal"
    if tail.exists():
        r = Reader(tail.read_bytes())
        while r.left():
            try:
                body = r.blob()
                batch = not body
                if batch:
                    body = r.blob()
                tag = r.take(4)
                if blake3 and blake3(body).digest()[:4] != tag:
                    break
                pending = []
                if batch:
                    frames = Reader(body)
                    while frames.left():
                        item = frames.blob()
                        if not item:
                            raise Bad("empty or nested batch")
                        item_tag = frames.take(4)
                        if blake3 and blake3(item).digest()[:4] != item_tag:
                            raise Bad("bad row tag")
                        inner = Reader(item)
                        pending.append(row(inner))
                        inner.done()
                    if not pending:
                        raise Bad("empty batch")
                else:
                    inner = Reader(body)
                    pending.append(row(inner))
                    inner.done()
            except Bad:
                break
            for one in pending:
                if one["seq"] == len(rows):
                    rows.append(one)
    return rows, head, segments


def plain(rows):
    acc = 0
    for r in rows:
        acc = (acc * 31 + r["seq"] + r["kind"] + r["time"] + r["precision"] + sum(a + b for a, b in r["roles"])
               + sum(r["causes"]) + sum(r["payload"])) & M64
    return acc


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    branch = next((a.split("=", 1)[1] for a in sys.argv[1:] if a.startswith("--branch=")), None)
    rows, head, segments = read_log(args[0], branch)
    for r in rows:
        payload = value(Reader(r["payload"])) if r["payload"] else None
        if "--rows" in sys.argv:
            print(json.dumps({**r, "payload": payload}, default=lambda b: b.hex(), ensure_ascii=False))
    note = "" if blake3 else " (hashes unchecked: pip install blake3)"
    print(f"rows {len(rows)} segments {segments} head {head.hex()} plain {plain(rows)}{note}")


if __name__ == "__main__":
    main()
