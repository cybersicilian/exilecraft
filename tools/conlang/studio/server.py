"""Conlang Studio: a local page for building languages (python3 tools/conlang/conlang.py studio).

Standard library only. The page (index.html, app.css, js/) talks to /api/<verb> with JSON: every POST names the
language by its path and gets back what changed. It listens on 127.0.0.1 only."""
from __future__ import annotations

import json
import mimetypes
import sys
import traceback
import webbrowser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Lock
from typing import Callable

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
for _p in (ROOT / "adapters", ROOT / "back", ROOT):
    if str(_p) not in sys.path:
        sys.path.insert(0, str(_p))

from studio import docs, newlang, views  # noqa: E402

LOCK = Lock()  # one change at a time: the compiler and the open documents aren't thread-safe
Handler = Callable[[dict], dict]


def _doc(q: dict) -> docs.Doc:
    return docs.open_doc(q["path"])


def _state(d: docs.Doc) -> dict:
    return {"doc": views.summary(d)}


def _changed(d: docs.Doc) -> dict:
    return _state(d)


def api_languages(q: dict) -> dict:
    return {"languages": docs.known()}


def api_open(q: dict) -> dict:
    return _state(_doc(q))


def api_new(q: dict) -> dict:
    p = newlang.create(q["name"], **{k: q[k] for k in ("order", "adposition", "endings", "sounds", "gender") if q.get(k)})
    return _state(docs.open_doc(p))


def api_edit(q: dict) -> dict:
    d = _doc(q)
    d.change(q.get("lines", []), q.get("drops", []), q.get("section", ""))
    return _changed(d)


def api_section(q: dict) -> dict:
    d = _doc(q)
    d.set_section_text(q["kind"], q["text"])
    return _changed(d)


def api_undo(q: dict) -> dict:
    d = _doc(q)
    d.undo()
    return _changed(d)


def api_forward(q: dict) -> dict:
    return views.forward(_doc(q), q.get("text", ""), q.get("speaker", ""), q.get("listener", ""))


def api_back(q: dict) -> dict:
    return views.back(_doc(q), q.get("text", ""), q.get("speaker", ""), q.get("listener", ""))


def api_classes(q: dict) -> dict:
    return {"classes": views.classes(_doc(q))}


def api_words(q: dict) -> dict:
    d = _doc(q)
    return {"rows": views.words(d), "missing": views.missing(d, q.get("text", ""))}


def api_coin(q: dict) -> dict:
    return {"coined": views.coin(_doc(q), q.get("english", []))}


def api_examples(q: dict) -> dict:
    return {"rows": views.examples(_doc(q))}


def api_switches(q: dict) -> dict:
    return {"rows": views.switches(_doc(q))}


def api_structure(q: dict) -> dict:
    return {"rows": views.structure_rows(_doc(q))}


def api_structure_suggest(q: dict) -> dict:
    return views.structure_suggest(_doc(q), q.get("text", ""), q.get("mock", ""))


def api_structure_find(q: dict) -> dict:
    return views.structure_find(_doc(q))


def api_parts(q: dict) -> dict:
    return {"parts": views.parts(_doc(q))}


def api_script(q: dict) -> dict:
    """The script's `# script.*` options, what it is, and a specimen of the examples in it."""
    d = _doc(q)
    import sections
    sec = sections.get("script")
    if not sec:
        return {"script": None}
    lines = [e.get("out", "") for e in d.spec.examples if e.get("out")][:4] or [q.get("text", "")]
    s, *_ = d.nets()
    obj = d.spec.extra.get("script")
    return {"script": {"options": {k: str(v) for k, v in (d.spec.grammar.get("script") or {}).items()},
                       "describe": sec.describe(obj) if obj is not None else "",
                       "lines": [{"text": x, "png": views.glyphs(d, x)} for x in lines if x]}}


def api_dialect_new(q: dict) -> dict:
    p = newlang.create_dialect(Path(q["path"]), q["name"], q.get("shifts", []))
    return _state(docs.open_doc(p))


