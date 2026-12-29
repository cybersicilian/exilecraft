"""Whole pages: the shared shell (header, rail, scripts) and one view per kind of page. Uses views.Site's pieces."""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path
from typing import Callable

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "lang"))
from power_terms import display  # noqa: E402
from views import BROWSE, ONE, TYPE, Page, Site, cat_slug, esc

def rail(site: Site) -> str:
    """The left rail, identical on every page except the current link (marked by shell())."""
    w, cnt = site.w, site.count
    a = lambda href, t, n=None: f'<a href="{href}">{esc(t)}{f"<span>{n}</span>" if n is not None else ""}</a>'
    top = w["guides"]
    loose = [g for g in top if not g.get("grp")]
    out = ['<h4>Wiki</h4>', a("index.html", "Main page"), a("field-guide.html", "Field Guide"),
           a("advancements.html", "Advancement map"),
           *(a(site.href(g["s"]), g["t"]) for g in loose[:4]),
           '<h4>Browse</h4>', *(a(site.href(cat_slug(TYPE[k])), TYPE[k], cnt[k]) for k in BROWSE if cnt[k])]
    if loose[4:]:
        out += ['<h4>More guides</h4>', *(a(site.href(g["s"]), g["t"]) for g in loose[4:])]
    ledger = [g for g in top if g.get("grp") == "ledger"]
    if ledger:
        out += ['<h4>Progression ledger</h4>', *(a(site.href(g["s"]), g["t"]) for g in ledger)]
    out += ['<h4>Tools</h4>', a("random.html", "Random page"), a("all.html", "All categories")]
    return "".join(out)


def shell(title: str, body: str, rail_html: str, here: str, rev: str, desc: str = "", main_cls: str = "") -> str:
    field = (f'<link rel="stylesheet" href="field.css?v={rev}"><script src="field.js?v={rev}" defer></script>'
             if main_cls == "field" else "")
    cur = f'href="{here}"'
    rail_html = rail_html.replace(cur + ">", cur + ' class="on" aria-current="page">', 1)
    meta = f'<meta name="description" content="{esc(desc[:180])}">' if desc else ""
    return f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>{esc(title)}</title>{meta}
