"""Write the Starfall Wiki as a static site: one HTML file per page, PNG icons, a search index, shared CSS and JS.

    python3 tools/wiki/sitegen.py --from tools/wiki/.cache     # re-render from build.py's last data snapshot (fast)

build.py calls write_site() after it has gathered the data; it also saves the snapshot to .cache/ so the pages can
be re-rendered without reading the jars again. Icons are cached in .cache/icons/ by content (spec plus texture
bytes), so a rebuild only draws what changed; that folder is what CI caches between runs.
"""
from __future__ import annotations

import argparse
import base64
import hashlib
import json
import os
import re
import shutil
import sys
import time
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

sys.path.insert(0, str(HERE.parent / "lang"))
from power_terms import display  # noqa: E402
from advancements import Atlas  # noqa: E402
import icons  # noqa: E402
import layout  # noqa: E402
from fieldguide import FieldGuide  # noqa: E402
from views import RESERVED, Site, cat_slug  # noqa: E402

CACHE = HERE / ".cache"

# ------------------------------------------------ icons, in worker processes
_TEX: dict[str, bytes] = {}
_QUADS: dict[str, list] = {}
_DECODED: dict = {}


def _init(tex: dict[str, bytes], quads: dict[str, list]) -> None:
    global _TEX, _QUADS
    _TEX, _QUADS = tex, quads


def _draw(job: tuple[str, dict, str]) -> tuple[str, bool]:
    name, spec, out = job
    try:
        png = icons.render(spec, _TEX, _QUADS, _DECODED)
    except Exception as e:  # one odd texture must not stop the build; the page falls back to a glyph
        print(f"icon {name}: {spec} failed: {e!r}", file=sys.stderr)
        png = None
    if png is None:
        return name, False
    Path(out).write_bytes(png)
    return name, True


def _textures_of(spec: dict, quads: dict[str, list]) -> list[str]:
    if "q" in spec:
        return sorted({q[0] for q in quads.get(spec["q"]) or []})
    if "p" in spec:
        return [icons.PORTRAIT + spec["p"]]
    v = next(iter(spec.values()))
    return [x for x in (v if isinstance(v, list) else [v]) if x]


def render_icons(specs: list[dict], tex: dict[str, bytes], quads: dict[str, list], out: Path) -> dict[str, str]:
    """Spec key -> icon file name, for every spec that renders. Names are content hashes, so browsers can cache them
    for good and an unchanged icon is never drawn twice (the .cache/icons store)."""
    store = CACHE / "icons"
    store.mkdir(parents=True, exist_ok=True)
    (out / "icons").mkdir(parents=True, exist_ok=True)
    names: dict[str, str] = {}
    jobs = []
    for spec in specs:
        h = hashlib.sha1(json.dumps(spec, sort_keys=True).encode())
        for t in _textures_of(spec, quads):
            h.update(t.encode() + b"\0" + hashlib.sha1(tex.get(t, b"")).digest())
        if "q" in spec:
            h.update(json.dumps(quads.get(spec["q"])).encode())
        name = h.hexdigest()[:16] + ".png"
        names[icons.key(spec)] = name
        miss = store / (name + ".none")
        if not (store / name).exists() and not miss.exists():
            jobs.append((name, spec, str(store / name)))
    t0 = time.time()
    if jobs:
        workers = max(1, (os.cpu_count() or 2) - 1)
        with ProcessPoolExecutor(workers, initializer=_init, initargs=(tex, quads)) as ex:
            for name, ok in ex.map(_draw, jobs, chunksize=16):
                if not ok:
                    (store / (name + ".none")).touch()
    print(f"icons: {len(names)} specs, {len(jobs)} drawn in {time.time() - t0:.0f}s, the rest cached", file=sys.stderr)
    done: dict[str, str] = {}
    for k, name in names.items():
        src = store / name
        if src.exists():
            dst = out / "icons" / name
            if not dst.exists():
                try:
                    os.link(src, dst)
                except OSError:
                    shutil.copyfile(src, dst)
            done[k] = name
    return done


