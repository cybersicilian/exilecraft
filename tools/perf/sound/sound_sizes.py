"""Generate conservative PCM allocation hints from top-level mod resources (Python 3.11+)."""
import json
from pathlib import Path
import sys
import tomllib
from zipfile import ZipFile


def clips(z, namespace):
    definitions = f"assets/{namespace}/sounds.json"
    if definitions not in z.namelist():
        return
    static = set()
    for event in json.loads(z.read(definitions).decode("utf-8-sig")).values():
        for entry in event.get("sounds", []):
            if isinstance(entry, str):
                entry = {"name": entry}
            if entry.get("type", "file") != "file" or entry.get("stream", False):
                continue
            owner, _, path = entry["name"].partition(":")
            if owner == namespace and path:
                static.add(f"sounds/{path}.ogg")
    for path in static:
        name = f"assets/{namespace}/{path}"
        if name not in z.NameToInfo:
            continue
        size = z.getinfo(name).file_size
        if not 0 < size <= 16 << 20:
            continue
        with z.open(name) as sound:
            head = sound.read(64)
            if head[:6] != b"OggS\x00\x02" or head[26:35] != b"\x01\x1e\x01vorbis":
                continue
            channels = head[39]
            if channels not in (1, 2):
                continue
            sound.seek(max(0, size - 65307))
            tail = sound.read()
        pos = tail.rfind(b"OggS\x00")
        if pos < 0 or pos + 27 > len(tail):
            continue
        page = tail[pos:]
        if not page[5] & 4 or head[14:18] != page[14:18]:
            continue
        body = 27 + page[26]
        if body + sum(page[27:body]) != len(page):
            continue
        count = int.from_bytes(page[6:14], "little") * channels * 2
        if 524288 <= count <= 32 << 20:
            yield f"{namespace}:{path}", (size, count)


def collect(mods):
    rows = {}
    for jar in sorted(mods.glob("*.jar")):
        with ZipFile(jar) as z:
            meta = "META-INF/neoforge.mods.toml"
            if meta not in z.NameToInfo:
                continue
            namespace = tomllib.loads(z.read(meta).decode("utf-8-sig"))["mods"][0]["modId"]
            for key, sizes in clips(z, namespace):
                rows[key] = sizes if key not in rows else None
    return sorted((key, *sizes) for key, sizes in rows.items() if sizes)


if __name__ == "__main__":
    for row in collect(Path(sys.argv[1]) / "mods"):
        print(*row, sep="\t")
