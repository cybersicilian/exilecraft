#!/usr/bin/env python3
"""A language in one file: `.conlang` (v2), a zip of sections a loader can load. See docs/conlang.md § contract.

  python3 tools/conlang/bundle.py pack SPEC OUT.conlang [--check LINES]   write the bundle
  python3 tools/conlang/bundle.py info X.conlang                          what is in it
  python3 tools/conlang/bundle.py verify X.conlang                        hashes, rebuilt derived sections, checks
  python3 tools/conlang/bundle.py translate X.conlang "English text"      into the language, from the bundle
  python3 tools/conlang/bundle.py back X.conlang "text in the language"   back into English, from the bundle

Inside:

  manifest.json   {"format": "conlang", "version": 2, "id", "name", "created", "compiler": commit,
                   "sections": {KIND: {"version", "files": {path: sha256}, "requires": [KIND...], "derived": bool}},
                   "scores": {KIND: {...}}}
  <KIND>/...      one folder a section: lexicon, grammar, corpus, translator, dialect, and whatever else is
                  registered in tools/conlang/sections/ (script, culture, ...)
  README.md       the same, for a person who unzips it

Source sections are lossless: a bundle reopens and saves back with the same bytes. Derived ones (the translator's
weights, the script) are rebuilt from the source when saving; `verify` rebuilds them and compares hashes. A
section this reader doesn't know, or knows only in an older version, is carried through untouched. v1 bundles
(spec.json, translator/*.npz, font/, provenance.json) still open, and save as v2."""
from __future__ import annotations

import argparse
import copy
import hashlib
import json
import re
import subprocess
import sys
import time
import zipfile
from dataclasses import dataclass, field
from pathlib import Path

HERE = Path(__file__).resolve().parent
for _p in (HERE, HERE / "back", HERE / "adapters"):
    if str(_p) not in sys.path:
        sys.path.insert(0, str(_p))
import sections  # noqa: E402
from sections._io import EPOCH, dump, undump  # noqa: E402
from spec import Spec  # noqa: E402

FORMAT, VERSION = "conlang", 2
SUFFIX = ".conlang"
Files = dict[str, bytes]
# v1's fixed layout, read once into v2 sections: v1 path prefix -> (section, path inside it)
V1_PARTS = (("translator/", "translator", ""), ("font/", "script", ""), ("provenance.json", "dialect", "provenance.json"))


def sha(b: bytes) -> str:
    return hashlib.sha256(b).hexdigest()


def slug(name: str) -> str:
    return re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-") or "language"


def _commit() -> str:
    try:
        return subprocess.run(["git", "-C", str(HERE), "rev-parse", "HEAD"], capture_output=True, text=True,
                              check=True).stdout.strip()
    except (OSError, subprocess.CalledProcessError):
        return ""


@dataclass
class Carried:
    """A section this reader can't read (unknown, or newer than its module): its manifest entry and files, as found."""
    entry: dict
    files: Files


@dataclass
class Language:
    """A language as the builder holds it: the spec (sections beyond its own fields in spec.extra), and the
    sections carried through untouched."""
    spec: Spec
    carried: dict[str, Carried] = field(default_factory=dict)

    def copy(self, derived: bool = True) -> "Language":
        """A copy safe to run: translating coins words into spec.coined, which must not leak into the source.
        derived=False drops the derived sections too, so packing rebuilds them from the source."""
        s = copy.copy(self.spec)
        s.coined = dict(self.spec.coined)
        s.extra = {k: v for k, v in self.spec.extra.items()
                   if derived or not ((sec := sections.get(k)) and sec.derived)}
        return Language(s, dict(self.carried))

    def without_derived(self) -> "Language":
        return self.copy(derived=False)


