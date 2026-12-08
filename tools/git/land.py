#!/usr/bin/env python3
"""Land your own paths on main without touching the shared index.

On a loaded machine `git read-tree` into a temporary index can take ten minutes or more, because it writes
every entry in the repository. This builds the new tree with `git ls-tree` and `git mktree`, along the
changed paths only, then moves main by compare-and-swap (`update-ref NEW OLD`) and retries when main moved.

    tools/git/land.py -m MSGFILE [--compose PATH=SCRIPT]... [--base REV] PATH...

PATH          a file or folder in the working copy; its current content lands. A path gone from the working
              copy is removed from main.
--compose     PATH gets main's own text run through SCRIPT (`python3 SCRIPT FILE` edits FILE in place). Use it
              for a shared file other sessions also edit (HANDOFF.md, DESIGN-CALLS.md): only your lines land.
--base REV    refuse if main changed any PATH since REV (another session landed it meanwhile).
--no-reset    leave the shared index as it is (default: `git reset -q NEW -- paths` so it matches).
"""
from __future__ import annotations

import argparse
import os
import subprocess
import sys
import tempfile

Change = tuple[str, str] | None  # (mode, blob sha), or None to remove


def git(*args: str, data: bytes | None = None) -> bytes:
    return subprocess.run(["git", *args], input=data, capture_output=True, check=True).stdout


def files_under(path: str) -> list[str]:
    if os.path.isdir(path):
        return sorted(os.path.join(d, f) for d, _, fs in os.walk(path) for f in fs)
    return [path]


def tracked_under(rev: str, path: str) -> list[str]:
    out = git("ls-tree", "-r", "-z", "--name-only", rev, "--", path).decode()
    return [p for p in out.split("\0") if p]


def blob_of(path: str) -> str:
    return git("hash-object", "-w", "--path", path, "--", path).decode().strip()


Entries = dict[str, tuple[str, str, str]]  # name -> (mode, kind, sha)
_listed: dict[str, Entries] = {}  # trees read once, kept across retries (a tree's sha fixes its entries)


def entries_of(tree: str) -> Entries:
    if tree not in _listed:
        found: Entries = {}
        for rec in git("ls-tree", "-z", tree).decode().split("\0"):
            if rec:
                meta, name = rec.split("\t", 1)
                mode, kind, sha = meta.split(" ")
                found[name] = (mode, kind, sha)
        _listed[tree] = found
    return _listed[tree]


def update(tree: str | None, changes: dict[str, Change]) -> str | None:
    """The tree `tree` with `changes` (paths relative to it) applied; None when it ends up empty."""
    entries: Entries = dict(entries_of(tree)) if tree else {}
    nested: dict[str, dict[str, Change]] = {}
    for path, change in changes.items():
        head, _, rest = path.partition("/")
        if rest:
            nested.setdefault(head, {})[rest] = change
        elif change is None:
            entries.pop(head, None)
        else:
            entries[head] = (change[0], "blob", change[1])
    for name, sub in nested.items():
        old = entries.get(name)
        new = update(old[2] if old and old[1] == "tree" else None, sub)
        if new is None:
            entries.pop(name, None)
        else:
            entries[name] = ("040000", "tree", new)
    if not entries:
        return None
    body = "".join(f"{m} {k} {s}\t{n}\0" for n, (m, k, s) in entries.items())
    return git("mktree", "-z", data=body.encode()).decode().strip()


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("-m", "--message", required=True, help="file holding the commit message")
    ap.add_argument("--compose", action="append", default=[], metavar="PATH=SCRIPT")
    ap.add_argument("--base")
    ap.add_argument("--tries", type=int, default=12)
    ap.add_argument("--no-reset", action="store_true")
    ap.add_argument("paths", nargs="*")
    a = ap.parse_args()
    os.chdir(git("rev-parse", "--show-toplevel").decode().strip())
    composed = dict(c.split("=", 1) for c in a.compose)
    # The working copy's blobs are hashed once: they do not depend on where main is.
    first = git("rev-parse", "refs/heads/main").decode().strip()
    mine: dict[str, Change] = {}
    for p in a.paths:
        for f in sorted(set(files_under(p)) | set(tracked_under(first, p))):
            mine[f] = ("100755" if os.access(f, os.X_OK) else "100644", blob_of(f)) if os.path.isfile(f) else None
    for attempt in range(1, a.tries + 1):
        old = git("rev-parse", "refs/heads/main").decode().strip()
        changes = dict(mine)
        if a.base:
            moved = git("diff", "--name-only", a.base, old, "--", *changes).decode().split()
            if moved:
                print("main changed these since --base; merge them first:", *moved, sep="\n  ", file=sys.stderr)
                return 3
        for path, script in composed.items():
            with tempfile.NamedTemporaryFile("wb", delete=False, suffix=os.path.basename(path)) as t:
                t.write(git("show", f"{old}:{path}"))
            subprocess.run([sys.executable, script, t.name], check=True)
            changes[path] = ("100644", git("hash-object", "-w", t.name).decode().strip())
            os.unlink(t.name)
        tree = update(git("rev-parse", f"{old}^{{tree}}").decode().strip(), changes)
        new = git("commit-tree", tree, "-p", old, "-F", a.message).decode().strip()
        if subprocess.run(["git", "update-ref", "refs/heads/main", new, old], capture_output=True).returncode == 0:
            print(f"landed {new[:10]} on {old[:10]}: {len(changes)} paths")
            if not a.no_reset:
                subprocess.run(["git", "reset", "-q", new, "--", *changes], check=False)
            return 0
        print(f"main moved, retrying ({attempt}/{a.tries})", file=sys.stderr)
    return 1


if __name__ == "__main__":
    sys.exit(main())
