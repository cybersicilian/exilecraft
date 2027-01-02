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
from power_terms import display, needs_translation, prose  # noqa: E402
from advancements import Atlas  # noqa: E402
import icons  # noqa: E402
import layout  # noqa: E402
from field_html import SKILLS  # noqa: E402
from fieldguide import FieldGuide  # noqa: E402
from paging import PAGE_SIZE, page_url, table_pages  # noqa: E402
from catalogues import Catalogues  # noqa: E402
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
    if "i" in spec:
        return [spec["i"]]
    if "q" in spec:
        return sorted({q[0] for q in quads.get(spec["q"]) or []})
    if "p" in spec:
        return [icons.PORTRAIT + spec["p"]]
    if "l" in spec:
        return list(spec["l"])
    v = next(iter(spec.values()))
    return [x for x in (v if isinstance(v, list) else [v]) if x]


def icon_name(spec: dict, tex: dict[str, bytes], quads: dict[str, list]) -> str:
    """Reuse existing files unless their inputs or decoding have changed."""
    h = hashlib.sha1(json.dumps(spec, sort_keys=True).encode())
    for t in _textures_of(spec, quads):
        raw = tex.get(t, b"")
        h.update(t.encode() + b"\0" + hashlib.sha1(raw).digest())
        # Pages also caches .none markers. Discard earlier misses for
        # interlaced PNGs and layers wider than a single frame is tall.
        if raw[28:29] == b"\x01":
            h.update(b"adam7")
        if "l" in spec and raw[16:20] > raw[20:24]:
            h.update(b"wide-layer")
        if icons.uses_atlas(spec) and raw[20:24] > raw[16:20]:
            h.update(b"full-atlas")
    if "q" in spec:
        h.update(json.dumps(quads.get(spec["q"])).encode())
    return h.hexdigest()[:16] + ".png"


def render_icons(specs: list[dict], tex: dict[str, bytes], quads: dict[str, list], out: Path) -> dict[str, str]:
    """Spec key -> icon file name, for every spec that renders. Names are content hashes, so browsers can cache them
    for good and an unchanged icon is never drawn twice (the .cache/icons store)."""
    store = CACHE / "icons"
    store.mkdir(parents=True, exist_ok=True)
    (out / "icons").mkdir(parents=True, exist_ok=True)
    names: dict[str, str] = {}
    cached = set(os.listdir(store))
    present = set(os.listdir(out / "icons"))
    jobs = {}
    for spec in specs:
        name = icon_name(spec, tex, quads)
        names[icons.key(spec)] = name
        if name not in cached and name + ".none" not in cached:
            jobs[name] = (name, spec, str(store / name))
    t0 = time.time()
    if jobs:
        workers = max(1, (os.cpu_count() or 2) - 1)
        with ProcessPoolExecutor(workers, initializer=_init, initargs=(tex, quads)) as ex:
            for name, ok in ex.map(_draw, jobs.values(), chunksize=16):
                if ok:
                    cached.add(name)
                else:
                    (store / (name + ".none")).touch()
    print(f"icons: {len(names)} specs, {len(jobs)} drawn in {time.time() - t0:.0f}s, the rest cached", file=sys.stderr)
    done: dict[str, str] = {}
    for k, name in names.items():
        src = store / name
        if name in cached:
            dst = out / "icons" / name
            if name not in present:
                try:
                    os.link(src, dst)
                except OSError:
                    shutil.copyfile(src, dst)
                present.add(name)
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
    if not needs_translation(page):
        return page

    def span(match):
        text = match[0]
        if not text.startswith("<"):
            return prose(text)
        # Accessible tag names include the unchanged registry identifier
        # beside the player-facing material name, just like tag previews.
        return _LABEL.sub(lambda m: m[1] + prose(m[2]) + '"' if m[1] else m[3] + display(m[4]) + "'", text)

    return _SPAN.sub(span, page)


def compact_cycles(page: str) -> str:
    """Keep each set of interchangeable ingredients just once per page."""
    seen: dict[str, int] = {}

    def compact(m):
        pairs = m[1]
        if pairs in seen:
            return f" data-cyc='{seen[pairs]}'"
        seen[pairs] = len(seen)
        # The attribute is single-quoted. Apostrophes and markup stay escaped.
        return m[0].replace("&quot;", '"')

    return re.sub(r" data-cyc='([^']+)'", compact, page) if "data-cyc=" in page else page


def legacy_categories(out: Path) -> None:
    """Preserve older category and article links without indexing a second copy."""
    for slug, target, label in (
        (cat_slug("In the progression ledger"), "guide-progression.html", "Progression"),
        (cat_slug("Pages without a sprite"), "all.html", "All Categories"),
        (cat_slug("Placeholder art"), "all.html", "All Categories"),
        ("pixie-dust", "resonant-pixie-dust.html", "Resonant Pixie Dust"),
    ):
        dest = out / (slug + ".html")
        if not dest.exists() and (out / target).is_file():
            dest.write_text(f'<!doctype html><html lang="en"><meta charset="utf-8"><title>{label}</title>'
                            f'<meta http-equiv="refresh" content="0; url={target}">'
                            f'<a href="{target}">{label}</a></html>', encoding="utf-8")


def check_starter(page: str) -> None:
    """Catch accidental catalogue embeds in the complete HTML, including navigation."""
    size = len(page.encode("utf-8"))
    if size > 16 * 1024 or len(re.findall(r"<tr\b", page, re.I)) > 10:
        raise ValueError(f"Getting Started is {size:,} bytes. Link to large tables from the short guide.")