# ------------------------------------------------ pages
def _art(art: dict[str, str], out: Path):
    (out / "art").mkdir(exist_ok=True)
    written: dict[str, str | None] = {}

    def get(src: str) -> str | None:
        if src not in written:
            uri = art.get(src)
            if not uri or "," not in uri:
                written[src] = None
            else:
                head, data = uri.split(",", 1)
                ext = "jpg" if "jpeg" in head else "png"
                name = f"art/{hashlib.sha1(src.encode()).hexdigest()[:12]}.{ext}"
                (out / name).write_bytes(base64.b64decode(data))
                written[src] = name
        return written[src]
    return get


# The wiki also reads upstream jar names, ledger prose and cached snapshots.
# Change only visible spans and accessible labels. URLs, IDs and slugs route
# existing pages, including the in-game lookup key and the search index.
_LABEL = re.compile(r'(\b(?:alt|title|content|aria-label|data-about)=")([^"]*)"|(data-cyc=\')([^\']*)\'')
_SPAN = re.compile(r"<[^>]*>|[^<]+")


def player_page(page: str) -> str:
    if "redstone" not in page.lower():
        return page

    def span(match):
        text = match[0]
        if not text.startswith("<"):
            return display(text)
        return _LABEL.sub(lambda m: m[1] + display(m[2]) + '"' if m[1] else m[3] + display(m[4]) + "'", text)

    return _SPAN.sub(span, page)


