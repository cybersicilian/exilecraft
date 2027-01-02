"""Whole pages: the shared shell (header, rail, scripts) and one view per kind of page. Uses views.Site's pieces."""
from __future__ import annotations

import re
from dataclasses import dataclass
from typing import Callable

from views import BROWSE, ONE, TYPE, Page, Site, article_intro, cat_slug, drop_heading, esc, slugify

from catalogues import PAGE_SIZE, Catalogues
from recipe_chain import article_assets
from wiki_stations import StationMentions
from item_links import ItemLinks


@dataclass(frozen=True)
class Navigation:
    """Shared internal links for the rail and page text of this edition."""
    html: str
    stations: StationMentions
    items: ItemLinks

    def __contains__(self, href: str) -> bool:
        return f'href="{href}"' in self.html


def rail(site: Site) -> Navigation:
    """Prepare destinations once. The shell marks the current page."""
    def link(href: str, label: str) -> str:
        return f'<a href="{href}">{esc(label)}</a>'

    def group(label: str, links: list[str]) -> str:
        return f'<div class="rail-group"><h2>{label}</h2>{"".join(links)}</div>'

    play = group("Play", [
        link("guide-getting-started.html", "Getting Started"), link("field-guide.html", "Field Guide"),
        link("guide-progression.html", "Progression"), link("advancements.html", "Advancement Map"),
        link("index.html#guides-index", "All Guides"),
    ])
    catalogue = group("Reference", [
        link(site.href(cat_slug(TYPE[k])), site.category_label(TYPE[k]))
        for k in ("item", "material", "station", "boss", "mob", "npc", "biome", "skill")
        if site.count[k]
    ] + [link("multiblocks.html", "Multiblock Plans"), link("all.html", "All Categories")])
    tools = group("Tools", [link("recipe-chain.html", "Recipe Chains"), link("random.html", "Random Page")])
    return Navigation(play + catalogue + tools, StationMentions(site), site.references)


def shell(title: str, body: str, navigation: Navigation, here: str, rev: str, desc: str = "", main_cls: str = "") -> str:
    if main_cls not in ("directory", "chains"):
        body = navigation.items(navigation.stations(body, here), here)
    extra = (f'<link rel="stylesheet" href="{main_cls}.css?v={rev}"><script src="{main_cls}.js?v={rev}" defer></script>'
             if main_cls in ("field", "skills") else "")
    has_lists = main_cls == "directory" or 'class="lookup"' in body or ' data-uses="' in body
    catalogue = f'<script src="catalogue.js?v={rev}" defer></script>' if has_lists else ""
    if main_cls != "chains":
        # Search suggestions and filtered rows can introduce item links on
        # any page. Only the standalone graph needs the recipe index.
        extra += article_assets()
    cur = f'href="{here}"'
    rail_html = navigation.html.replace(cur + ">", cur + ' class="on" aria-current="page">', 1)
    meta = f'<meta name="description" content="{esc(desc[:180])}">' if desc else ""
    return f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>{esc(title)}</title>{meta}