def check_size(name: str, page: str) -> None:
    """Catch accidentally embedded catalogues in the public edition."""
    if name == "guide-getting-started.html":
        check_starter(page)
    elif len(page.encode("utf-8")) > 192 * 1024:
        raise ValueError(f"{name} exceeds 192 KiB. Move large lists onto linked pages.")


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
    for key in ("adv_icons", "fluid_icons"):
        specs.update((icons.key(sp), sp) for sp in data.get(key, {}).values())
    for texture in data.get("inline_icons", []):
        spec = {"i": texture}
        specs[icons.key(spec)] = spec
    names = render_icons(list(specs.values()), tex, quads, out)
    site = Site(data, lambda sp: names.get(icons.key(sp)) if sp else None, extra)
    atlas = Atlas(site)
    if not data["meta"].get("reference"):
        from player_content import prepare
        prepare(site, atlas)
    from construction_pages import ConstructionPages
    construction = ConstructionPages(atlas)
    get_art = _art(art, out)

    css, js = (HERE / "web" / "wiki.css").read_bytes(), (HERE / "web" / "wiki.js").read_bytes()
    field = FieldGuide(site)
    from multiblock_links import connect
    connect(construction, field)
    extras = [HERE / "web" / f"{name}.{ext}" for name in ("field", "skills") for ext in ("css", "js")]
    for asset in extras:
        shutil.copyfile(asset, out / asset.name)
    catalogue_js = (HERE / "web" / "catalogue.js").read_bytes()
    (out / "catalogue.js").write_bytes(catalogue_js)
    rev = hashlib.sha1(css + js + catalogue_js + b"".join(p.read_bytes() for p in extras)).hexdigest()[:8]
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
        body = construction.annotate(name, body)
        if name == SKILLS + ".html":
            from wiki_symbols import heading_icons
            body = heading_icons(site, body)
        if name.casefold() in written:
            raise ValueError(f"Duplicate wiki URL: {name}")
        written.add(name.casefold())
        page = compact_cycles(player_page(layout.shell(page_title, body, rail, name, rev, desc, cls)))
        if not data["meta"].get("reference"):
            check_size(name, page)
        (out / name).write_text(page, encoding="utf-8")

    t0 = time.time()
    def write_table(name: str, label: str, body: str, desc: str = "", cls: str = "") -> None:
        base = name.removesuffix(".html")
        for n, part in enumerate(table_pages(out, base, body, cls == "field"), 1):
            page_title = label if n == 1 else f"{label} · Page {n}"
            write(page_url(base, n), page_title, part, desc, cls)

    def write_part(name: str, label: str, body: str) -> None:
        write(name, label, body, cls="directory" if 'class="page catalogue"' in body else "")

    from article_reference import disambiguate, notes, room_effects
    if not data["meta"].get("reference"):
        room_effects(site)
        notes(site)
    ambiguous = disambiguate(site, write, title)
    book = Catalogues(site, write_part, out)
    for p in data["pages"]:
        cls = "skills" if p["k"] == "skill" and not data["meta"].get("reference") else ""
        write(site.href(p["s"]), f'{p["t"]} · {title}', layout.view_page(site, p, get_art, book), layout.describe(p), cls)
    for g in data["guides"]:
        emit = write_table if g["s"] == "removed-content" else write
        emit(site.href(g["s"]), f'{g["t"]} · {title}', layout.view_guide(site, g), g.get("blurb") or "")
    from inventory_pages import write_records
    write_records(site, write, title)
    for c in site.cats:
        cls = "directory" if len(site.cats[c]) > PAGE_SIZE else ""
        write(site.href(cat_slug(c)), f"{site.category_label(c)} · {title}",
              layout.view_category(site, c, book), f"Browse {site.category_label(c)}.", cls)
    write("all.html", f"All Categories · {title}", layout.view_all(site))
    if not data["meta"].get("reference"):
        legacy_categories(out)
    write("index.html", title, layout.view_main(site, len(data["recipes"])), data["meta"].get("tagline", ""), "home")
    write("search.html", f"Search · {title}", layout.view_search())
    write("random.html", f"Random Page · {title}", '<article class="page"><p>Opening a random page…</p></article>')
    write("404.html", f"No Such Page · {title}", layout.view_missing())
    held: dict[str, list[str]] = {}  # slug -> every other id the page holds (build.py "ids"), so #id/<id> finds it
    for rid, slug in (data.get("ids") or {}).items():
        held.setdefault(slug, []).append(rid)
    idx = [[p["t"], p["s"], site.sub(p) + (f' · Act {p["a"]}' if p.get("a") is not None else ""), names.get(icons.key(p["sp"])) if p.get("sp") else "",
            " ".join(dict.fromkeys([p.get("id") or ""] + [v[0] for v in p.get("var") or []] + held.get(p["s"], [])))] for p in data["pages"]]
    # Topic words are separate from registry IDs used by the in-game lookup.
    idx += [[g["t"], g["s"], "Guide", "", "", g.get("topics", "")] for g in data["guides"]]
    idx += ambiguous
    idx += construction.write(write, title)
    idx += atlas.write(write, title, out)
    idx += field.write(write_table, title, out)
    from recipe_chain import publish
    idx.append(publish(site, book.recipes, write, out, title))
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