<link rel="icon" type="image/x-icon" sizes="16x16 32x32 48x48" href="favicon.ico">
<link rel="icon" type="image/png" sizes="32x32" href="favicon.png">
<link rel="apple-touch-icon" sizes="180x180" href="apple-touch-icon.png">
<link rel="preconnect" href="https://fonts.googleapis.com"><link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Pixelify+Sans:wght@500;700&family=IBM+Plex+Sans:ital,wght@0,400;0,500;0,600;1,400&family=IBM+Plex+Mono:wght@400;500&display=swap">
<link rel="stylesheet" href="wiki.css?v={rev}"><script src="wiki.js?v={rev}" defer></script>{field}
<script>try{{var t=localStorage.getItem("wiki-theme");if(t)document.documentElement.dataset.theme=t}}catch(e){{}}</script>
</head><body>
<header class="top"><div class="top-in">
<button class="menu-btn" id="menu-btn" aria-label="Menu" aria-controls="rail">☰</button>
<a class="brand" href="index.html"><canvas id="logo" width="16" height="16"></canvas><b>Starfall Wiki<small>Exilecraft</small></b></a>
<form class="search" action="search.html" role="search"><svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="10" cy="10" r="7"/><path d="M15 15l6 6"/></svg>
<input id="q" name="q" type="search" placeholder="Search the wiki…  ( / )" autocomplete="off" aria-label="Search the wiki"><div class="sugg" id="sugg" hidden></div></form>
<button class="theme-btn" id="theme-btn" type="button">Auto</button>
</div></header>
<div class="shell"><nav class="rail" id="rail" aria-label="Wiki">{rail_html}</nav>
<main id="view"{f' class="{main_cls}"' if main_cls else ""}>{body}</main></div>
</body></html>
"""


def first_text(h: str) -> str:
    return re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", h or "")).strip()


def view_page(site: Site, p: Page, art: Callable[[str], str | None]) -> str:
    w = site.w
    crumbs = [site.link(cat_slug(TYPE.get(p["k"], p["k"])), TYPE.get(p["k"], p["k"]))]
    if p.get("m") and p["m"] in w["mods"]:
        crumbs.append(site.mod_link(p["m"]))
    h = [site.crumbs(*crumbs), f'<h1>{esc(p["t"])}</h1><div class="body">']
    if p.get("cut"):
        rb = (p.get("led") or {}).get("replaced_by")
        use = f"; use {site.item_link(rb) if re.match(r'^[a-z0-9_]+:', rb) else esc(rb)} instead" if rb else ""
        h.append(f'<p class="cutnote">This is cut from the pack by the progression ledger{use}.</p>')
    h.append(site.infobox(p, art))
    h.append(site.fix_links(p.get("d") or ""))
    for hd, b in p.get("sec") or []:
        h.append(f"<h2>{esc(hd)}</h2>{site.fix_links(b)}")
    for hd, b in site.extra.get(p["s"], []):
        h.append(f"<h2>{esc(hd)}</h2>{site.fix_links(b)}")
    if p["k"] == "act":
        h.append(act_contents(site, p))
    if p["k"] == "mod" and p.get("m"):
        h.append(site.by_kind([q for q in site.pages if q.get("m") == p["m"] and q["k"] != "mod"], lambda k: TYPE[k]))
    if p["k"] in ("biome", "boss"):
        mobs = [site.by_slug[s] for s in p.get("mobs") or [] if s in site.by_slug]
        if mobs:
            h.append(f"<h2>Inhabitants</h2>{site.listing(mobs)}")
    hab = [site.by_slug[s] for s in p.get("hab") or [] if s in site.by_slug]
    if hab:
        h.append(f"<h2>Found in</h2>{site.listing(hab)}")
    h.append(site.drops_table(p.get("dr"), "Contents" if p["k"] == "chest" else "Drops when mined" if p["k"] == "block" else "Drops"))
    if p.get("fr"):
        groups: dict[str, list[str]] = {}
        for how, s in p["fr"]:
            groups.setdefault(how, []).append(s)
        lis = "".join(f'<li><b>{esc(how)}</b>: {", ".join(site.link(s, site.by_slug[s]["t"]) if s in site.by_slug else esc(s) for s in ss)}</li>'
                      for how, ss in groups.items())
        h.append(f"<h2>Obtained from</h2><ul>{lis}</ul>")
    h.append(site.recipe_table(p.get("rc"), "Crafting"))
    h.append(site.recipe_table(p.get("ru"), "Used in"))
    used = [site.by_slug[s] for s in p.get("usedby") or [] if s in site.by_slug]
    if used:
        h.append(f"<h2>Used in brews</h2>{site.listing(used)}")
    if p.get("path"):
        h.append(site.path_diagram(p["path"]))
    if p.get("var"):
        mat = p["k"] == "material"
        rows = "".join(f'<tr><td><span class="il">{site.slot(site.info(i)["sp"], t, "item")}<span>{esc(t)}</span></span></td><td><code>{esc(i)}</code></td>'
                       f'<td class="num">{esc(a) if a is not None else ""}</td></tr>' for i, t, a in p["var"])
        what = f"{len(p['var'])} forms of {esc(p['t'])}, from every mod in the pack, share this page" if mat else f"{len(p['var'])} variants share this page"
        h.append(f'<h2>{"Forms" if mat else "Variants"}</h2><p class="meta">{what}; recipes and drops below cover all of them.</p>'
                 f'<div class="tw"><table class="wt"><thead><tr><th>{"Form" if mat else "Variant"}</th><th>ID</th><th class="num">Act</th></tr></thead><tbody>{rows}</tbody></table></div>')
    if p.get("mem"):
        n = p.get("memn") or len(p["mem"])
        shown = f"; the first {len(p['mem'])} are shown" if n > len(p["mem"]) else ""
        rows = []
        for i in p["mem"]:
            inf = site.info(i)
            name = site.link(inf["s"], inf["t"]) if inf["s"] in site.by_slug else esc(inf["t"])
            rows.append(f'<tr><td><span class="il">{site.slot(inf["sp"], inf["t"], inf["k"])}{name}</span></td><td><code>{esc(i)}</code></td></tr>')
        h.append(f'<h2>Members</h2><p class="meta">{n} entr{"y" if n == 1 else "ies"} match <code>{esc(p.get("pat") or "")}</code> and share this row of the ledger{shown}.</p>'
                 f'<div class="tw"><table class="wt"><thead><tr><th>Member</th><th>ID</th></tr></thead><tbody>{"".join(rows)}</tbody></table></div>')
    h.append("</div>")
    h.append(site.navs_for(p))
    h.append(f'<div class="cats"><b>Categories:</b>{"".join(site.link(cat_slug(c), c) for c in p.get("c") or [])}</div>')
    return f'<article class="page">{"".join(h)}</article>'


def act_contents(site: Site, p: Page) -> str:
    i = site.acts.index(p)
    prev = f'← {site.link(site.acts[i - 1]["s"], site.acts[i - 1]["t"])}' if i > 0 else ""
    nxt = f'{site.link(site.acts[i + 1]["s"], site.acts[i + 1]["t"])} →' if i < len(site.acts) - 1 else ""
    pages = [q for q in site.pages if q.get("a") == p["a"] and q["k"] not in ("act", "perk")]
    return f'<p class="meta">{prev}{" · " if prev and nxt else ""}{nxt}</p>' + site.by_kind(pages, lambda k: f"{TYPE[k]} in this act")


def view_category(site: Site, c: str) -> str:
    lst = site.cats.get(c) or []
    acts = sorted({p["a"] for p in lst if p.get("a") is not None})
    chips = ""
    if len(acts) > 1 and len(lst) > 12:
        chips = ('<div class="filters" id="actf" role="group" aria-label="Filter by act"><button class="chip on" data-a="">All acts</button>'
                 + "".join(f'<button class="chip" data-a="{a}">Act {a}</button>' for a in acts) + "</div>")
    return (f'<article class="page">{site.crumbs(site.link("all", "Categories"))}<h1>Category: {esc(c)}</h1>'
            f'<p class="meta">{len(lst)} page{"" if len(lst) == 1 else "s"}.</p>{chips}{site.listing(lst, letters=len(lst) > 40)}</article>')


def view_all(site: Site) -> str:
    groups: dict[str, list[str]] = {"By type": [], "By act": [], "By mod": [], "Other": []}
    mods, types = set(site.w["mods"].values()), set(TYPE.values())
    for c in sorted(site.cats):
        groups["By type" if c in types else "By act" if re.fullmatch(r"Act \d+", c) else "By mod" if c in mods else "Other"].append(c)
    groups["By act"].sort(key=lambda c: int(c[4:]))
    body = "".join(f'<h2>{g}</h2><div class="tiles">{"".join(f"<a class=tile href={site.href(cat_slug(c))}>{esc(c)}<span>{len(site.cats[c])}</span></a>" for c in cs)}</div>'
                   for g, cs in groups.items() if cs)
    return f'<article class="page">{site.crumbs()}<h1>All categories</h1>{body}</article>'


def progression_table(site: Site, start_only: bool) -> str:
    if start_only:
        a0 = site.acts[0] if site.acts else None
        return f'<h2>Act 0</h2>{act_contents(site, a0)}' if a0 else ""
    if not site.w["meta"].get("reference"):
        rows = []
        for a in site.acts:
            info = dict(a.get("ib", []))
            rows.append(f'<tr><td>{site.link(a["s"], a["t"])}</td><td>{info["Gate"]}</td><td>{info["Materials"]}</td></tr>')
        return ('<div class="tw"><table class="wt"><thead><tr><th>Act</th><th>Opens with</th><th>Materials</th>'
                f'</tr></thead><tbody>{"".join(rows)}</tbody></table></div>')
    rows = []
    for a in site.acts:
        get = lambda k: next((v for kk, v in a.get("ib") or [] if kk == k), "")
        n = sum(1 for q in site.pages if q.get("a") == a["a"] and q["k"] != "act")
        rows.append(f'<tr><td>{site.link(a["s"], a["t"])}</td><td>{site.fix_links(get("Gate"))}</td><td>{site.fix_links(get("Tech that opens"))}</td>'
                    f'<td>{site.fix_links(get("World that opens"))}</td><td class="num">{get("Level band")}</td><td class="num">{n}</td></tr>')
    return ('<p>The pack is played in eleven acts. Each ends with a boss whose core the next act\'s tech needs. Open an act to see every page placed in it.</p>'
            '<div class="tw"><table class="wt"><thead><tr><th>Act</th><th>Gate</th><th>Tech that opens</th><th>World that opens</th><th class="num">Levels</th>'
            f'<th class="num">Pages</th></tr></thead><tbody>{"".join(rows)}</tbody></table></div>')


def view_guide(site: Site, g: dict) -> str:
    h = [site.crumbs("Guides"), f'<h1>{esc(g["t"])}</h1><div class="body">']
    h.append(site.fix_links(g.get("html") or ""))
    for heading, body in site.extra.get(g["s"], []):
        h.append(f"<h2>{esc(heading)}</h2>{site.fix_links(body)}")
    if g["s"] == "guide-boss-ladder" and not site.w["meta"].get("reference"):
        bosses = sorted((p for p in site.pages if p.get("order")), key=lambda p: p["order"])
        rows = "".join(f'<tr><td>{site.act_link(p["a"])}</td><td>{site.link(p["s"], p["t"])}</td></tr>' for p in bosses)
        h.append('<h2>Reckoning Board</h2><div class="tw"><table class="wt"><thead><tr><th>Act</th><th>Boss</th>'
                 f'</tr></thead><tbody>{rows}</tbody></table></div>')
    if g.get("gen") in ("progression", "start"):
        h.append(progression_table(site, g["gen"] == "start"))
    if g.get("gen") == "elements":
        from chart import chart
        h.append(chart(site.w.get("elements") or [], site.href))
    h.append("</div>")
    same = [x for x in site.w["guides"] if (x.get("grp") or "") == (g.get("grp") or "")]
    h.append(f'<details class="navbox" open><summary>Guides</summary><div class="nb-row"><b>{"Ledger notes" if g.get("grp") else "Guides"}</b><div>'
             + "".join(site.link(x["s"], x["t"], "cur" if x["s"] == g["s"] else "") for x in same) + "</div></div></details>")
    return f'<article class="page">{"".join(h)}</article>'


def view_main(site: Site, n_recipes: int) -> str:
    m, cnt, w = site.w["meta"], site.count, site.w
    bosses = sorted((p for p in site.pages if p["k"] == "boss" and p.get("order")), key=lambda p: p["order"])
    quotes = [[display(q), p["s"], display(p["t"])] for p in site.pages if p.get("q") for q in p["q"]][:200]
    stats = "".join(f"<span><b>{v}</b>{k}</span>" for k, v in (("pages", len(site.pages)), ("recipes", n_recipes), ("bosses", cnt["boss"]),
                                                                ("skills", cnt["skill"]), ("perks", cnt["perk"])) if v)
    every = "item, block, mob, boss, brew, dish, skill and perk" if cnt["skill"] else "item, block, mob, boss, brew and dish"
    ladder = "".join(f'<a class="rung{" hm" if a["a"] >= 8 else ""}" href="{site.href(a["s"])}"><span class="no">{a["a"]}</span><span>{esc(w["acts"].get(str(a["a"])) or a["t"])}</span></a>'
                     for a in site.acts)
    tiles = "".join(f'<a class="tile" href="{site.href(cat_slug(TYPE[k]))}">{esc(TYPE[k])}<span>{cnt[k]}</span></a>' for k in BROWSE if cnt[k])
    guides = "".join(f'<a href="{site.href(g["s"])}">{esc(g["t"])}<small>{esc(g.get("blurb"))}</small></a>' for g in w["guides"] if not g.get("grp"))
    boss_rows = "".join(f'<tr><td><a class="il" href="{site.href(b["s"])}">{site.slot(b.get("sp"), b["t"], "boss")}<span>{esc(b["t"])}</span></a></td>'
                        f'<td class="num">{esc(b.get("a")) if b.get("a") is not None else ""}</td></tr>' for b in bosses)
    quote_box = (f'<section class="box"><h2>Overheard</h2><div class="in" id="overheard" data-q=\'{esc(json.dumps(quotes, ensure_ascii=False))}\'>'
                 f'<p class="quote">“{esc(quotes[0][0])}”</p><div>The {site.link(quotes[0][1], quotes[0][2])}</div></div></section>') if quotes else ""
    return f"""<section class="hero"><canvas id="sky"></canvas><div><h1>Starfall Wiki</h1><p>{esc(m.get("tagline"))}. Browse by {every}.</p>
