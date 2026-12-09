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
--behind-ok   land a PATH even though its working copy is behind main (see below).
--check       only report which PATHs' working copies are behind main; land nothing (exit 4 if any are).

A working copy falls behind when lines reach main without passing through it (a --compose landing, a
`git reset`, another checkout's push). Landing such a file would quietly take those lines back out of main,
so a PATH whose working copy lacks lines main gained in its last 20 commits touching it is refused, and
named with the lines it lacks (a line the working copy has reworded counts as edited, not lacking).
Bring them into the working copy (or pass --behind-ok when dropping them is
the point). After a --compose landing the same lines are merged into the working copy (`git merge-file`), so
it does not fall behind; on a conflict it is left alone and said so. A landing that would change nothing
makes no commit.
"""
from __future__ import annotations

import argparse
import difflib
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


def rev_blob(rev: str, path: str) -> str | None:
    r = subprocess.run(["git", "rev-parse", "-q", "--verify", f"{rev}:{path}"], capture_output=True)
    return r.stdout.decode().strip() or None


def tracked_under(rev: str, path: str) -> list[str]:
    out = git("ls-tree", "-r", "-z", "--name-only", rev, "--", path).decode()
    return [p for p in out.split("\0") if p]


DEPTH = 20  # main's commits per path searched for lines the working copy lacks


def norm(line: str) -> str:
    """A line as compared: surrounding space and a trailing comma do not count (a JSON entry gains one)."""
    return line.strip().rstrip(",").strip()


def behind(rev: str, path: str) -> list[str]:
    """Lines main's last DEPTH commits on `path` added, still in it at `rev`, but missing from the working copy."""
    try:
        now = git("show", f"{rev}:{path}").decode("utf-8", "replace").splitlines()
        have = open(path, encoding="utf-8", errors="replace").read().splitlines()
    except (subprocess.CalledProcessError, OSError):
        return []  # new on either side: nothing to fall behind
    log = git("log", f"-n{DEPTH}", "-p", "-U0", "--format=", "--no-color", "--no-renames", rev, "--", path)
    present, held = {norm(x) for x in now}, {norm(x) for x in have}
    own = sorted(held - present)  # lines only the working copy has: its own edits
    out: list[str] = []
    for raw in log.decode("utf-8", "replace").splitlines():
        if not raw.startswith("+") or raw.startswith("+++"):
            continue
        n = norm(raw[1:])
        if len(n) > 3 and any(c.isalnum() for c in n) and n in present and n not in held and n not in out:
            if not difflib.get_close_matches(n, own, n=1, cutoff=0.6):  # a close own line: edited, not missing
                out.append(n)
    return out


def report(path: str, lines: list[str], what: str) -> None:
    print(f"{path}: {what}, {len(lines)} line(s) main has that the working copy lacks, e.g.", file=sys.stderr)
    for x in lines[:3]:
        print(f"    {x[:110]}", file=sys.stderr)


def catch_up(path: str, old: str, new: str) -> None:
    """Merge what main gained from `old` to `new` in `path` into its working copy, keeping uncommitted lines."""
    if not os.path.isfile(path):
        return
    with tempfile.TemporaryDirectory() as d:
        base, theirs = os.path.join(d, "base"), os.path.join(d, "theirs")
        for f, rev in ((base, old), (theirs, new)):
            with open(f, "wb") as fh:
                fh.write(git("show", f"{rev}:{path}"))
        r = subprocess.run(["git", "merge-file", "-p", path, base, theirs], capture_output=True)
    if r.returncode == 0:
        with open(path, "wb") as fh:
            fh.write(r.stdout)
    else:
        print(f"{path}: landed on main, but your lines did not merge into the working copy cleanly; "
              f"left it alone (merge them in by hand)", file=sys.stderr)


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
    ap.add_argument("-m", "--message", help="file holding the commit message")
    ap.add_argument("--compose", action="append", default=[], metavar="PATH=SCRIPT")
    ap.add_argument("--base")
    ap.add_argument("--tries", type=int, default=12)
    ap.add_argument("--no-reset", action="store_true")
    ap.add_argument("--behind-ok", action="store_true")
    ap.add_argument("--check", action="store_true")
    ap.add_argument("paths", nargs="*")
    a = ap.parse_args()
    if not a.check and not a.message:
        ap.error("-m is required unless --check")
    os.chdir(git("rev-parse", "--show-toplevel").decode().strip())
    composed = dict(c.split("=", 1) for c in a.compose)
    # The working copy's blobs are hashed once: they do not depend on where main is.
    first = git("rev-parse", "refs/heads/main").decode().strip()
    mine: dict[str, Change] = {}
    for p in a.paths:
        for f in sorted(set(files_under(p)) | set(tracked_under(first, p))):
            mine[f] = ("100755" if os.access(f, os.X_OK) else "100644", blob_of(f)) if os.path.isfile(f) else None
    stale = 0
    for f, change in mine.items():
        if change and change[1] != rev_blob(first, f) and (lines := behind(first, f)):
            stale += 1
            report(f, lines, "working copy behind main" + ("" if a.check or a.behind_ok else ", refused"))
    for f in composed:
        if (lines := behind(first, f)):
            report(f, lines, "working copy behind main (composed from main, so it still lands)")
    if a.check:
        return 4 if stale else 0
    if stale and not a.behind_ok:
        print("nothing landed: bring main's lines into those files, or pass --behind-ok", file=sys.stderr)
        return 4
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
        if tree == git("rev-parse", f"{old}^{{tree}}").decode().strip():
            print("nothing to land: main already has these paths as given", file=sys.stderr)
            return 0
        new = git("commit-tree", tree, "-p", old, "-F", a.message).decode().strip()
        if subprocess.run(["git", "update-ref", "refs/heads/main", new, old], capture_output=True).returncode == 0:
            print(f"landed {new[:10]} on {old[:10]}: {len(changes)} paths", flush=True)
            if not a.no_reset:
                subprocess.run(["git", "reset", "-q", new, "--", *changes], check=False)
            for path in composed:
                catch_up(path, old, new)
            return 0
        print(f"main moved, retrying ({attempt}/{a.tries})", file=sys.stderr)
    return 1


if __name__ == "__main__":
    sys.exit(main())
