"""Write a generator's own ledger rows without touching anyone else's (#1040, #1041).

Generators used to rewrite a whole ledger CSV: keep every row whose mod isn't theirs, then append their own. That
dropped rows other tools and people had written under the same mod (gen_trek.py took 141 structure_loot rows with it;
fit_dungeons_and_taverns.py five hand-written ones). upsert() instead replaces the rows whose item the generator
writes, in place, keeps every other line byte for byte (line endings included), and appends what is new.

    upsert(path, rows, owned=None) -> (replaced, added, removed)
    merge(raw, rows, owned=None) -> (text, (replaced, added, removed))   # the same on a string, writes nothing

merge() is for a generator with a --check mode: it compares the text itself.

rows: dicts keyed by the CSV's columns (missing columns are blank). owned: an optional predicate on an existing row;
rows it accepts that the generator no longer writes are removed (for a generator that owns a whole set of ids,
such as every `structure:<ns>:*` it places). Without it nothing is removed.
"""
import csv
import io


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