# --- writing ---------------------------------------------------------------------------------------------------
def build(lang: Language, lines: list[str] | None = None, check: bool = True) -> tuple[dict, Files]:
    """The manifest and every file of the bundle (zip path -> bytes). Derived sections are rebuilt."""
    lang = lang.without_derived()
    entries: dict[str, dict] = {}
    files: Files = {}
    packed: dict[str, Files] = {}
    for sec in sections.ordered():
        if sec.kind in lang.carried:
            continue
        part = sec.pack(lang.copy())  # a section packs the source alone: what it coins stays in its copy
        if not part:
            continue
        packed[sec.kind] = part
        entries[sec.kind] = {"version": sec.version, "files": {p: sha(b) for p, b in sorted(part.items())},
                             "requires": list(sec.requires), "derived": sec.derived}
        files |= {f"{sec.kind}/{p}": b for p, b in part.items()}
    for kind, c in sorted(lang.carried.items()):
        entries[kind] = c.entry
        files |= {f"{kind}/{p}": b for p, b in c.files.items()}
    for kind, e in entries.items():
        missing = [r for r in e.get("requires", []) if r not in entries]
        if missing:
            raise ValueError(f"section {kind} needs {', '.join(missing)}, which this language doesn't have")
    scores: dict[str, dict] = {}
    descs: dict[str, str] = {}
    for sec in sections.ordered():
        if sec.kind in packed:
            obj = sec.load(packed[sec.kind])
            descs[sec.kind] = sec.describe(obj)
            if check:
                sc = sec.score(lang.copy(), obj, lines or [])
                if sc:
                    scores[sec.kind] = sc
    manifest = {"format": FORMAT, "version": VERSION, "id": slug(lang.spec.name), "name": lang.spec.name,
                "created": time.strftime("%Y-%m-%dT%H:%M:%S%z"), "compiler": _commit(),
                "sections": dict(sorted(entries.items())), "scores": scores}
    files["README.md"] = _readme(manifest, descs).encode()
    return manifest, dict(sorted(files.items()))


def save(lang: Language, out: Path, lines: list[str] | None = None, check: bool = True) -> dict:
    manifest, files = build(lang, lines, check)
    out.parent.mkdir(parents=True, exist_ok=True)
    tmp = out.with_suffix(out.suffix + ".part")
    with zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as z:
        for name, b in [("manifest.json", dump(manifest))] + list(files.items()):
            info = zipfile.ZipInfo(name, EPOCH)
            info.compress_type = zipfile.ZIP_STORED if name.endswith(".npz") else zipfile.ZIP_DEFLATED
            z.writestr(info, b)
    tmp.replace(out)
    return manifest


def pack(s: Spec, out: Path, lines: list[str] | None = None, check: bool = True) -> dict:
    """A spec (dialect provenance, culture and the rest in s.extra) to a .conlang."""
    return save(Language(s), out, lines, check)


def _readme(m: dict, descs: dict[str, str]) -> str:
    out = [f"# {m['name']}", "", f"A `.conlang` bundle (format {m['format']} v{m['version']}), made {m['created']}.",
           "", "| Section | Kind | What |", "| --- | --- | --- |"]
    for kind, e in m["sections"].items():
        out.append(f"| `{kind}/` | {'derived' if e.get('derived') else 'source'} | "
                   f"{descs.get(kind) or ', '.join(e.get('files', {}))} |")
    for kind, sc in m["scores"].items():
        if sc.get("examples"):
            out += ["", f"Examples: {sc['forward_exact']}/{sc['examples']} translated exactly, "
                        f"{sc['round_trips']}/{sc['examples']} round trips."]
        if sc.get("lines"):
            out.append(f"Further lines: {sc['line_round_trips']}/{sc['lines']} round trips.")
        if sc.get("structure"):
            out.append(f"Structure mock-ups: {sc['structure_exact']}/{sc['structure']} said in the mocked order.")
    out += ["", "Every weight was written from the language by hand-written rules, not trained. Run it with "
                "`tools/conlang/conlang.py translate|back THIS.conlang \"text\"` in the exilecraft repository.", ""]
    return "\n".join(out)


