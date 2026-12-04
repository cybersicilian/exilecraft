#!/usr/bin/env python3
"""A language in one file: `.conlang`, a zip holding the spec, both translators' weights, the font and a manifest.

  python3 tools/conlang/bundle.py pack SPEC OUT.conlang [--font PATH ...] [--no-font]  write the bundle
  python3 tools/conlang/bundle.py info X.conlang                            what is in it
  python3 tools/conlang/bundle.py verify X.conlang                          hashes, rebuilt weights, the checks
  python3 tools/conlang/bundle.py translate X.conlang "English text"        into the language, from the bundle
  python3 tools/conlang/bundle.py back X.conlang "text in the language"     back into English, from the bundle

Inside (every part's sha256 is in the manifest):

  manifest.json             format, version, name, the compiler's commit, parts, weight hashes, check scores
  spec.json                 the language: grammar, lexicon, names, coined words, examples (Spec.to_json)
  translator/forward.npz    English -> the language, every weight (numpy savez; names as translator.weight_arrays)
  translator/back.npz       the language -> English, every weight
  font/...                  the language's script and font: by default made from the spec by font/script.py
                            (script.json, <Name>.ttf, specimen.png, minecraft/); --font PATH ships other files
  provenance.json           for a dialect: its base bundle and what it changed (dialect.py), when there is one
  README.md                 the same, for a person who unzips it

The weights are written from the spec with no training, so the compiler can rebuild them: `verify` does, and says
whether they match. Loading runs the bundle's own weights in a network laid out from its spec, so a bundle keeps
working when the compiler's weights move on, as long as the layout is the same (else loading says so)."""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import subprocess
import sys
import time
import zipfile
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE / "back"), str(HERE / "adapters")]
from nn import Model  # noqa: E402
from spec import Spec  # noqa: E402
from translator import compile_spec, translate, weight_arrays, weights_hash  # noqa: E402

FORMAT, VERSION = "conlang", 1
SUFFIX = ".conlang"


def _sha(b: bytes) -> str:
    return hashlib.sha256(b).hexdigest()


def _npz(arrays: dict[str, np.ndarray]) -> bytes:
    buf = io.BytesIO()
    np.savez_compressed(buf, **arrays)
    return buf.getvalue()


def _commit() -> str:
    try:
        return subprocess.run(["git", "-C", str(HERE), "rev-parse", "HEAD"], capture_output=True, text=True,
                              check=True).stdout.strip()
    except (OSError, subprocess.CalledProcessError):
        return ""


def _font_files(paths: list[Path]) -> dict[str, bytes]:
    """font/<relative path> -> bytes, from files and folders as the font generator wrote them."""
    out: dict[str, bytes] = {}
    for p in paths:
        if p.is_dir():
            for f in sorted(x for x in p.rglob("*") if x.is_file() and not x.name.startswith(".")):
                out["font/" + f.relative_to(p).as_posix()] = f.read_bytes()
        else:
            out["font/" + p.name] = p.read_bytes()
    return out


def _load_arrays(model: Model, arrays: dict[str, np.ndarray]) -> None:
    """Put a bundle's weights into a network laid out from its spec (the inverse of weight_arrays)."""
    want = weight_arrays(model)
    if want.keys() != arrays.keys() or any(want[k].shape != arrays[k].shape for k in want):
        raise ValueError("this bundle's weights don't fit the network this compiler lays out from its spec "
                         "(it was written by another version: see manifest.json's compiler commit)")
    for blk in model.blocks:
        for hi, hd in enumerate(blk.heads):
            for n in ("WQ", "WK", "WV", "WO"):
                setattr(hd, n, arrays[f"{blk.name}.h{hi}.{hd.name}.{n}"])
        for mi, m in enumerate(blk.mlps):
            for n in ("W1", "b1", "W2"):
                setattr(m, n, arrays[f"{blk.name}.mlp{mi}.{n}"])
    for n in ("WQ", "WK", "WV", "WO"):
        setattr(model.decoder, n, arrays[f"decoder.{n}"])


