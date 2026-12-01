"""Write a generator's own ledger rows without touching anyone else's (#1040, #1041).

Generators used to rewrite a whole ledger CSV: keep every row whose mod isn't theirs, then append their own. That
dropped rows other tools and people had written under the same mod (gen_trek.py took 141 structure_loot rows with it;
fit_dungeons_and_taverns.py five hand-written ones). upsert() instead replaces the rows whose item the generator
writes, in place, keeps every other line byte for byte (line endings included), and appends what is new.

    upsert(path, rows, owned=None) -> (replaced, added, removed)
    merge(raw, rows, owned=None) -> (text, (replaced, added, removed))   # the same on a string, writes nothing

merge() is for a generator with a --check mode: it compares the text itself.

Two guards keep a family generator and its hand-edited CSV from drifting apart (#1292, #1293):

    render(cols, rows, eol) -> str               # the CSV text csv.DictWriter writes (CRLF unless eol says)
    emit(path, text, source, argv=sys.argv) -> exit code
        writes text to path, or with --check writes nothing and fails (printing the diff) when the file differs
    retire(path, source, argv=sys.argv)
        for a generator that no longer reproduces its CSV: exits "retired: edit the CSV" unless --force-overwrite

rows: dicts keyed by the CSV's columns (missing columns are blank). owned: an optional predicate on an existing row;
rows it accepts that the generator no longer writes are removed (for a generator that owns a whole set of ids,
such as every `structure:<ns>:*` it places). Without it nothing is removed.
"""
import csv
import difflib
import io
import os
import sys

FORCE = "--force-overwrite"


def _line(head, row):
    buf = io.StringIO()
    csv.writer(buf, lineterminator="").writerow([row.get(c, "") for c in head])
    return buf.getvalue()


def upsert(path, rows, owned=None):
    with open(path, "rb") as f:
        raw = f.read().decode("utf-8")
    text, counts = merge(raw, rows, owned)
    if text != raw:
        with open(path, "wb") as f:
            f.write(text.encode("utf-8"))
    return counts


def merge(raw, rows, owned=None):
    lines = raw.splitlines(keepends=True)
    head = next(csv.reader([lines[0].rstrip("\r\n")]))
    eol = lines[0][len(lines[0].rstrip("\r\n")):] or "\n"
    want = {r["item"]: r for r in rows}
    seen, out, replaced, removed = set(), [lines[0]], 0, 0
    for line in lines[1:]:
        body = line.rstrip("\r\n")
        try:
            old = dict(zip(head, next(csv.reader([body]))))
        except (csv.Error, StopIteration):
            out.append(line)
            continue
        item = old.get("item")
        if item in want and item not in seen:
            seen.add(item)
            new = _line(head, want[item])
            replaced += new != body
            out.append(new + (line[len(body):] or eol))
        elif owned and item not in want and owned(old):
            removed += 1
        else:
            out.append(line)
    if out and not out[-1].endswith(("\n", "\r")):
        out[-1] += eol
    added = [r for i, r in want.items() if i not in seen]
    out += [_line(head, r) + eol for r in added]
    return "".join(out), (replaced, len(added), removed)


def render(cols, rows, eol="\r\n"):
    buf = io.StringIO()
    w = csv.DictWriter(buf, fieldnames=cols, lineterminator=eol)
    w.writeheader()
    w.writerows(rows)
    return buf.getvalue()


def _rel(path):
    from repo_paths import REPO
    return os.path.relpath(path, REPO)


def emit(path, text, source, argv=None):
    """Write a generator's whole output, or with --check compare it byte for byte (line endings count)."""
    argv = sys.argv if argv is None else argv
    if "--check" not in argv:
        with open(path, "w", newline="", encoding="utf-8") as f:
            f.write(text)
        print(f"wrote {_rel(path)}")
        return 0
    cur = open(path, newline="", encoding="utf-8").read() if os.path.exists(path) else ""
    if cur == text:
        print(f"{_rel(path)} matches {source}")
        return 0
    diff = list(difflib.unified_diff(cur.split("\n"), text.split("\n"), "committed", "generated", n=0, lineterm=""))[2:]
    print(f"{_rel(path)} differs from {source} (line endings count): fold the edit into the generator, or regenerate")
    print("\n".join(ln.replace("\r", "\\r") for ln in diff[:40]))
    return 1


def retire(path, source, argv=None):
    """Stop a retired generator before it writes anything: its output is kept by hand now (#1293). With --force-overwrite
    it returns (after taking the flag out of argv) and the generator runs as before."""
    argv = sys.argv if argv is None else argv
    if FORCE in argv:
        argv.remove(FORCE)  # the generator parses its arguments as it always did
        return
    sys.exit(f"retired: edit {_rel(path)} directly. {source} no longer reproduces it, so a run would undo later "
             f"edits (#1293); {FORCE} runs it anyway (then read the diff).")


if __name__ == "__main__":  # self-check
    import os, tempfile
    with tempfile.TemporaryDirectory() as d:
        p = os.path.join(d, "x.csv")
        open(p, "wb").write(b"mod,item,notes\r\nt,a,old\r\nt,keep,hand\r\nu,b,other\r\nt,gone,x\r\n")
        r = upsert(p, [{"mod": "t", "item": "a", "notes": "new"}, {"mod": "t", "item": "c", "notes": "added"}],
                   owned=lambda row: row["item"] == "gone")
        assert r == (1, 1, 1), r
        assert open(p, "rb").read() == b"mod,item,notes\r\nt,a,new\r\nt,keep,hand\r\nu,b,other\r\nt,c,added\r\n"
        assert upsert(p, [{"mod": "t", "item": "a", "notes": "new"}]) == (0, 0, 0)
        text, _ = merge("mod,item,notes\n", [{"mod": "t", "item": "z"}])
        assert text == "mod,item,notes\nt,z,\n", text
    print("ok")
