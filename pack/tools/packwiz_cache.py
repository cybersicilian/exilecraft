#!/usr/bin/env python3
"""Check, and if need be rebuild, packwiz's download cache index (#3156).

    python3 pack/tools/packwiz_cache.py check     exit 1 if the index is damaged
    python3 pack/tools/packwiz_cache.py repair    rebuild a damaged index from the cached files (keeps the old one)

packwiz keeps every downloaded file as <cache>/XX/<rest of its sha256> and an index.json beside them whose "Hashes"
holds parallel columns (length-bytes, sha1, sha256, sha512), one row per file. packwiz takes no lock on it, so two runs
at once (export.sh, install-instance.sh, a `packwiz refresh`) can leave columns of different lengths or empty rows; then
`packwiz modrinth export` panics in CacheIndexHandle.Path. pack/tools/packwiz-lock.sh keeps the pack's own scripts to
one packwiz at a time; this repairs an index a run outside them damaged. Rebuilding from the files themselves means
nothing is downloaded again.

PACKWIZ_CACHE overrides the cache folder (default: ~/Library/Caches/packwiz/cache, else ~/.cache/packwiz/cache).
"""
from __future__ import annotations

import hashlib
import json
import os
import sys
import time

COLUMNS = ("length-bytes", "sha1", "sha256", "sha512")


def cache_dir() -> str:
    env = os.environ.get("PACKWIZ_CACHE")
    if env:
        return env
    mac = os.path.expanduser("~/Library/Caches/packwiz/cache")
    return mac if os.path.isdir(mac) else os.path.expanduser("~/.cache/packwiz/cache")


def problems(index: dict) -> list[str]:
    hashes = index.get("Hashes")
    if not isinstance(hashes, dict):
        return ["no Hashes table"]
    out = []
    lengths = {c: len(hashes.get(c) or []) for c in COLUMNS}
    if len(set(lengths.values())) > 1:
        out.append("columns differ in length: " + ", ".join(f"{c} {n}" for c, n in lengths.items()))
    for c in COLUMNS:
        empty = sum(1 for v in hashes.get(c) or [] if not v)
        if empty:
            out.append(f"{empty} empty {c} row(s)")
    return out


def rebuild(cache: str) -> dict:
    rows = []
    for top in sorted(os.listdir(cache)):
        sub = os.path.join(cache, top)
        if len(top) != 2 or not os.path.isdir(sub):
            continue
        for rest in sorted(os.listdir(sub)):
            path = os.path.join(sub, rest)
            data = open(path, "rb").read()
            sha256 = hashlib.sha256(data).hexdigest()
            if sha256 != top + rest:
                print(f"skipped {top}/{rest}: its content hashes to {sha256}", file=sys.stderr)
                continue
            rows.append((str(len(data)), hashlib.sha1(data).hexdigest(), sha256, hashlib.sha512(data).hexdigest()))
    return {"Version": 2, "Hashes": {c: [r[i] for r in rows] for i, c in enumerate(COLUMNS)}}


def main(argv: list[str]) -> int:
    cmd = argv[1] if len(argv) > 1 else "check"
    cache = cache_dir()
    path = os.path.join(cache, "index.json")
    if not os.path.exists(path):
        print(f"no packwiz cache index at {path}: nothing to check")
        return 0
    try:
        found = problems(json.load(open(path, encoding="utf-8")))
    except json.JSONDecodeError as e:
        found = [f"not JSON ({e})"]
    if cmd == "check":
        for p in found:
            print(f"packwiz cache index {path}: {p}", file=sys.stderr)
        return 1 if found else 0
    if cmd != "repair":
        print(__doc__, file=sys.stderr)
        return 2
    if not found:
        print("packwiz cache index is sound; left as it is")
        return 0
    kept = f"{path}.corrupt-{time.strftime('%Y-%m-%d-%H%M%S')}"
    os.replace(path, kept)
    fresh = rebuild(cache)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(fresh, f)
    print(f"rebuilt {path} from {len(fresh['Hashes']['sha256'])} cached files ({'; '.join(found)}); old index kept as {kept}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