def api_dialect(q: dict) -> dict:
    """An open dialect: its shifts (editable), what each step did, and words before and after the shifts."""
    import dialect
    d = _doc(q)
    if d.kind != "list" or not dialect.read(d.path).base:
        return {"dialect": None}
    src = dialect.read(d.path)
    if "shifts" in q:
        d.set_text(newlang.set_shifts(d.text, q["shifts"]))
        src = dialect.read(d.path)
    prov = d.spec.extra.get("dialect") or {}
    base_words = []
    try:
        base, _ = dialect._load_base(dialect.base_path(src.base, d.path))
        base_words = [w for ws in base.lexicon.values() for w in ws.values() if not w.startswith("@")][:400]
    except Exception:
        pass
    samples = [(w, dialect.shift(w, src.shifts)) for w in base_words]
    changed = [f"{a} → {b}" for a, b in samples if a != b][:12]
    return {"dialect": {"base": src.base, "shifts": [list(x) for x in src.shifts], "steps": dialect.describe(prov),
                        "changed": changed, "changed_count": sum(a != b for a, b in samples)}}


def api_save(q: dict) -> dict:
    d = _doc(q)
    d.save()
    return _changed(d)


def api_pack(q: dict) -> dict:
    d = _doc(q)
    m = d.pack()
    return {**_changed(d), "manifest": m}


def api_bundle(q: dict) -> dict:
    """The bundle's sections, and the verify report when asked."""
    import bundle
    d = _doc(q)
    p = d.bundle_path()
    if not p.exists():
        return {"exists": False, "path": str(p)}
    b = bundle.Bundle.open(p)
    rows = [{"kind": k, "derived": bool(e.get("derived")), "version": e.get("version"), "files": len(e["files"]),
             "bytes": sum(len(x) for x in b.stored.get(k, {}).values()), "requires": e.get("requires", [])}
            for k, e in b.manifest["sections"].items()]
    out = {"exists": True, "path": str(p), "rows": rows, "scores": b.manifest.get("scores", {}),
           "created": b.manifest.get("created", ""), "notes": b.notes, "size": p.stat().st_size}
    if q.get("verify"):
        report = b.verify()
        out |= {"report": report, "failures": b.failures(report)}
    return out


ROUTES: dict[str, Handler] = {k[4:].replace("_", "/"): v for k, v in globals().items() if k.startswith("api_")}


class Studio(BaseHTTPRequestHandler):
    def log_message(self, fmt: str, *args) -> None:  # quiet: the page shows errors itself
        pass

    def _send(self, code: int, body: bytes, ctype: str) -> None:
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self) -> None:
        path = self.path.split("?", 1)[0]
        if path.startswith("/download/"):
            return self._download(path[len("/download/"):])
        rel = "index.html" if path in ("/", "") else path.lstrip("/")
        f = (HERE / rel).resolve()
        if not f.is_relative_to(HERE) or not f.is_file() or f.suffix not in (".html", ".css", ".js", ".png", ".svg"):
            return self._send(404, b"not found", "text/plain")
        self._send(200, f.read_bytes(), mimetypes.guess_type(f.name)[0] or "application/octet-stream")

    def _download(self, name: str) -> None:
        from urllib.parse import unquote
        p = Path(unquote(name)).resolve()
        if p.suffix not in (".conlang", ".txt") or not p.is_relative_to(ROOT) or not p.is_file():
            return self._send(404, b"not found", "text/plain")
        self.send_response(200)
        self.send_header("Content-Type", "application/zip" if p.suffix == ".conlang" else "text/plain")
        self.send_header("Content-Disposition", f'attachment; filename="{p.name}"')
        body = p.read_bytes()
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_POST(self) -> None:
        route = self.path.split("?", 1)[0].removeprefix("/api/")
        fn = ROUTES.get(route)
        if not fn:
            return self._send(404, b'{"error": "no such call"}', "application/json")
        try:
            q = json.loads(self.rfile.read(int(self.headers.get("Content-Length") or 0)) or b"{}")
            with LOCK:
                out = fn(q)
            self._send(200, json.dumps(out, ensure_ascii=False).encode(), "application/json")
        except Exception as e:  # the page shows the message; the terminal gets the trace
            traceback.print_exc()
            self._send(200, json.dumps({"error": str(e) or type(e).__name__}).encode(), "application/json")


def serve(port: int = 8765, open_paths: list[Path] | None = None, browser: bool = True) -> int:
    for p in open_paths or []:
        docs.open_doc(p)
    srv = ThreadingHTTPServer(("127.0.0.1", port), Studio)
    url = f"http://127.0.0.1:{port}/"
    print(f"Conlang Studio at {url} (Ctrl-C stops it)")
    if browser:
        webbrowser.open(url)
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        pass
    return 0


if __name__ == "__main__":
    import argparse
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("paths", nargs="*", type=Path)
    ap.add_argument("--port", type=int, default=8765)
    ap.add_argument("--no-browser", action="store_true")
    a = ap.parse_args()
    sys.exit(serve(a.port, a.paths, not a.no_browser))