# --- reading ---------------------------------------------------------------------------------------------------
@dataclass
class Bundle:
    path: Path
    manifest: dict
    lang: Language
    notes: list[str] = field(default_factory=list)   # what the loader carried or couldn't read, in plain words
    stored: dict[str, Files] = field(default_factory=dict)

    @property
    def spec(self) -> Spec:
        return self.lang.spec

    @classmethod
    def open(cls, path: Path | str) -> "Bundle":
        path = Path(path)
        with zipfile.ZipFile(path) as z:
            raw = {n: z.read(n) for n in z.namelist() if not n.endswith("/")}
        m = undump(raw.get("manifest.json", b"{}"))
        if not isinstance(m, dict) or m.get("format") != FORMAT:
            raise ValueError(f"{path} is not a .conlang bundle")
        if m.get("version", 0) > VERSION:
            raise ValueError(f"{path} is format v{m['version']}; this reader knows v{VERSION}")
        if m.get("version") == 1:
            m, raw = _from_v1(m, raw, path)
        stored: dict[str, Files] = {}
        for kind, e in m["sections"].items():
            part: Files = {}
            for p, h in e["files"].items():
                b = raw.get(f"{kind}/{p}")
                if b is None:
                    raise ValueError(f"{path}: {kind}/{p} is in the manifest but not in the zip")
                if h and sha(b) != h:
                    raise ValueError(f"{path}: {kind}/{p} does not match its sha256 in the manifest")
                part[p] = b
            stored[kind] = part
        for kind, e in m["sections"].items():
            missing = [r for r in e.get("requires", []) if r not in m["sections"]]
            if missing:
                raise ValueError(f"{path}: section {kind} needs {', '.join(missing)}, which the bundle lacks")
        notes: list[str] = []
        known: dict[str, sections.Section] = {}
        carried: dict[str, Carried] = {}
        for kind, e in m["sections"].items():
            sec = sections.get(kind)
            if sec and e.get("version", 1) <= sec.version:
                known[kind] = sec
                continue
            why = "unknown to this reader" if not sec else f"v{e['version']}, newer than this reader's v{sec.version}"
            if sec and sec.spec_keys:
                raise ValueError(f"{path}: section {kind} is {why}, and the language can't be read without it")
            carried[kind] = Carried(e, stored[kind])
            notes.append(f"{kind}: {why}; carried through untouched")
        d: dict = {"name": m.get("name", path.stem)}
        objs: dict[str, object] = {}
        for kind, sec in known.items():
            obj = sec.load(stored[kind])
            if sec.spec_keys:
                d |= obj if isinstance(obj, dict) else {}
            else:
                objs[kind] = obj
            notes += [f"{kind}: {p}" for p in sec.check(obj)]
        s = Spec.from_json(d)
        s.extra.update(objs)
        return cls(path, m, Language(s, carried), notes, stored)

    def part(self, kind: str) -> object:
        """A section's loaded object (spec.extra), or None."""
        return self.spec.extra.get(kind)

    def network(self, which: str) -> tuple:
        """(model, vocab) for "forward" or "back", run on the bundle's stored weights: the translator section's
        `network` (kept here for callers of v1's Bundle.forward/back)."""
        sec = sections.get("translator")
        if not sec:
            raise ValueError("no translator section is registered")
        return sec.module.network(self.spec, which)

    def forward(self) -> tuple:
        return self.network("forward")

    def back(self) -> tuple:
        return self.network("back")

    def verify(self) -> list[str]:
        """Every file against its hash (done on open); each derived section rebuilt from the source and compared;
        each section's own checks; and the scores, run on the bundle's stored weights."""
        out = [f"{k}: {len(e['files'])} file(s), sha256 ok" for k, e in self.manifest["sections"].items()]
        fresh = self.lang.without_derived()
        for kind in self.manifest["sections"]:
            sec = sections.get(kind)
            if not sec or kind in self.lang.carried:
                continue
            if sec.derived and self.manifest["version"] == 1:
                out.append(f"{kind}: packed by the v1 writer; save the bundle again to get v2 hashes to check")
            elif sec.derived:
                rebuilt = sec.pack(fresh.copy())
                same = {p: sha(b) for p, b in rebuilt.items()} == self.manifest["sections"][kind]["files"]
                out.append(f"{kind}: " + ("rebuilt from the source, the same bytes" if same else
                                          "rebuilt from the source, DIFFERENT (this compiler writes it otherwise; the "
                                          "bundle runs as stored)"))
            if not sec.spec_keys:
                obj = self.spec.extra.get(kind)
                out += [f"{kind}: {p}" for p in sec.check(obj)]
            sc = sec.score(self.lang.copy(), self.spec.extra.get(kind), [])
            if sc.get("examples") is not None:
                out.append(f"{kind}: examples {sc['forward_exact']}/{sc['examples']} exact, "
                           + (f"{sc['back_english']}/{sc['examples']} back to English, " if "back_english" in sc else "")
                           + f"{sc['round_trips']}/{sc['examples']} round trips"
                           + (f"; structure {sc['structure_exact']}/{sc['structure']}" if sc.get("structure") else ""))
        out += [f"note: {n}" for n in self.notes]
        return out

    @staticmethod
    def failures(report: list[str]) -> list[str]:
        """A verify report's failures only: what makes `verify` exit non-zero."""
        return [x for x in report if "DIFFERENT" in x or x.startswith("note: ") and "carried" not in x]

    def problems(self) -> list[str]:
        return self.failures(self.verify())


