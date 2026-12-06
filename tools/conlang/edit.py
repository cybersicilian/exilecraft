"""conlang.py edit: change a language by list lines, in place, in whatever form it is kept.

  conlang.py edit brennic.txt "oak = dru (noun)" "# order: SOVX" "The oak fell. => Dru fall-ed."
  conlang.py edit brennic.txt --drop oak --drop "# future"
  conlang.py edit brennic.conlang "king = rhun"           a bundle is opened, changed and saved (rebuilt)

A line is what a vocabulary list holds: `# key: value` sets a grammar switch (replacing the old line), `english =
word (tags)` sets a word (where the word already is, else in its class: the tag, `--in CLASS`, or a guess),
`english => line` sets an example (or a [structure] mock-up with `--in structure`), replacing one with the same
English; `--drop "english =>"` removes it. A list (.txt) is edited as
text, so its comments and order stay as they were; a .json or .conlang is changed through the spec."""
from __future__ import annotations

import json
import re
from dataclasses import dataclass
from pathlib import Path

from spec import POS_SECTION, SECTIONS, Spec, _add, _header

HEADER = re.compile(r"#\s*([\w.]+)\s*:\s*(.*)$")
WORD = re.compile(r"([^=#\[][^=]*?)\s*=\s*([^=>].*)$")
HEAD = re.compile(r"\s*\[(\w+)\]\s*$")


@dataclass
class Change:
    kind: str           # "header", "word", "example", "drop-header", "drop-word", "drop-example"
    key: str            # the header key or the English word
    value: str = ""     # the header value, the word (with its tags), or the example's line
    section: str = ""   # the class a word goes in, or "examples"/"structure"


def parse_changes(lines: list[str], drops: list[str], section: str = "") -> list[Change]:
    out: list[Change] = []
    for raw in lines:
        line = raw.strip()
        if m := HEADER.match(line):
            out.append(Change("header", m.group(1).lower(), m.group(2).strip()))
        elif "=>" in line:
            en, said = (x.strip() for x in line.split("=>", 1))
            out.append(Change("example", en, said, section if section == "structure" else "examples"))
        elif m := WORD.match(line):
            en, rest = m.group(1).strip(), m.group(2).strip()
            out.append(Change("word", en.lower(), rest, _class(rest, section)))
        else:
            raise ValueError(f"not a list line: {raw!r} (# key: value, english = word, or english => line)")
    for d in drops:
        d = d.strip()
        if d.endswith("=>"):
            out.append(Change("drop-example", d[:-2].strip(), "", section if section == "structure" else "examples"))
        elif d.startswith("#"):
            out.append(Change("drop-header", d.lstrip("#").strip().rstrip(":").lower()))
        else:
            out.append(Change("drop-word", d.lower()))
    return out


def _class(rest: str, section: str) -> str:
    tags = re.findall(r"\(([\w ,]+)\)\s*$", rest)
    for t in re.split(r"[ ,]+", tags[0]) if tags else []:
        if t.lower() in POS_SECTION or t.lower() in SECTIONS:
            return POS_SECTION.get(t.lower(), t.lower())
    return POS_SECTION.get(section, section) if section and section not in ("examples", "structure") else ""


# --- a list, as text -------------------------------------------------------------------------------------------
def edit_text(text: str, changes: list[Change]) -> str:
    lines = text.splitlines()
    for c in changes:
        if c.kind in ("header", "drop-header"):
            at = next((i for i, x in enumerate(lines) if (m := HEADER.match(x.strip())) and m.group(1).lower() == c.key),
                      None)
            if c.kind == "drop-header" or not str(c.value).strip():  # an empty value means the default: no line
                if at is not None:
                    del lines[at]
                continue
            new = f"# {c.key}: {c.value}"
            if at is not None:
                lines[at] = new
            else:
                last = max((i for i, x in enumerate(lines) if HEADER.match(x.strip())), default=-1)
                lines.insert(last + 1, new)
        elif c.kind in ("word", "drop-word"):
            hits = [i for i, x in enumerate(lines) if (m := WORD.match(x.strip())) and "=>" not in x
                    and m.group(1).strip().lower() == c.key and _block(lines, i) not in ("names", "coined")]
            if c.kind == "drop-word":
                for i in reversed(hits):
                    del lines[i]
                continue
            new = f"{c.key} = {c.value}"
            same = [i for i in hits if not c.section or _block(lines, i) == c.section]
            if same:
                lines[same[0]] = new
            else:
                _insert(lines, c.section or _guess(c.key), new)
        else:  # an example or a mock-up: the line with the same English is replaced or dropped
            hits = [i for i, x in enumerate(lines) if "=>" in x and x.split("=>", 1)[0].strip() == c.key
                    and _block(lines, i) == c.section]
            if c.kind == "drop-example":
                for i in reversed(hits):
                    del lines[i]
            elif hits:
                lines[hits[0]] = f"{c.key} => {c.value}"
            else:
                _insert(lines, c.section, f"{c.key} => {c.value}")
    return "\n".join(lines) + "\n"


def section_lines(text: str, heads: tuple[str, ...], keys: tuple[str, ...]) -> str:
    """The lines a section claims in a list ([heads] blocks and # keys), as written."""
    return "\n".join(lines for lines in _claimed(text.splitlines(), heads, keys)[1])


