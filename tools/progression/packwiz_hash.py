#!/usr/bin/env python3
"""Keep packwiz's hashes in step with the pack files a generator rewrites.

    python3 tools/progression/packwiz_hash.py --check    exit 1 when a listed file's hash is stale
    python3 tools/progression/packwiz_hash.py --write    rewrite the stale hashes

pack/index.toml carries the sha256 of every file it lists, and pack/pack.toml carries index.toml's. A generator that
rewrites a file under pack/ without `packwiz refresh` (unload.py writes config/exile_compat/unload.json) leaves the old
hash there, and a packwiz-installer client then refuses the file (cf1c27b4, #1403). This touches only the hash lines:
it adds and removes no entry, so a new or deleted pack file still needs `packwiz refresh`.
"""
import hashlib, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
PACK = os.path.join(ROOT, "pack")
ENTRY = re.compile(r'(\[\[files\]\]\nfile = "([^"\n]+)"\nhash = ")([0-9a-f]{64})(")')
INDEX_HASH = re.compile(r'(\[index\]\nfile = "index\.toml"\nhash-format = "sha256"\nhash = ")([0-9a-f]{64})(")')


def sha(path):
    with open(path, "rb") as f:
        return hashlib.sha256(f.read()).hexdigest()


def main(argv):
    if len(argv) != 1 or argv[0] not in ("--check", "--write"):
        sys.exit(__doc__)
    write = argv[0] == "--write"
    index_path, pack_path = os.path.join(PACK, "index.toml"), os.path.join(PACK, "pack.toml")
    index = open(index_path, encoding="utf-8").read()
    stale, missing = [], []

    def fix(m):
        path = os.path.join(PACK, m.group(2))
        if not os.path.isfile(path):
            missing.append(m.group(2))
            return m.group(0)
        now = sha(path)
        if now != m.group(3):
            stale.append(m.group(2))
        return m.group(1) + now + m.group(4)

    fixed = ENTRY.sub(fix, index)
    if write and fixed != index:
        open(index_path, "w", encoding="utf-8").write(fixed)
    pack = open(pack_path, encoding="utf-8").read()
    m = INDEX_HASH.search(pack)
    if not m:
        sys.exit("pack.toml: no sha256 [index] hash to keep")
    now = hashlib.sha256((fixed if write else index).encode("utf-8")).hexdigest()
    if now != m.group(2):
        stale.append("index.toml (in pack.toml)")
        if write:
            open(pack_path, "w", encoding="utf-8").write(pack[:m.start(2)] + now + pack[m.end(2):])
    for f in missing:
        print(f"packwiz_hash: index.toml lists {f}, which is not in pack/: run packwiz refresh", file=sys.stderr)
    for f in stale:
        print(f"packwiz_hash: {'rewrote' if write else 'stale'} hash of {f}")
    if not stale and not missing:
        print("packwiz_hash: every listed hash is current")
    return 1 if missing or (stale and not write) else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
