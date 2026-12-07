#!/usr/bin/env python3
"""Every hook row cites an open issue (#2644, from #2490's tracking hygiene).

A `hook` row is behaviour nobody has built or checked yet, and the issue it cites is where that work lives. A hook row
citing only closed issues is either done (flip it to its final change: `keep` with its verb, or the `cut`/`hide`/
`merge` the hook was waiting on) or its work moved (point it at the issue that carries it now).

build.py stays offline, so it reads a saved list of open issue numbers, open_issues.txt beside this file. Refresh it
with

    python3 tools/progression/hook_issues.py --refresh     # needs the GitHub CLI (gh) and network

A row citing an issue newer than the list also fails until the list is refreshed; the message says so. Without the
list the check is skipped with a note. Run alone (no arguments) it lists the rows that fail.
"""
import os
import re
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OPEN_ISSUES = os.path.join(HERE, "open_issues.txt")
ISSUE = re.compile(r"#(\d{1,5})\b")
FIELDS = ("replaced_by", "notes", "gate", "station")


def load(path=OPEN_ISSUES):
    """The saved open issue numbers, or None when there is no list."""
    if not os.path.exists(path):
        return None
    with open(path, encoding="utf-8") as fh:
        return {int(t) for line in fh if not line.startswith("#") for t in line.split() if t.isdigit()}


def cited(row):
    return {int(n) for f in FIELDS for n in ISSUE.findall(row.get(f, "") or "")}


def errors(rows, open_issues):
    """One message per hook row whose cited issues are all closed (or none is cited)."""
    out = []
    newest = max(open_issues, default=0)
    for r in rows:
        if r.get("change") != "hook":
            continue
        refs = cited(r)
        if refs & open_issues:
            continue
        where = f"{r['_family']}.csv:{r['_line']}"
        if not refs:
            out.append(f"{where}: hook row {r['item']} cites no issue; name the open issue that carries it")
        elif max(refs) > newest:
            out.append(f"{where}: hook row {r['item']} cites #{max(refs)}, newer than open_issues.txt; "
                       "run python3 tools/progression/hook_issues.py --refresh")
        else:
            closed = ", ".join(f"#{n}" for n in sorted(refs))
            out.append(f"{where}: hook row {r['item']} cites only closed {closed}: flip it to its final change, "
                       "or point it at the open issue its work moved to")
    return out


def refresh(path=OPEN_ISSUES):
    nums = subprocess.run(["gh", "issue", "list", "--state", "open", "--limit", "5000", "--json", "number",
                           "-q", ".[].number"], check=True, capture_output=True, text=True).stdout.split()
    with open(path, "w", encoding="utf-8") as fh:
        fh.write("# Open issue numbers, for build.py's hook-row check (hook_issues.py, #2644).\n"
                 "# Refresh: python3 tools/progression/hook_issues.py --refresh\n")
        fh.write("\n".join(str(n) for n in sorted(int(n) for n in nums)) + "\n")
    print(f"{len(nums)} open issues saved to {os.path.relpath(path)}")


def main(argv):
    if "--refresh" in argv:
        refresh()
        return 0
    import build  # noqa: E402  (same folder)
    rows, _ = build.read_rows()
    have = load()
    if have is None:
        print("no open_issues.txt: run with --refresh")
        return 1
    bad = errors(rows, have)
    print("\n".join(bad))
    print(f"{len(bad)} hook rows without an open issue")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.path.insert(0, HERE)
    sys.exit(main(sys.argv[1:]))