def replace_section(text: str, heads: tuple[str, ...], keys: tuple[str, ...], new: str) -> str:
    """The list with a section's claimed lines replaced by `new` (its # key lines join the header, its blocks go
    at the end)."""
    lines = text.splitlines()
    keep, _ = _claimed(lines, heads, keys)
    new_lines = new.strip("\n").splitlines()
    head_rows = [x for x in new_lines if HEADER.match(x.strip()) and not HEAD.match(x)]
    first_block = next((i for i, x in enumerate(new_lines) if HEAD.match(x)), len(new_lines))
    last = max((i for i, x in enumerate(keep) if HEADER.match(x.strip())), default=-1)
    keep[last + 1:last + 1] = [x for x in head_rows if new_lines.index(x) < first_block]
    while keep and not keep[-1].strip():
        keep.pop()
    return "\n".join(keep + new_lines[first_block:]) + "\n"


def _claimed(lines: list[str], heads: tuple[str, ...], keys: tuple[str, ...]) -> tuple[list[str], list[str]]:
    keep, mine, inside = [], [], False
    for x in lines:
        if m := HEAD.match(x):
            inside = m.group(1).lower() in heads
        hm = HEADER.match(x.strip())
        if inside or (hm and not inside and (hm.group(1).lower() in keys or hm.group(1).lower().split(".")[0] in keys)):
            mine.append(x)
        else:
            keep.append(x)
    return keep, mine


def _block(lines: list[str], i: int) -> str:
    return next((m.group(1).lower() for x in reversed(lines[:i]) if (m := HEAD.match(x))), "")


def _guess(en: str) -> str:
    lex: dict[str, dict[str, str]] = {}
    _add(lex, en, "x", "")
    return next(iter(lex))


def _insert(lines: list[str], section: str, new: str) -> None:
    head = next((i for i, x in enumerate(lines) if (m := HEAD.match(x)) and m.group(1).lower() == section), None)
    if head is None:  # a new block, before [examples] (a word) or at the end
        at = len(lines) if section in ("examples", "structure") else \
            next((i for i, x in enumerate(lines) if (m := HEAD.match(x)) and m.group(1).lower() == "examples"),
                 len(lines))
        lines[at:at] = [f"[{section}]", new]
        return
    end = head + 1
    while end < len(lines) and not HEAD.match(lines[end]):
        end += 1
    while end > head + 1 and not lines[end - 1].strip():
        end -= 1
    lines.insert(end, new)


# --- a spec ------------------------------------------------------------------------------------------------------
def edit_spec(s: Spec, changes: list[Change]) -> Spec:
    """A new spec with the changes made (validated, as any spec is)."""
    d = json.loads(json.dumps(s.to_json()))
    g = d["grammar"]
    for c in changes:
        if c.kind == "header":
            if c.key == "name":
                d["name"] = c.value
            else:
                _header(g, c.key, c.value.split("(")[0].strip())
        elif c.kind == "drop-header":
            raise ValueError(f"# {c.key}: set it to another value instead (a spec has every switch)")
        elif c.kind == "word":
            word, _, tags = c.value.partition("(")
            sec = c.section or next((k for k, ws in d["lexicon"].items() if c.key in ws), "")
            for k, ws in d["lexicon"].items():
                if c.key in ws and k != (sec or k):
                    del ws[c.key]
            lex: dict[str, dict[str, str]] = {}
            _add(lex, c.key, word.strip(), sec)
            for k, ws in lex.items():
                d["lexicon"].setdefault(k, {}).update(ws)
            gender = [t for t in re.split(r"[ ,)]+", tags) if t and t.lower() not in POS_SECTION and
                      t.lower() not in SECTIONS]
            if gender:
                d["genders"][c.key] = gender[0]
        elif c.kind == "drop-word":
            for ws in d["lexicon"].values():
                ws.pop(c.key, None)
            d["genders"].pop(c.key, None)
        else:
            rows = [r for r in d[c.section] if r["en"] != c.key]
            if c.kind == "example":
                k = "out" if c.section == "examples" else "mock"
                at = next((i for i, r in enumerate(d[c.section]) if r["en"] == c.key), len(rows))
                rows.insert(at, {"en": c.key, k: c.value})
            d[c.section] = rows
    out = Spec.from_json(d)
    out.extra = dict(s.extra)
    return out


def apply(path: Path, lines: list[str], drops: list[str] = (), section: str = "") -> Spec:
    """Make the changes to the language kept at path, and save it there. Returns the changed spec."""
    changes = parse_changes(list(lines), list(drops), section)
    if path.suffix == ".txt":
        path.write_text(edit_text(path.read_text(encoding="utf-8"), changes), encoding="utf-8")
        import bundle
        return bundle.load_spec(str(path))
    if path.suffix == ".conlang":
        import bundle
        b = bundle.Bundle.open(path)
        s = edit_spec(b.spec, changes)
        bundle.save(bundle.Language(s, b.lang.carried), path)
        return s
    s = edit_spec(Spec.load(path), changes)
    s.save(path)
    return s
