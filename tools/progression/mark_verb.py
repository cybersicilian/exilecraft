#!/usr/bin/env python3
"""Mark ledger rows with a verified verb, so check_purpose.py skips them.

    python3 tools/progression/mark_verb.py --verb "worn: a hat from a hat bag" simplehats:* [ID ...]
    python3 tools/progression/mark_verb.py --verb "..." --family gear --act 0 --gate "..." exile_core:coating

An id is matched exactly against the ledger's item column (a glob such as `simplehats:*` matches its own row). A matched
row's notes become `verb: <verb>; <old notes>` (an older `verb:` is replaced). An id with no row of its own gets a copy of
the row that wins for it today (a glob such as `celestech:*`, so its gate, station and skill stay), appended to that
row's file with the verb as its notes; with no row at all it gets a keep row in --family's csv (needs --act and --gate).
Only the touched lines change: the rest of each file is left as is.
"""
import argparse, csv, fnmatch, glob, io, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build
from purpose_passes import VERB


def line_of(row):
    out = io.StringIO()
    csv.writer(out, lineterminator="").writerow(row)
    return out.getvalue()


def main(argv):
    ap = argparse.ArgumentParser()
    ap.add_argument("--verb", required=True)
    ap.add_argument("--family")
    ap.add_argument("--act")
    ap.add_argument("--gate")
    ap.add_argument("ids", nargs="+")
    a = ap.parse_args(argv)
    left = set(a.ids)
    for f in sorted(glob.glob(os.path.join(build.LEDGER, "*.csv"))):
        lines = open(f, newline="", encoding="utf-8").read().split("\n")
        head = next(csv.reader([lines[0]]))
        col, note = head.index("item"), head.index("notes")
        last = {}
        for n, l in enumerate(lines[1:], start=1):
            if l:
                r = next(csv.reader([l]))
                if len(r) > col and r[col] in left:
                    last[r[col]] = n
        for i, n in last.items():
            r = next(csv.reader([lines[n]]))
            r += [""] * (len(head) - len(r))
            old = r[note]
            if VERB.match(old):  # replace the older verb, keep what followed it
                old = old.split(";", 1)[1].strip() if ";" in old else ""
            r[note] = f"verb: {a.verb}" + (f"; {old}" if old else "")
            lines[n] = line_of(r) + ("\r" if lines[n].endswith("\r") else "")  # a CRLF line stays CRLF
            left.discard(i)
            print(f"{os.path.basename(f)}:{n + 1} {i}")
        if last:
            open(f, "w", newline="", encoding="utf-8").write("\n".join(lines))
    if not left:
        return
    # no row of its own: copy the row that wins for it today (a glob), so gate, station and skill stay as they are
    rows, _ = build.read_rows()
    for i in sorted(left):
        win = None
        for r in rows:
            if fnmatch.fnmatchcase(i, r["item"]):  # prefixed ids (structure:, mob:) match only their own globs
                win = r
        if win is None and not (a.family and a.act and a.gate):
            sys.exit(f"no ledger row covers {i}: pass --family, --act and --gate to add a keep row")
        fam = win["_family"] if win else a.family
        f = os.path.join(build.LEDGER, fam + ".csv")
        text = open(f, newline="", encoding="utf-8").read()
        head = next(csv.reader([text.split("\n", 1)[0]]))
        pre = i.split(":")[0] + ":" if i.startswith(build.PREFIXES) else ""
        base = dict(win) if win else dict(mod=i[len(pre):].split(":")[0], kind=pre[:-1] or "item", act=a.act,
                                          gate=a.gate, change="keep", mechanism="none")
        base.update(item=i, notes=f"verb: {a.verb}")
        open(f, "w", newline="", encoding="utf-8").write(
            text.rstrip("\n") + "\n" + line_of([base.get(c, "") for c in head]) + "\n")
        print(f"{fam}.csv (new, from {win['item'] if win else 'flags'}) {i}")


if __name__ == "__main__":
    main(sys.argv[1:])