<link rel="icon" type="image/x-icon" sizes="16x16 32x32 48x48" href="favicon.ico">
<link rel="icon" type="image/png" sizes="32x32" href="favicon.png">
<link rel="apple-touch-icon" sizes="180x180" href="apple-touch-icon.png">
<link rel="preconnect" href="https://fonts.googleapis.com"><link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Pixelify+Sans:wght@500;700&family=IBM+Plex+Sans:ital,wght@0,400;0,500;0,600;1,400&family=IBM+Plex+Mono:wght@400;500&display=swap">
<link rel="stylesheet" href="wiki.css?v={rev}"><script src="wiki.js?v={rev}" defer></script>{extra}{catalogue}
<script>try{{var t=localStorage.getItem("wiki-theme");if(t)document.documentElement.dataset.theme=t}}catch(e){{}}</script>
</head><body>
<a class="skip-link" href="#view">Skip to Content</a>
<header class="top"><div class="top-in">
<button class="menu-btn" id="menu-btn" aria-label="Wiki Navigation" aria-controls="rail" aria-expanded="false">☰</button>
<a class="brand" href="index.html" aria-label="Starfall Wiki Home"><canvas id="logo" width="16" height="16" aria-hidden="true"></canvas><b>Starfall Wiki<small>Exilecraft</small></b></a>
<form class="search" action="search.html" role="search">
<input id="q" name="q" type="search" placeholder="Search Starfall Wiki" autocomplete="off" aria-label="Search Starfall Wiki">
<button type="submit" aria-label="Search"><svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="10" cy="10" r="7"/><path d="M15 15l6 6"/></svg></button><div class="sugg" id="sugg" hidden></div></form>
<button class="theme-btn" id="theme-btn" type="button">Auto</button>
</div></header>
<div class="shell"><nav class="rail" id="rail" aria-label="Wiki">{rail_html}</nav>
<main id="view" tabindex="-1"{f' class="{main_cls}"' if main_cls else ""}>{body}</main></div>
</body></html>
"""


def first_text(h: str) -> str:
    return re.sub(r"\s+", " ", re.sub(r"<[^>]+>", "", h or "")).strip()


def view_page(site: Site, p: Page, art: Callable[[str], str | None], book: Catalogues | None = None) -> str:
    if p.get("inventory") and book:
        from inventory_pages import article
        return article(site, p, art, book.recipes)
    w = site.w
    crumbs = [site.link(cat_slug(TYPE.get(p["k"], p["k"])), site.category_label(TYPE.get(p["k"], p["k"])))]
    if p.get("m") and p["k"] != "mod" and (p["m"] in w["mods"] or p["m"] in site.mod_page):
        crumbs.append(site.mod_link(p["m"]))
    skill = p["k"] == "skill" and not w["meta"].get("reference")
    if skill:
        from player_skills import heading
        title = heading(site, p)
    else:
        title = f'<h1>{esc(p["t"])}</h1>'
    h = [site.crumbs(*crumbs), title, '<div class="body">']
    notice = ""
    if p.get("cut"):
        rb = (p.get("led") or {}).get("replaced_by")
        use = f"; use {site.item_link(rb) if re.match(r'^[a-z0-9_]+:', rb) else esc(rb)} instead" if rb else ""
        notice = f'<p class="cutnote">Removed from the pack{use}.</p>'
    from article_reference import namesakes, room_section, end_sections
    intro = notice + namesakes(site, p) + site.fix_links(p.get("d") or "")
    shortcuts = book.recipes.shortcuts(p) if book else ""
    if skill:
        h.extend((intro, shortcuts))
    else:
        h.extend((article_intro(site.infobox(p, art), intro + shortcuts), '<div class="article-sections">'))
    guides = site.guide_links.get(p["s"], [])
    if guides:
        links = " · ".join(site.link(key, site.by_slug[key]["t"]) for key in guides)
        h.append(f'<nav class="related wiki-banner" aria-label="Guides"><b>Guides</b><div>{links}</div></nav>')
    for hd, b in p.get("sec") or []:
        h.append(f"<h2>{esc(hd)}</h2>{site.fix_links(b)}")
    for hd, b in site.extra.get(p["s"], []):
        h.append(f"<h2>{esc(hd)}</h2>{site.fix_links(b)}")
    if p["k"] == "act":
        h.append(act_contents(site, p, book))
    if p["k"] == "mod" and p.get("m"):
        members = [q for q in site.pages if q.get("m") == p["m"] and q["k"] != "mod"]
        if book and len(members) > PAGE_SIZE:
            h.append(book.overview(p, members, site.w["mods"].get(p["m"], p["t"])))
        else:
            h.append(site.by_kind(members, lambda k: site.category_label(TYPE[k])))

        if p["m"] == "oritech":
            h.append('<h2>Image Credits</h2><p>Oritech uses models and textures by '
                     '<a href="https://github.com/Ycarx/artoftecharium">YCar, Gecko and the Techarium team</a> '
                     '(<a href="https://creativecommons.org/licenses/by-nc/4.0/">CC BY-NC 4.0</a>) '
                     'and textures by <a href="https://github.com/malcolmriley/unused-textures">malcolmriley</a> '
                     '(<a href="https://creativecommons.org/licenses/by/4.0/">CC BY 4.0</a>). '
                     'Icons show in-game assets cropped, recoloured or rendered at inventory size.</p>')

    def relations(key: str, heading: str, anchor: str = "") -> str:
        entries = [site.by_slug[s] for s in p.get(key) or [] if s in site.by_slug]
        if not entries:
            return ""
        attr = f' id="{anchor}"' if anchor else ""
        title = f"<h2{attr}>{heading}</h2>"
        if book and len(entries) > PAGE_SIZE:
            return f"{title}<p>{book.related(p, key, heading, entries)}</p>"
        return title + site.listing(entries)

    h.append(room_section(p))
    if p["k"] in ("biome", "boss"):
        h.append(relations("mobs", "Inhabitants"))
    h.append(relations("hab", "Found In", "found-in"))
    h.append(site.drops_table(p.get("dr"), drop_heading(p)))
    if p.get("fr"):
        from player_tables import table
        sources = []
        groups = {}
        for how, slug in p["fr"]:
            groups.setdefault(how, {})[slug] = site.by_slug.get(slug)
        for i, (how, members) in enumerate(groups.items()):
            if book and len(members) > PAGE_SIZE and all(members.values()):
                label = book.related(p, f"source-{i}", how, list(members.values()))
                sources.append((esc(how.title()), label, ""))
                continue
            for slug, source in members.items():
                if source:
                    name = site.link(slug, source["t"])
                    sprite = site.slot(source.get("sp"), source["t"], source["k"])
                    label = f'<span class="il">{sprite}{name}</span>'
                    drops = [d for d in source.get("dr", []) if site.info(d["id"])["s"] == p["s"]]
                    amounts = [f'{esc(d["n"])} · {d["p"]:.2%} × {esc(d["r"])}' for d in drops]
                else:
                    label, amounts = esc(slug), []
                sources.append((esc(how.title()), label, "<br>".join(amounts)))
        columns = ("Method", "Source", "Quantity · Chance per Roll × Rolls")
        if not any(row[2] for row in sources):
            sources = [row[:2] for row in sources]
            columns = columns[:2]
        h.append('<h2 id="obtained-from">Obtained From</h2>' + table(columns, sources))
    if book:
        h.append(book.recipes.render(p))
    else:
        h.append(site.recipe_table(p.get("rc"), "Crafting"))
        h.append(site.recipe_table(p.get("ru"), "Used In"))
    h.append(relations("usedby", "Used in Brews", "brews"))
    if p.get("path"):
        h.append(site.path_diagram(p["path"]))
    if p.get("var"):
        mat = p["k"] == "material"
        rows = "".join(
            f'<tr id="variant-{esc(i)}"><td><a class="il" href="#variant-{esc(i)}">'
            f'{site.slot(site.info(i)["sp"], t, "item")}<span>{esc(t)}</span></a></td><td><code>{esc(i)}</code></td>'
            f'<td class="num">{esc(a) if a is not None else ""}</td></tr>' for i, t, a in p["var"])
        what = f"{len(p['var'])} forms of {esc(p['t'])}, from every mod in the pack, share this page" if mat else f"{len(p['var'])} variants share this page"
        h.append(f'<h2 id="variants">{"Forms" if mat else "Variants"}</h2><p class="meta">{what}. The recipe and drop tables cover all of them.</p>'
                 f'<div class="tw"><table class="wt"><thead><tr><th>{"Form" if mat else "Variant"}</th><th>ID</th><th class="num">Act</th></tr></thead><tbody>{rows}</tbody></table></div>')
    if p.get("mem"):
        n = p.get("memn") or len(p["mem"])
        shown = f"; the first {len(p['mem'])} are shown" if n > len(p["mem"]) else ""
        rows = []
        for i in p["mem"]:
            entry = site.w.get("items", {}).get(i, {})
            if record := entry.get("record"):
                # These are model parts, names and block states from a
                # wildcard. Keep their IDs searchable without an item slot.
                label = f'<span class="registry-name">{esc(entry["t"])}</span><br><small class="sub">{esc(record)}</small>'
            else:
                label = site.item_link(i)
                if sample := entry.get("pictured"):
                    label += f'<br><small class="sub">Pictured · {esc(sample)}</small>'
            rows.append(f'<tr id="member-{esc(i)}"><td>{label}</td><td><code>{esc(i)}</code></td></tr>')
        h.append(f'<h2>Members</h2><p class="meta">{n:,} entr{"y" if n == 1 else "ies"} belong to this group{shown}.</p>')
        h.append(book.members(p, rows) if book else
                 f'<div class="tw"><table class="wt"><thead><tr><th>Member</th><th>ID</th></tr></thead><tbody>{"".join(rows)}</tbody></table></div>')
    h.append(end_sections(p))
    if not skill:
        h.append("</div>")
    h.append("</div>")
    h.append(site.navs_for(p))
    h.append(f'<div class="cats"><b>Categories:</b>{"".join(site.link(cat_slug(c), site.category_label(c)) for c in p.get("c") or [])}</div>')
    return f'<article class="page">{"".join(h)}</article>'


def act_contents(site: Site, p: Page, book: Catalogues | None = None) -> str:
    i = site.acts.index(p)
    prev = f'← {site.link(site.acts[i - 1]["s"], site.acts[i - 1]["t"])}' if i > 0 else ""
    nxt = f'{site.link(site.acts[i + 1]["s"], site.acts[i + 1]["t"])} →' if i < len(site.acts) - 1 else ""
    pages = [q for q in site.pages if q.get("a") == p["a"] and q["k"] not in ("act", "perk")]
    nav = f'<p class="meta">{prev}{" · " if prev and nxt else ""}{nxt}</p>'
    if book and len(pages) > PAGE_SIZE:
        return nav + book.overview(p, pages, f"Act {p['a']}")
    return nav + site.by_kind(pages, lambda k: f"{site.category_label(TYPE[k])} in This Act")


def view_category(site: Site, c: str, book: Catalogues | None = None) -> str:
    lst = site.cats.get(c) or []
    acts = sorted({p["a"] for p in lst if p.get("a") is not None})
    chips = ""
    if len(acts) > 1 and 12 < len(lst) <= PAGE_SIZE:
        chips = ('<div class="filters" id="actf" role="group" aria-label="Filter by act"><button class="chip on" data-a="">All Acts</button>'
                 + "".join(f'<button class="chip" data-a="{a}">Act {a}</button>' for a in acts) + "</div>")
    helpful = {"Backgrounds": "character", "Food": "cooking", "Town folk": "towns", "Bosses": "boss-ladder",
               "Acts": "progression", "Potions": "alchemy", "Alchemy ingredients": "alchemy",
               "Materials": "materials", "Crafting stations": "crafting", "Rooms": "shelter"}
    guide = site.by_slug.get("guide-" + helpful.get(c, ""))
    intro = f'<p>{site.link(guide["s"], guide["t"])} · {esc(guide.get("blurb"))}</p>' if guide else ""
    if group := site.w.get("catalogue_tags", {}).get(c):
        intro += f'<p>{site.tag_link(group)}</p>'
    heading = site.category_label(c)
    prefix = f'{site.crumbs(site.link("all", "Categories"))}<h1>{esc(heading)}</h1>{intro}'
    if book and len(lst) > PAGE_SIZE:
        return book.pages(cat_slug(c), heading, prefix, lst)
    return (f'<article class="page">{prefix}<p class="meta">{len(lst)} page{"" if len(lst) == 1 else "s"}.</p>'
            f'{chips}{site.listing(lst, letters=len(lst) > 40)}</article>')


def view_all(site: Site) -> str:
    groups: dict[str, list[str]] = {"By Type": [], "By Act": [], "By Mod": [], "Other": []}
    mods, types = set(site.w["mods"].values()), set(TYPE.values())
    for c in sorted(site.cats):
        groups["By Type" if c in types else "By Act" if re.fullmatch(r"Act \d+", c) else "By Mod" if c in mods else "Other"].append(c)
    groups["By Act"].sort(key=lambda c: int(c[4:]))
    body = "".join(f'<h2>{g}</h2><div class="tiles">{"".join(f"<a class=tile href={site.href(cat_slug(c))}>{esc(site.category_label(c))}<span>{len(site.cats[c])}</span></a>" for c in cs)}</div>'
                   for g, cs in groups.items() if cs)
    return f'<article class="page">{site.crumbs()}<h1>All Categories</h1>{body}</article>'


def progression_table(site: Site) -> str:
    if not site.w["meta"].get("reference"):
        from player_tables import table
        rows = []
        for a in site.acts:
            info = dict(a.get("ib", []))
            goal = esc(a.get("goal", ""))
            if a.get("map"):
                goal += " " + site.link(a["map"], f'Act {a["a"]} Map →')
            rows.append((site.page_link(a, a["t"]), info.get("Gate", ""), goal, info.get("Materials", "")))
        return table(("Act", "Opens With", "What to Do", "Materials"), rows)

    rows = []
    for a in site.acts:
        get = lambda k: next((v for kk, v in a.get("ib") or [] if kk == k), "")
        n = sum(1 for q in site.pages if q.get("a") == a["a"] and q["k"] != "act")
        rows.append(f'<tr><td>{site.page_link(a, a["t"])}</td><td>{site.fix_links(get("Gate"))}</td><td>{site.fix_links(get("Tech that opens"))}</td>'
                    f'<td>{site.fix_links(get("World that opens"))}</td><td class="num">{get("Level band")}</td><td class="num">{n}</td></tr>')
    return ('<p>The pack is played in eleven acts. Each ends with a boss whose core the next act\'s tech needs. Open an act to see every page placed in it.</p>'
            '<div class="tw"><table class="wt"><thead><tr><th>Act</th><th>Gate</th><th>Technology</th><th>World</th><th class="num">Levels</th>'
            f'<th class="num">Pages</th></tr></thead><tbody>{"".join(rows)}</tbody></table></div>')


def guide_sections(body: str) -> str:
    """Let a reader jump directly to longer reference tables within a guide."""
    headings = re.findall(r"<h2>([^<]+)</h2>", body)
    if not headings:
        return body
    for title in headings:
        body = body.replace(f"<h2>{title}</h2>", f'<h2 id="{slugify(title)}">{title}</h2>')
    if len(headings) >= 4 or body.count("<tr>") > 18:
        links = " · ".join(f'<a href="#{slugify(t)}">{t}</a>' for t in headings)
        nav = f'<nav class="related" aria-label="On This Page">{links}</nav>'
        return body.replace("<h2", nav + "<h2", 1)
    return body


def view_guide(site: Site, g: dict) -> str:
    reference = site.w["meta"].get("reference")
    h = [site.crumbs('<a href="index.html#guides-index">Guides</a>'), f'<h1>{esc(g["t"])}</h1><div class="body">']
    body = site.fix_links(g.get("html") or "")
    h.append(body if reference else guide_sections(body))
    for heading, body in site.extra.get(g["s"], []):
        h.append(f"<h2>{esc(heading)}</h2>{site.fix_links(body)}")
    if g["s"] == "guide-boss-ladder" and not reference:
        from player_tables import reckoning_board
        h.insert(2, '<p class="related"><a href="#board">All Encounters ↓</a></p>')
        h.append(reckoning_board(site))
    if g.get("gen") == "progression":
        h.append(progression_table(site))
    if g.get("gen") == "start" and site.acts:
        # The short guide links straight to the full directory.
        catalogue = site.act_link(0)
        if not reference and site.cats.get("Act 0"):
            catalogue = site.link(cat_slug("Act 0"), f"Act 0: {site.w['acts'].get('0', 'Landfall')}")
        h.append(f'<p class="related">Full Catalogue · {catalogue}</p>')
    if g.get("gen") == "elements":
        from chart import chart
        h.append(chart(site.w.get("elements") or [], site.href))
    h.append("</div>")
    if not reference:
        same = [x for x in site.w["guides"] if x.get("section") == g.get("section") and x != g]
        if same and g.get("gen") != "start":
            links = " · ".join(site.link(x["s"], x["t"]) for x in same)
            h.append(f'<nav class="related"><b>{esc(g.get("section", "Guides"))}</b> · {links}</nav>')
        return f'<article class="page">{"".join(h)}</article>'
    same = [x for x in site.w["guides"] if (x.get("grp") or "") == (g.get("grp") or "")]
    h.append(f'<details class="navbox" open><summary>Guides</summary><div class="nb-row"><b>{"Ledger Notes" if g.get("grp") else "Guides"}</b><div>'
             + "".join(site.link(x["s"], x["t"], "cur" if x["s"] == g["s"] else "") for x in same) + "</div></div></details>")
    return f'<article class="page">{"".join(h)}</article>'


def view_main(site: Site, _n_recipes: int) -> str:
    w = site.w
    acts = "".join(
        f'<li>{site.page_link(act, "Act " + str(act["a"]) + " · " + (w["acts"].get(str(act["a"])) or act["t"]))}</li>'
        for act in site.acts
    )
    categories = "".join(
        f'<li>{site.link(cat_slug(TYPE[k]), site.category_label(TYPE[k]))}</li>'
        for k in BROWSE if site.count[k]
    )
    sections: dict[str, list[str]] = {}
    for g in w["guides"]:
        sections.setdefault(g.get("section") or ("Progression Ledger" if g.get("grp") else "Guides"), []).append(
            f'<li>{site.link(g["s"], g["t"])}</li>')
    guides = "".join(f'<section><h3>{esc(name)}</h3><ul>{"".join(links)}</ul></section>'
                     for name, links in sections.items())
    return f"""<article class="page wiki-home">