def _from_v1(m: dict, raw: Files, path: Path) -> tuple[dict, Files]:
    """A v1 bundle's parts as v2 sections (spec.json split into the spec's sections)."""
    spec = Spec.from_json(undump(raw["spec.json"]))
    from types import SimpleNamespace
    files: Files = {}
    entries: dict[str, dict] = {}
    for sec in sections.ordered():
        if sec.spec_keys:
            part = sec.pack(SimpleNamespace(spec=spec))
            entries[sec.kind] = {"version": sec.version, "files": {p: sha(b) for p, b in part.items()}, "requires": [],
                                 "derived": False}
            files |= {f"{sec.kind}/{p}": b for p, b in part.items()}
    for name, b in raw.items():
        for prefix, kind, as_ in V1_PARTS:
            if name.startswith(prefix):
                p = as_ or name[len(prefix):]
                e = entries.setdefault(kind, {"version": 1, "files": {}, "requires": [],
                                              "derived": kind != "dialect"})
                e["files"][p] = sha(b)
                files[f"{kind}/{p}"] = b
    tr = m.get("translators")
    if tr and "translator" in entries:
        files["translator/layout.json"] = dump(tr)
        entries["translator"]["files"]["layout.json"] = sha(files["translator/layout.json"])
        entries["translator"]["requires"] = ["lexicon", "grammar"]
    v2 = {"format": FORMAT, "version": 1, "id": slug(m.get("name", path.stem)), "name": m.get("name", path.stem),
          "created": m.get("created", ""), "compiler": (m.get("compiler") or {}).get("commit", ""),
          "sections": entries, "scores": {"translator": m["checks"]} if m.get("checks") else {}}
    return v2, files


# --- any spec ---------------------------------------------------------------------------------------------------
def load_spec(arg: str) -> Spec:
    """A spec from a .conlang bundle, a list (.txt; a dialect is resolved against its base), a .csv, a .json, or
    "urun". A dialect's provenance is in spec.extra["dialect"]."""
    if arg.endswith(SUFFIX):
        return Bundle.open(Path(arg)).spec
    if arg == "urun":
        from urun_adapter import urun_spec
        return urun_spec()
    p = Path(arg)
    if p.suffix == ".txt":
        import dialect  # dialects are built by dialect.py
        if dialect.read(p).base:
            s, prov = dialect.resolve(p)
            s.extra["dialect"] = prov
            return s
    return Spec.load(p)


def load_with_provenance(arg: str) -> tuple[Spec, dict | None]:
    s = load_spec(arg)
    prov = s.extra.get("dialect")
    return s, prov if isinstance(prov, dict) else None


def read_lines(paths: list[Path]) -> list[str]:
    """English lines to check: one per line, or a fixtures .json (a list of {"en": ...})."""
    out: list[str] = []
    for f in paths:
        text = f.read_text(encoding="utf-8")
        out += [c["en"] for c in json.loads(text)] if f.suffix == ".json" else \
            [x.strip() for x in text.splitlines() if x.strip()]
    return out


def info(b: Bundle) -> str:
    m = b.manifest
    out = [f"{m['name']} ({m['id']}): .conlang v{m['version']}, made {m['created']}, compiler {m['compiler'][:10]}"]
    for kind, e in m["sections"].items():
        size = sum(len(x) for x in b.stored.get(kind, {}).values())
        out.append(f"  {kind:12s} v{e['version']} {'derived' if e.get('derived') else 'source '} "
                   f"{len(e['files']):3d} file(s) {size:>12,} bytes" +
                   (f"  needs {', '.join(e['requires'])}" if e.get("requires") else ""))
    for kind, sc in m.get("scores", {}).items():
        out.append(f"  scores[{kind}]: " + ", ".join(f"{k} {v}" for k, v in sc.items()))
    out += [f"  note: {n}" for n in b.notes]
    return "\n".join(out)


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("cmd", choices=["pack", "info", "verify", "translate", "back"])
    ap.add_argument("args", nargs="+")
    ap.add_argument("--no-check", action="store_true", help="skip scoring the examples when packing")
    ap.add_argument("--check", type=Path, action="append", default=[],
                    help="more English lines to round-trip when packing (text, or a fixtures .json; repeatable)")
    a = ap.parse_args()
    if a.cmd == "pack":
        out = Path(a.args[1])
        out = out if out.suffix == SUFFIX else out.with_suffix(SUFFIX)
        m = pack(load_spec(a.args[0]), out, read_lines(a.check), not a.no_check)
        print(f"wrote {out} ({out.stat().st_size:,} bytes): {', '.join(m['sections'])}")
        for kind, sc in m["scores"].items():
            print(f"{kind}: " + ", ".join(f"{k} {v}" for k, v in sc.items()))
        return 0
    if a.cmd in ("translate", "back"):  # translation is conlang.py's verb; kept here for the v1 command lines
        import conlang
        sys.argv = ["conlang.py", a.cmd, *a.args]
        return conlang.main()
    b = Bundle.open(Path(a.args[0]))
    if a.cmd == "info":
        print(info(b))
    elif a.cmd == "verify":
        report = b.verify()
        print("\n".join(report))
        return 1 if b.failures(report) else 0
    return 0


if __name__ == "__main__":
    sys.exit(main())
