"""Write a generated Markdown report, split into parts when it is too big for one document (#1069).

Composite keeps docs under a size limit; reports past it used to be split afterwards by `ej handoff split`, so a
regeneration put the whole file back and only that command (not available everywhere) could split it again. The
generators now split as they write, in the same form: the report keeps its preamble (everything before the first
`## `) and a list of parts; each part is a run of whole `## ` sections in `<stem>/<slug>.md` beside it.

    files = render(path, text)          # {path: text} for every file the report needs, nothing written
    stale = write(path, text)           # writes them, removes parts a previous split left; returns changed paths
    check(path, text) -> list[str]      # paths a write would change (an empty list: the committed report is current)
"""
import os
import re

LIMIT = 40_000  # bytes per file; Composite's limit is 60 KB, and a part headed by a big table needs the headroom
MARK = "split there to stay under the size limit"


def _slug(title: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-") or "part"


def render(path: str, text: str, limit: int = LIMIT) -> dict[str, str]:
    if len(text.encode()) <= limit:
        return {path: text}
    head, *rest = re.split(r"(?m)^(?=## )", text)
    title = re.match(r"# (.+)", head).group(1).strip() if head.startswith("# ") else os.path.basename(path)
    stem = os.path.splitext(os.path.basename(path))[0]
    folder = os.path.join(os.path.dirname(path), stem)
    parts: list[list[str]] = []
    size = 0
    for sec in rest:
        n = len(sec.encode())
        if parts and size + n <= limit:
            parts[-1].append(sec)
            size += n
        else:
            parts.append([sec])
            size = n
    files: dict[str, str] = {}
    index = []
    for secs in parts:
        names = [s.split("\n", 1)[0][3:].strip() for s in secs]
        name = _slug(names[0]) + ".md"
        body = "".join(secs).rstrip("\n") + "\n"
        files[os.path.join(folder, name)] = (f"# {title}: {names[0]}\n\n_A part of [{stem}.md](../{stem}.md), {MARK}._\n\n" + body)
        index.append(f"- [{names[0]}]({stem}/{name}): " + " · ".join(names))
    files[path] = (head.rstrip("\n") + "\n\n<!-- composite:parts · this doc was " + MARK + "; its text is in the parts below -->\n"
                   + "\n".join(index) + "\n<!-- /composite:parts -->\n")
    return files


def _old_parts(path: str) -> list[str]:
    folder = os.path.splitext(path)[0]
    if not os.path.isdir(folder):
        return []
    out = []
    for f in sorted(os.listdir(folder)):
        p = os.path.join(folder, f)
        if f.endswith(".md") and os.path.isfile(p):
            with open(p, encoding="utf-8") as fh:
                if MARK in fh.read(400):
                    out.append(p)
    return out


def check(path: str, text: str, limit: int = LIMIT) -> list[str]:
    files = render(path, text, limit)
    changed = [p for p, t in files.items() if not os.path.exists(p) or open(p, encoding="utf-8").read() != t]
    return changed + [p for p in _old_parts(path) if p not in files]


def write(path: str, text: str, limit: int = LIMIT) -> list[str]:
    files = render(path, text, limit)
    changed = check(path, text, limit)
    for p in _old_parts(path):
        if p not in files:
            os.remove(p)
    for p, t in files.items():
        if p in changed:
            os.makedirs(os.path.dirname(p), exist_ok=True)
            with open(p, "w", encoding="utf-8") as fh:
                fh.write(t)
    return changed


if __name__ == "__main__":  # self-check
    import tempfile
    with tempfile.TemporaryDirectory() as d:
        p = os.path.join(d, "r.md")
        small = "# R\n\nintro\n\n## A\n\nx\n"
        assert write(p, small) == [p] and check(p, small) == []
        big = "# R\n\nintro\n\n" + "".join(f"## S{i}\n\n" + "y" * 30 + "\n\n" for i in range(6))
        files = render(p, big, limit=80)
        assert len(files) == 4 and "composite:parts" in files[p], files.keys()
        write(p, big, limit=80)
        assert check(p, big, limit=80) == [] and len(os.listdir(os.path.join(d, "r"))) == 3
        write(p, small)  # back under the limit: the parts go
        assert os.listdir(os.path.join(d, "r")) == []
    print("ok")