def _builders():
    from reverse import compile_reverse, english  # noqa: E402  (back/ imports this package's modules)
    return compile_reverse, english


def _scores(s: Spec, fwd, FV, rev, RV, lines: list[str] | None = None) -> dict:
    """The spec's examples: forward exact, and the round trip English -> language -> English -> language; and the
    round trip on any further English lines (`pack --check FILE`)."""
    _, english = _builders()

    def trip(en: str) -> tuple[str, bool]:
        x = translate(fwd, FV, en)
        return x, translate(fwd, FV, english(rev, RV, x)) == x
    exact = trips = 0
    for ex in s.examples:
        x, ok = trip(ex["en"])
        exact += x == ex.get("out", x)
        trips += ok
    out = {"examples": len(s.examples), "forward_exact": exact, "round_trips": trips}
    if lines:
        out |= {"lines": len(lines), "line_round_trips": sum(trip(en)[1] for en in lines)}
    if getattr(s, "structure", None):  # the list's [structure] mock-ups, as structure.py scores them
        import structure
        res = structure.evaluate(s, [structure.Mock(m["en"], m["mock"]) for m in s.structure])
        out |= {"structure": len(s.structure), "structure_exact": res.exact}
    return out


def read_lines(paths: list[Path]) -> list[str]:
    """English lines to check: one per line, or a fixtures .json (a list of {"en": ...})."""
    out: list[str] = []
    for f in paths:
        text = f.read_text(encoding="utf-8")
        out += [c["en"] for c in json.loads(text)] if f.suffix == ".json" else \
            [x.strip() for x in text.splitlines() if x.strip()]
    return out


def _made_font(s: Spec) -> dict[str, bytes]:
    """font/... from the pixel-script generator (font/script.py make_font): the language's own script and font."""
    sys.path.insert(0, str(Path(__file__).resolve().parent / "font"))
    from script import make_font
    return {"font/" + k: v for k, v in make_font(s).items()}


def pack(s: Spec, out: Path, fonts: list[Path] | None = None, check: bool = True,
         lines: list[str] | None = None, provenance: dict | None = None, make_font: bool = True) -> dict:
    compile_reverse, _ = _builders()
    fwd, FV = compile_spec(s)
    rev, RV = compile_reverse(s)
    spec_b = (json.dumps(s.to_json(), indent=1, ensure_ascii=False) + "\n").encode()
    fa, ba = weight_arrays(fwd), weight_arrays(rev)
    parts = {"spec.json": spec_b, "translator/forward.npz": _npz(fa), "translator/back.npz": _npz(ba)}
    parts |= _font_files(fonts or []) if fonts else _made_font(s) if make_font else {}
    if provenance:
        parts["provenance.json"] = (json.dumps(provenance, indent=1, ensure_ascii=False) + "\n").encode()
    font_desc = None
    for d in ("font/font.json", "font/script.json"):  # script.py's script.json describes the script it made
        if d in parts:
            font_desc = json.loads(parts[d])
            break
    manifest = {
        "format": FORMAT, "version": VERSION, "name": s.name,
        "created": time.strftime("%Y-%m-%dT%H:%M:%S%z"), "compiler": {"commit": _commit()},
        "translators": {
            "forward": {"from": "English", "to": s.name, "file": "translator/forward.npz",
                        "weights_sha256": weights_hash(fwd), "weights": int(sum(a.size for a in fa.values())),
                        "d_model": fwd.L.d},
            "back": {"from": s.name, "to": "English", "file": "translator/back.npz",
                     "weights_sha256": weights_hash(rev), "weights": int(sum(a.size for a in ba.values())),
                     "d_model": rev.L.d}},
        "font": {"files": sorted(k for k in parts if k.startswith("font/")), "description": font_desc}
        if any(k.startswith("font/") for k in parts) else None,
        "checks": _scores(s, fwd, FV, rev, RV, lines) if check else None,
        "provenance": provenance,
    }
    parts["README.md"] = _readme(manifest).encode()
    manifest["parts"] = {k: {"sha256": _sha(v), "bytes": len(v)} for k, v in sorted(parts.items())}
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("manifest.json", json.dumps(manifest, indent=1, ensure_ascii=False) + "\n")
        for k, v in sorted(parts.items()):
            z.writestr(k, v, zipfile.ZIP_STORED if k.endswith(".npz") else zipfile.ZIP_DEFLATED)
    return manifest