<div class="hero"><canvas id="sky" aria-hidden="true"></canvas><div><h1>Starfall Wiki</h1>
<p>The Exilecraft player guide and reference.</p></div></div>
<nav class="home-start" aria-label="Start Playing">
<a href="guide-getting-started.html"><strong>Getting Started</strong><span>First tools, fire, and shelter</span></a>
<a href="field-guide.html"><strong>Field Guide</strong><span>Illustrated controls and workstations</span></a>
<a href="advancements.html"><strong>Advancement Map</strong><span>Ledger steps and their requirements</span></a>
</nav>
<div class="home-index">
<section><h2>Reference</h2><ul class="home-links">{categories}</ul>
<p><a href="multiblocks.html">Multiblock Plans</a> · <a href="recipe-chain.html">Recipe Chains</a> · <a href="all.html">All Categories</a></p></section>
<section><h2>Progression</h2><ul class="home-links">{acts}</ul><p><a href="guide-progression.html">Act Requirements</a> ·
<a href="guide-boss-ladder.html">Boss Progression</a></p></section>
</div>
<section id="guides-index"><h2>Guides</h2><div class="guide-index">{guides}</div></section>
</article>"""


def view_search() -> str:
    return ('<article class="page"><div class="crumbs"><a href="index.html">Starfall Wiki</a></div><h1>Search Results</h1>'
            '<p class="meta" id="sr-meta">Searching…</p><div id="sr"></div><noscript><p>For search, enable JavaScript. You can also browse <a href="all.html">All Categories</a>.</p></noscript></article>')


def view_missing() -> str:
    return ('<article class="page"><div class="crumbs"><a href="index.html">Starfall Wiki</a></div><h1>No Such Page</h1>'
            '<p>It may have been renamed when the data changed. Closest matches:</p><div id="sr"></div></article>')


def describe(p: Page) -> str:
    return first_text(p.get("d") or "") or f'{p["t"]}: {ONE.get(p["k"], p["k"])} in the Exilecraft pack.'