def write_site(data: dict, tex: dict[str, bytes], quads: dict[str, list], art: dict[str, str], out: Path,
               extra: dict[str, list[tuple[str, str]]] | None = None) -> dict:
    """Render everything into out/ (cleared first). Returns counts for the build report."""
    if out.exists():
        shutil.rmtree(out)
    out.mkdir(parents=True)
    for p in data["pages"] + data["guides"]:  # a page may not take a file name the site itself uses
        if p["s"] in RESERVED:
            p["s"] += "-page"
    specs = {icons.key(x["sp"]): x["sp"] for x in data["pages"] + list(data["items"].values()) if x.get("sp")}
    specs.update((icons.key(sp), sp) for sp in data.get("adv_icons", {}).values())
    names = render_icons(list(specs.values()), tex, quads, out)
    site = Site(data, lambda sp: names.get(icons.key(sp)) if sp else None, extra)
    get_art = _art(art, out)

    css, js = (HERE / "web" / "wiki.css").read_bytes(), (HERE / "web" / "wiki.js").read_bytes()
    field = FieldGuide(site)
    field_assets = [(HERE / "web" / f"field.{ext}") for ext in ("css", "js")]
    for asset in field_assets:
        shutil.copyfile(asset, out / asset.name)
    rev = hashlib.sha1(css + js + b"".join(p.read_bytes() for p in field_assets)).hexdigest()[:8]
    (out / "wiki.css").write_bytes(css)
    (out / "wiki.js").write_bytes(js)
    branding = HERE.parents[1] / "launcher" / "icons"
    for name in ("favicon.ico", "apple-touch-icon.png"):
        shutil.copyfile(branding / name, out / name)
    shutil.copyfile(branding / "32.png", out / "favicon.png")
    rail = layout.rail(site)
    title = data["meta"].get("title", "Starfall Wiki")

    written = set()

    def write(name: str, page_title: str, body: str, desc: str = "", cls: str = "") -> None:
        if name.casefold() in written:
            raise ValueError(f"Duplicate wiki URL: {name}")
        written.add(name.casefold())
        (out / name).write_text(player_page(layout.shell(page_title, body, rail, name, rev, desc, cls)), encoding="utf-8")

    t0 = time.time()
    for p in data["pages"]:
        write(site.href(p["s"]), f'{p["t"]} · {title}', layout.view_page(site, p, get_art), layout.describe(p))
    for g in data["guides"]:
        write(site.href(g["s"]), f'{g["t"]} · {title}', layout.view_guide(site, g), g.get("blurb") or "")
    for c in site.cats:
        write(site.href(cat_slug(c)), f"{c} · {title}", layout.view_category(site, c), f"Every page in the category {c}.")
    write("all.html", f"All categories · {title}", layout.view_all(site))
    write("index.html", title, layout.view_main(site, len(data["recipes"])), data["meta"].get("tagline", ""), "home")
    write("search.html", f"Search · {title}", layout.view_search())
    write("random.html", f"Random page · {title}", '<article class="page"><p>Opening a random page…</p></article>')
    write("404.html", f"No such page · {title}", layout.view_missing())
    held: dict[str, list[str]] = {}  # slug -> every other id the page holds (build.py "ids"), so #id/<id> finds it
    for rid, slug in (data.get("ids") or {}).items():
        held.setdefault(slug, []).append(rid)
    idx = [[p["t"], p["s"], site.sub(p) + (f' · Act {p["a"]}' if p.get("a") is not None else ""), names.get(icons.key(p["sp"])) if p.get("sp") else "",
            " ".join(dict.fromkeys([p.get("id") or ""] + [v[0] for v in p.get("var") or []] + held.get(p["s"], [])))] for p in data["pages"]]
    idx += [[g["t"], g["s"], "Guide", "", ""] for g in data["guides"]]
    idx += Atlas(site).write(write, title)
    idx += field.write(write, title, out)
    idx = [[display(name), slug, display(kind), *rest] for name, slug, kind, *rest in idx]
    (out / "search.json").write_text(json.dumps(idx, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    n_html = sum(1 for _ in out.glob("*.html"))
    print(f"pages: {n_html} HTML files in {time.time() - t0:.0f}s", file=sys.stderr)
    return {"html": n_html, "icons": len(names)}


def save_snapshot(data: dict, tex: dict[str, bytes], quads: dict[str, list], art: dict[str, str]) -> None:
    """build.py's gathered data, so sitegen.py --from can re-render without the jars."""
    CACHE.mkdir(exist_ok=True)
    (CACHE / "wiki.json").write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    (CACHE / "textures.json").write_text(json.dumps({k: base64.b64encode(v).decode() for k, v in tex.items()}), encoding="utf-8")
    (CACHE / "quads.json").write_text(json.dumps(quads, separators=(",", ":")), encoding="utf-8")
    (CACHE / "art.json").write_text(json.dumps(art), encoding="utf-8")


def load_snapshot(d: Path) -> tuple[dict, dict[str, bytes], dict[str, list], dict[str, str]]:
    data = json.loads((d / "wiki.json").read_text(encoding="utf-8"))
    if (d / "textures.json").exists():
        tex = {k: base64.b64decode(v) for k, v in json.loads((d / "textures.json").read_text()).items()}
        quads = json.loads((d / "quads.json").read_text())
        art = json.loads((d / "art.json").read_text())
    else:  # the old single-page build's data/sprites.json and data/models.json
        sp = json.loads((d / "sprites.json").read_text())
        tex = {k: base64.b64decode(v.split(",", 1)[1]) for k, v in sp.items() if v.startswith("data:image/png")}
        art = {k[4:]: v for k, v in sp.items() if k.startswith("art:")}
        quads = {k[2:]: v for k, v in json.loads((d / "models.json").read_text()).items()}
    return data, tex, quads, art


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--from", dest="src", default=str(CACHE), help="a snapshot folder (build.py writes .cache/)")
    ap.add_argument("--out", default=str(HERE / "dist"))
    a = ap.parse_args()
    import matrix_pages  # noqa: E402  the compatibility matrix as sections on mod pages
    d, t, q, r = load_snapshot(Path(a.src))
    print(write_site(d, t, q, r, Path(a.out), matrix_pages.sections(d)))