def _readme(m: dict) -> str:
    t = m["translators"]
    lines = [f"# {m['name']}", "", f"A `.conlang` bundle (format {m['format']} v{m['version']}), made {m['created']}.",
             "", "| Part | What |", "| --- | --- |",
             "| `spec.json` | the language: grammar, lexicon, names, coined words, examples |",
             f"| `translator/forward.npz` | English to {m['name']}: {t['forward']['weights']:,} weights, d_model "
             f"{t['forward']['d_model']}, sha256 `{t['forward']['weights_sha256'][:16]}…` |",
             f"| `translator/back.npz` | {m['name']} to English: {t['back']['weights']:,} weights, d_model "
             f"{t['back']['d_model']}, sha256 `{t['back']['weights_sha256'][:16]}…` |"]
    if m["font"]:
        lines.append(f"| `font/` | the font: {', '.join(f.split('/', 1)[1] for f in m['font']['files'])} |")
    if m["checks"] and m["checks"]["examples"]:
        c = m["checks"]
        lines += ["", f"Examples: {c['forward_exact']}/{c['examples']} translated exactly, {c['round_trips']}/"
                      f"{c['examples']} round trips."]
    if m["checks"] and m["checks"].get("lines"):
        c = m["checks"]
        lines.append(f"Further lines: {c['line_round_trips']}/{c['lines']} round trips.")
    if m["checks"] and m["checks"].get("structure"):
        c = m["checks"]
        lines.append(f"Structure mock-ups: {c['structure_exact']}/{c['structure']} said in the mocked order.")
    lines += ["", "Every weight was written from the spec by hand-written rules, not trained. Run it with "
                  "`tools/conlang/bundle.py translate|back THIS.conlang \"text\"` in the exilecraft repository.", ""]
    return "\n".join(lines)


@dataclass
class Bundle:
    path: Path
    manifest: dict
    spec: Spec
    _z: zipfile.ZipFile = field(repr=False)

    @classmethod
    def open(cls, path: Path) -> "Bundle":
        z = zipfile.ZipFile(path)
        m = json.loads(z.read("manifest.json"))
        if m.get("format") != FORMAT:
            raise ValueError(f"{path} is not a .conlang bundle")
        if m.get("version", 0) > VERSION:
            raise ValueError(f"{path} is format v{m['version']}; this reader knows v{VERSION}")
        return cls(path, m, Spec.from_json(json.loads(z.read("spec.json"))), z)

    def read(self, part: str) -> bytes:
        b = self._z.read(part)
        if _sha(b) != self.manifest["parts"][part]["sha256"]:
            raise ValueError(f"{part} does not match its sha256 in the manifest")
        return b

    def arrays(self, which: str) -> dict[str, np.ndarray]:
        with np.load(io.BytesIO(self.read(self.manifest["translators"][which]["file"]))) as f:
            return {k: f[k] for k in f.files}

    def forward(self):
        model, V = compile_spec(self.spec)
        _load_arrays(model, self.arrays("forward"))
        return model, V

    def back(self):
        compile_reverse, _ = _builders()
        model, V = compile_reverse(self.spec)
        _load_arrays(model, self.arrays("back"))
        return model, V

    def font(self) -> dict[str, bytes]:
        return {p: self.read(p) for p in (self.manifest["font"] or {}).get("files", [])}

    def verify(self) -> list[str]:
        """Each part against its hash; the weights against the ones this compiler writes from the spec; the checks."""
        out = [f"{p}: sha256 ok" for p in self.manifest["parts"] if self.read(p) is not None]
        compile_reverse, _ = _builders()
        built = {"forward": compile_spec(self.spec)[0], "back": compile_reverse(self.spec)[0]}
        for k, model in built.items():
            same = weights_hash(model) == self.manifest["translators"][k]["weights_sha256"]
            out.append(f"{k} weights: " + ("the same as this compiler writes from the spec" if same else
                                           "differ from what this compiler writes now (the bundle's run as stored)"))
        fwd, FV = self.forward()
        rev, RV = self.back()
        c = _scores(self.spec, fwd, FV, rev, RV)
        out.append(f"examples: {c['forward_exact']}/{c['examples']} exact, {c['round_trips']}/{c['examples']} "
                   "round trips")
        return out


