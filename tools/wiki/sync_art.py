#!/usr/bin/env python3
"""Refresh art/pixellab-art.zip from the art pipeline's finished art, so the wiki shows it.

    python3 tools/wiki/sync_art.py [OUT_DIR]   # default ~/Documents/Projects/fg27-art/out

Takes every <batch>/.../assets/ tree under out/ (newest batch first: S5 before S4 ...), skipping drafts,
raw and round1 folders, and writes one zip in resource-pack layout. Exits 0 without changes when the
zip is already current, so it is safe to run after every art batch (or from a git hook / cron)."""
import hashlib, io, os, re, sys, zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = Path(sys.argv[1]).expanduser() if len(sys.argv) > 1 else Path("~/Documents/Projects/fg27-art/out").expanduser()
DEST = HERE / "art" / "pixellab-art.zip"
SKIP = re.compile(r"/(drafts|raw|round\d+|S1)(/|$)")


def batches():
    def key(p: Path):
        m = re.match(r"S(\d+)([a-z]?)", p.name)
        return (-(int(m.group(1)) if m else 0), p.name)
    return sorted((p for p in OUT.iterdir() if p.is_dir() and re.match(r"S\d", p.name)), key=key)


def main():
    if not OUT.is_dir():
        sys.exit(f"{OUT} not found")
    files: dict[str, Path] = {}
    for b in batches():
        for root, dirs, names in os.walk(b):
            dirs.sort()
            if SKIP.search(root.replace(os.sep, "/") + "/"):
                continue
            rel_root = Path(root).relative_to(OUT).as_posix()
            if "/assets/" not in "/" + rel_root + "/" and not rel_root.endswith("/assets"):
                continue
            for n in sorted(names):
                if not n.endswith((".png", ".json", ".mcmeta")):
                    continue
                arc = "assets/" + (Path(root) / n).relative_to(OUT).as_posix().split("/assets/", 1)[1]
                files.setdefault(arc, Path(root) / n)
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w", zipfile.ZIP_DEFLATED) as z:
        for arc in sorted(files):
            zi = zipfile.ZipInfo(arc, date_time=(2026, 1, 1, 0, 0, 0))  # fixed time: same art, same bytes
            zi.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(zi, files[arc].read_bytes())
    data = buf.getvalue()
    if DEST.is_file() and hashlib.sha1(DEST.read_bytes()).digest() == hashlib.sha1(data).digest():
        print(f"{DEST.name} is current ({len(files)} files)")
        return
    DEST.parent.mkdir(parents=True, exist_ok=True)
    DEST.write_bytes(data)
    print(f"wrote {DEST} ({len(files)} files, {len(data) // 1024} KB); commit it to publish the art on the wiki")


if __name__ == "__main__":
    main()
