#!/usr/bin/env python3
"""Audit: no mixin class in our mods declares a non-private static field or method of its own.

Mixin refuses such a class at load ("contains non-private static field"). The refusal fails its mod's construction,
NeoForge then sends no registry event to any mod, and the game dies later somewhere unrelated: on 5 Dec 2026 a
`public static final int EVERY` in exile_compat's SnowBatchMixin surfaced as Immersive Armors' "Registry is already
frozen" at the first client tick (#2283). Compiling does not catch it; this does.

Allowed: private members; @Shadow and @Overwrite members (they stand for the target's own); members of mixin
interfaces (accessors and invokers); nested types. Shared constants go in a plain class outside the mixin package.

Run: python3 tools/pack-audit/mixin_statics.py   (exit 1 lists the offenders)
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
MIXIN = re.compile(r"^@Mixin\b", re.M)
INTERFACE = re.compile(r"^(?:public\s+)?(?:abstract\s+)?interface\s+\w+", re.M)
# A member declared at the class body's own indentation (four spaces), possibly after annotations on the same line.
MEMBER = re.compile(r"^    (?:@\w+(?:\([^)]*\))?\s+)*((?:(?:public|protected|private|static|final|abstract|"
                    r"synchronized|native|volatile|transient)\s+)+)(?!class\b|interface\b|enum\b|record\b|@interface\b)"
                    r"[\w<>\[\],.? ]+?\s+(\w+)\s*[(=;]")
KEEPS = re.compile(r"@(?:Shadow|Overwrite)\b")


def offenders_in(text):
    """(line, name) for each non-private static member of a mixin class in this source."""
    if not MIXIN.search(text) or INTERFACE.search(text):
        return []
    lines = text.splitlines()
    found = []
    for i, line in enumerate(lines):
        m = MEMBER.match(line)
        if not m:
            continue
        mods = m.group(1).split()
        if "static" not in mods or "private" in mods:
            continue
        # Annotations on the lines straight above (a blank or non-annotation line ends them) or on this line.
        above, j = [line], i - 1
        while j >= 0 and lines[j].strip().startswith("@"):
            above.append(lines[j])
            j -= 1
        if any(KEEPS.search(a) for a in above):
            continue
        found.append((i + 1, m.group(2)))
    return found


def scan(root=ROOT):
    bad = []
    for path in sorted((root / "mods").glob("*/src/main/java/**/*.java")):
        if ".claude" in path.relative_to(root).parts:   # the repo's own path may sit in an agent worktree
            continue
        for line, name in offenders_in(path.read_text(encoding="utf-8")):
            bad.append(f"{path.relative_to(root)}:{line}: {name}")
    return bad


def main():
    bad = scan()
    for b in bad:
        print(f"non-private static member in a mixin: {b}")
    if bad:
        print(f"{len(bad)} offender(s): make each private, or move it to a plain class outside the mixin package")
        return 1
    print("mixin statics: ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())