def load_spec(arg: str) -> Spec:
    """A spec from a .conlang bundle, a list (.txt), a .csv, a .json, or "urun"."""
    return load_with_provenance(arg)[0]


def load_with_provenance(arg: str) -> tuple[Spec, dict | None]:
    """The spec, and for a dialect (a list whose header says `# dialect_of: X.conlang`) what dialect.resolve
    recorded of its base and its changes; None for anything else."""
    if arg.endswith(SUFFIX):
        b = Bundle.open(Path(arg))
        return b.spec, b.manifest.get("provenance")
    if arg == "urun":
        from urun_adapter import urun_spec
        return urun_spec(), None
    p = Path(arg)
    if p.suffix == ".txt":
        import dialect  # dialects are built by dialect.py
        if dialect.read(p).base:
            return dialect.resolve(p)
    return Spec.load(p), None


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("cmd", choices=["pack", "info", "verify", "translate", "back"])
    ap.add_argument("args", nargs="+")
    ap.add_argument("--font", type=Path, action="append", default=[], help="a font file or folder (repeatable)")
    ap.add_argument("--no-font", action="store_true", help="ship no font (else font/script.py makes one)")
    ap.add_argument("--no-check", action="store_true", help="skip scoring the examples when packing")
    ap.add_argument("--check", type=Path, action="append", default=[],
                    help="more English lines to round-trip when packing (text, or a fixtures .json; repeatable)")
    a = ap.parse_args()
    if a.cmd == "pack":
        out = Path(a.args[1])
        if out.suffix != SUFFIX:
            out = out.with_suffix(SUFFIX)
        s, prov = load_with_provenance(a.args[0])
        m = pack(s, out, a.font, not a.no_check, read_lines(a.check), prov, not a.no_font)
        print(f"wrote {out} ({out.stat().st_size:,} bytes): {len(m['parts'])} parts")
        if m["checks"]:
            c = m["checks"]
            print(f"examples: {c['forward_exact']}/{c['examples']} exact, {c['round_trips']}/{c['examples']} round trips"
                  + (f"; further lines: {c['line_round_trips']}/{c['lines']} round trips" if c.get("lines") else "")
                  + (f"; structure: {c['structure_exact']}/{c['structure']}" if c.get("structure") else ""))
        return 0
    b = Bundle.open(Path(a.args[0]))
    if a.cmd == "info":
        print(json.dumps({k: v for k, v in b.manifest.items() if k != "parts"}, indent=1, ensure_ascii=False))
        for p, v in b.manifest["parts"].items():
            print(f"  {p:28s} {v['bytes']:>12,} bytes  {v['sha256'][:16]}…")
    elif a.cmd == "verify":
        print("\n".join(b.verify()))
    elif a.cmd == "translate":
        model, V = b.forward()
        for t in a.args[1:]:
            print(translate(model, V, t))
    else:
        _, english = _builders()
        model, V = b.back()
        for t in a.args[1:]:
            print(english(model, V, t))
    return 0


if __name__ == "__main__":
    sys.exit(main())