<div class="stats">{stats}</div></div></section>
<div class="mp"><div class="col">
<section class="box"><h2>The ladder</h2><div class="in"><p><a href="advancements.html">Advancement map →</a></p><div class="ladder">{ladder}</div><p class="meta">Act 8, the Ender Dragon, starts Hardmode: the Second Starfall.</p></div></section>
<section class="box"><h2>Browse</h2><div class="in"><div class="tiles">{tiles}</div></div></section>
<section class="box"><h2>Bosses</h2><div class="in"><table class="wt list"><thead><tr><th>Boss</th><th class="num">Act</th></tr></thead><tbody>{boss_rows}</tbody></table></div></section>
</div><div class="col">
<section class="box"><h2>Exilecraft Field Guide</h2><div class="in">
<p>Find the right tool, follow the steps and see where to aim.</p>
<p><a href="field-guide.html"><strong>Browse All Sections →</strong></a></p>
<div class="fg-links"><a href="field-controls.html">Controls</a><a href="field-section-camp.html">First Tools</a>
<a href="field-section-kitchen.html">Cooking</a><a href="field-section-machines.html">Hand Machines</a>
<a href="field-section-rites.html">Rites</a></div></div></section>
<section class="box"><h2>Guides</h2><div class="in guides">{guides}</div></section>{quote_box}
<section class="box"><h2>Find an entry</h2><div class="in"><p>Search by name or item ID, or browse <a href="all.html">all categories</a>.</p></div></section>
</div></div>"""


def view_search() -> str:
    return ('<article class="page"><div class="crumbs"><a href="index.html">Starfall Wiki</a></div><h1>Search results</h1>'
            '<p class="meta" id="sr-meta">Searching…</p><div id="sr"></div><noscript><p>Search needs JavaScript; browse from <a href="all.html">All categories</a>.</p></noscript></article>')


def view_missing() -> str:
    return ('<article class="page"><div class="crumbs"><a href="index.html">Starfall Wiki</a></div><h1>No such page</h1>'
            '<p>It may have been renamed when the data changed. Closest matches:</p><div id="sr"></div></article>')


def describe(p: Page) -> str:
    return first_text(p.get("d") or "") or f'{p["t"]}: {ONE.get(p["k"], p["k"])} in the Exilecraft pack.'
