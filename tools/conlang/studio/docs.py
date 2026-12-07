"""The languages the Studio has open: a list (.txt) is edited as text and saved on every change, so its comments
stay; a .json or .conlang is edited as a spec in memory and saved by Save (a .conlang by packing it). Every change
can be undone. Running a language (translating, coining) works on a copy, so coined words never leak into it."""
from __future__ import annotations

import json
from dataclasses import dataclass, field
from pathlib import Path

import bundle
import edit
import sections
from spec import Spec

ROOT = Path(__file__).resolve().parent.parent          # tools/conlang
LANGUAGES = ROOT / "languages"                          # where the Studio makes new languages


@dataclass
class Doc:
    path: Path
    spec: Spec
    text: str = ""                                      # the list, for a .txt
    carried: dict = field(default_factory=dict)         # a bundle's sections this reader doesn't know
    history: list = field(default_factory=list)         # earlier texts (a list) or specs (the rest)
    dirty: bool = False
    version: int = 0
    mtime: int = 0                                      # the file's as last read or written: else it changed outside
    _nets: tuple = ()

    @property
    def kind(self) -> str:
        return {".txt": "list", ".conlang": "bundle"}.get(self.path.suffix, "spec")

    # --- reading and running ----------------------------------------------------------------------------------
    def scratch(self) -> Spec:
        """A copy to run: its coinages stay in the copy."""
        return bundle.Language(self.spec).copy(derived=False).spec

    def nets(self) -> tuple:
        """(spec copy, forward, its vocab, back, its vocab) for the current version, compiled once."""
        if not self._nets or self._nets[0] != self.version:
            from reverse import compile_reverse
            from translator import compile_spec
            s = self.scratch()
            self._nets = (self.version, s, *compile_spec(s), *compile_reverse(s))
        return self._nets[1:]

    # --- changing ---------------------------------------------------------------------------------------------
    def change(self, lines: list[str], drops: list[str] = (), section: str = "") -> None:
        changes = edit.parse_changes(list(lines), list(drops), section)
        if self.kind == "list":
            self.set_text(edit.edit_text(self.text, changes))
        else:
            self._push()
            self.spec = edit.edit_spec(self.spec, changes)
            self._bump(dirty=True)

    def set_text(self, text: str) -> None:
        """A list's new text: read (a bad line is refused, nothing saved), then saved."""
        if self.kind != "list":
            raise ValueError("only a list is edited as text")
        old = self.text
        self.path.write_text(text, encoding="utf-8")
        try:
            spec = bundle.load_spec(str(self.path))
        except Exception:
            self.path.write_text(old, encoding="utf-8")
            raise
        self.history.append(old)
        self.text, self.spec = text, spec
        self.mtime = self.path.stat().st_mtime_ns
        self._bump()

    def set_section_text(self, kind: str, text: str) -> None:
        """A section's own list lines (its [heads] blocks and # keys) replaced, e.g. the culture."""
        sec = sections.get(kind)
        if not sec:
            raise ValueError(f"no section {kind!r} is registered")
        if self.kind == "list":
            self.set_text(edit.replace_section(self.text, sec.heads, sec.keys, text))
            return
        self._push()
        obj = sec.parse(text)
        self.spec.extra = {**self.spec.extra, kind: obj}
        self._bump(dirty=True)

    def section_text(self, kind: str) -> str:
        sec = sections.get(kind)
        if not sec:
            return ""
        if self.kind == "list":
            return edit.section_lines(self.text, sec.heads, sec.keys)
        obj = self.spec.extra.get(kind)
        return sec.render(obj) if obj is not None else ""

    def undo(self) -> None:
        if not self.history:
            raise ValueError("nothing to undo")
        prev = self.history.pop()
        if self.kind == "list":
            self.path.write_text(prev, encoding="utf-8")
            self.text, self.spec = prev, bundle.load_spec(str(self.path))
            self.mtime = self.path.stat().st_mtime_ns
        else:
            self.spec = prev
        self._bump(dirty=self.kind != "list")

    def _push(self) -> None:
        self.history.append(self.spec)
        del self.history[:-100]

    def _bump(self, dirty: bool = False) -> None:
        self.version += 1
        self.dirty = dirty
        del self.history[:-100]

    # --- saving -----------------------------------------------------------------------------------------------
    def bundle_path(self) -> Path:
        return self.path if self.kind == "bundle" else self.path.with_suffix(".conlang")

    def save(self) -> dict:
        if self.kind == "bundle":
            m = bundle.save(bundle.Language(self.spec, self.carried), self.path)
            self.dirty, self.mtime = False, self.path.stat().st_mtime_ns
            return m
        if self.kind == "spec":
            self.spec.save(self.path)
            self.mtime = self.path.stat().st_mtime_ns
        self.dirty = False
        return {}

    def pack(self) -> dict:
        out = self.bundle_path()
        m = bundle.save(bundle.Language(self.spec, self.carried), out)
        if self.kind == "bundle":
            self.dirty, self.mtime = False, self.path.stat().st_mtime_ns
        return m

    def verify(self) -> tuple[list[str], list[str]]:
        b = bundle.Bundle.open(self.bundle_path())
        report = b.verify()
        return report, b.failures(report)


_open: dict[Path, Doc] = {}


def open_doc(path: Path | str) -> Doc:
    path = Path(path).resolve()
    d = _open.get(path)
    if d and (d.dirty or not path.exists() or path.stat().st_mtime_ns == d.mtime):
        return d
    if d and d.kind == "list":  # changed outside the Studio (an editor, a new file of that name): read it again
        d.history.append(d.text)
        d.text, d.spec = path.read_text(encoding="utf-8"), bundle.load_spec(str(path))
        d.mtime = path.stat().st_mtime_ns
        d._bump()
        return d
    if path.suffix == ".conlang":
        b = bundle.Bundle.open(path)
        d = Doc(path, b.spec, carried=b.lang.carried)
    else:
        d = Doc(path, bundle.load_spec(str(path)), path.read_text(encoding="utf-8") if path.suffix == ".txt" else "")
    d.mtime = path.stat().st_mtime_ns
    _open[path] = d
    return d


def known() -> list[dict]:
    """The languages to offer: the examples, the Studio's own, and any open."""
    found: dict[Path, None] = {}
    for folder in (ROOT / "examples", LANGUAGES):
        if folder.is_dir():
            for p in sorted(folder.iterdir()):
                if p.suffix in (".txt", ".json", ".conlang"):
                    found[p.resolve()] = None
    for p in _open:
        found[p] = None
    out = []
    for p in found:
        name = p.stem
        if p.suffix == ".txt":
            first = next((x for x in p.read_text(encoding="utf-8").splitlines() if x.lower().startswith("# name:")), "")
            name = first.split(":", 1)[1].split("(")[0].strip() if first else name
            dialect = "# dialect_of:" in p.read_text(encoding="utf-8")
        else:
            dialect = False
        out.append({"path": str(p), "rel": str(p.relative_to(ROOT)) if p.is_relative_to(ROOT) else str(p),
                    "name": name, "kind": {".txt": "list", ".conlang": "bundle"}.get(p.suffix, "spec"),
                    "dialect": dialect})
    return out


def dumps(obj: object) -> str:
    return json.dumps(obj, ensure_ascii=False)
