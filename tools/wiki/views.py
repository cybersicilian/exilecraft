"""The wiki's pages as static HTML: one file per page, javadoc-style, rendered from build.py's data.

A Python port of the old single-page app's views. Every page links only what it shows: its own icons (lazy
<img> files from icons.py), the shared wiki.css and wiki.js. Links are relative (<slug>.html), so the site works
from any subpath. Lists that people scan are tables (icon, name, type, act, mod), not cards.
"""
from __future__ import annotations

import html
import json
import random
import re
from collections import defaultdict
from typing import Any, Callable

import wiki_symbols
import recipe_chain

Page = dict[str, Any]

TYPE = {"item": "Items", "block": "Blocks", "mob": "Mobs", "boss": "Bosses", "biome": "Biomes", "npc": "Town folk", "potion": "Potions",
        "food": "Food", "skill": "Skills", "perk": "Perks", "feat": "Feats", "background": "Backgrounds", "material": "Materials",
        "species": "Flora and fauna", "ingredient": "Alchemy ingredients", "station": "Crafting stations", "vehicle": "Vehicles",
        "room": "Rooms", "act": "Acts", "mod": "Mods", "chest": "Loot chests", "set": "Sets", "structure": "Structures", "mechanic": "Mechanics"}
ONE = {"item": "Item", "block": "Block", "mob": "Mob", "boss": "Boss", "biome": "Place", "npc": "Town folk", "potion": "Brew", "food": "Food",
       "skill": "Skill", "perk": "Perk", "feat": "Feat", "background": "Background", "material": "Material", "species": "Species",
       "ingredient": "Ingredient", "station": "Station", "vehicle": "Vehicle", "room": "Room", "act": "Act", "mod": "Mod",
       "chest": "Loot chest", "guide": "Guide", "set": "Set", "structure": "Structure", "mechanic": "Mechanic"}
BROWSE = ["item", "block", "material", "mob", "boss", "biome", "npc", "potion", "ingredient", "food", "species", "skill", "perk", "feat",
          "background", "station", "vehicle", "room", "set", "structure", "mechanic", "chest", "mod"]
RESERVED = {"recipe-chain", "index", "all", "search", "random", "404"}


def esc(s: Any) -> str:
    return html.escape("" if s is None else str(s), quote=True)


def slugify(s: str) -> str:
    return re.sub(r"^-|-$", "", re.sub(r"[^a-z0-9]+", "-", str(s).lower()))


def cat_slug(c: str) -> str:
    return "cat-" + slugify(c)


def cap(s: Any) -> str:
    s = "" if s is None else str(s)
    return s[:1].upper() + s[1:]


def tag_name(tag: str) -> str:
    p = tag.split(":")[-1].split("/")
    return (" ".join(p[1:]) + " " + p[0] if len(p) > 1 else p[0]).replace("_", " ")


def order_key(p: Page) -> tuple[str, str]:
    return p["t"].casefold().removeprefix("the "), p["s"]


def initial(p: Page) -> str:
    letter = order_key(p)[0][:1]
    return letter.upper() if "a" <= letter <= "z" else "other"


class Site:
    """Indexes over build.py's export, and every view. icon(spec) gives an icon file name or None."""

    def __init__(self, w: dict, icon: Callable[[dict | None], str | None], extra: dict[str, list[tuple[str, str]]] | None = None):
        self.w, self.icon = w, icon
        self.pages: list[Page] = w["pages"]
        self.by_slug: dict[str, Page] = {}
        self.by_id: dict[str, Page] = {}
        self.by_title: dict[str, Page] = {}
        self.cats: dict[str, list[Page]] = defaultdict(list)
        for p in self.pages:
            self.by_slug[p["s"]] = p
            if p.get("id"):
                self.by_id[p["id"]] = p
            self.by_title[p["t"].lower()] = p
            for c in p.get("c") or []:
                self.cats[c].append(p)
        self.guide_links: dict[str, list[str]] = defaultdict(list)
        for g in w["guides"]:
            self.by_slug[g["s"]] = g
        self.acts = sorted((p for p in self.pages if p["k"] == "act"), key=lambda p: p["a"])
        self.act_by_no = {p["a"]: p for p in self.acts}
        self.mod_page = {p["m"]: p for p in self.pages if p["k"] == "mod" and p.get("m")}
        self.count = defaultdict(int)
        for p in self.pages:
            self.count[p["k"]] += 1
        self.chart_slug = next((g["s"] for g in w["guides"] if g.get("gen") == "elements"), None)  # the Chemist's Chart
        self.extra = extra or {}  # slug -> [(heading, html)] sections added by the site builder (the matrix)

    # ------------------------------------------------ links and slots
    def category_label(self, name: str) -> str:
        # Keep the old category slug so existing bookmarks and game links still work.
        if name == "Backgrounds" and not self.w["meta"].get("reference"):
            return "Classes"
        return {"Town folk": "Townsfolk", "Loot chests": "Loot Chests", "Flora and fauna": "Flora and Fauna",
                "Crafting stations": "Crafting Stations", "Alchemy ingredients": "Alchemy Ingredients"}.get(name, name)

    def kind(self, p: Page) -> str:
        if p["k"] == "background" and not self.w["meta"].get("reference"):
            return "Class"
        return "Resident" if p["k"] == "npc" else ONE.get(p["k"], p["k"])

    def href(self, slug: str) -> str:
        return f"{slug}.html"

    def link(self, slug: str, text: str, cls: str = "") -> str:
        return f'<a href="{self.href(slug)}"{f" class={chr(34)}{cls}{chr(34)}" if cls else ""}>{esc(text)}</a>'

    def fix_links(self, h: str) -> str:
        """Prebuilt HTML from build.py links as href='#slug' and leaves <span class='il' data-i=...> placeholders."""
        h = wiki_symbols.resolve(h or "", self.icon)

        def a(m: re.Match) -> str:
            s = m.group(2)
            return f"href={m.group(1)}{self.href(s)}{m.group(1)}" if s in self.by_slug or s.startswith(("cat-", "adv-")) or s == "advancements" else m.group(0)
        h = re.sub(r"href=(['\"])#([^'\"]+)\1", a, h or "")

        def il(m: re.Match) -> str:
            rid, n = m.group(1), m.group(3)
            return self.tag_link(rid[1:], n) if rid.startswith("#") else self.item_link(rid, n)
        return re.sub(r"<span class=['\"]il['\"] data-i=['\"]([^'\"]+)['\"](?: data-n=(['\"])([^'\"]*)\2)?>\s*</span>", il, h)

    def glyph(self, title: str, k: str | None) -> str:
        words = re.sub(r"^the ", "", str(title or "?"), flags=re.I).split()[:2]
        return f'<span class="glyph k-{esc(k or "item")}">{esc("".join(w[:1] for w in words).upper())}</span>'

    def slot(self, sp: dict | None, title: str, k: str | None, n: Any = None, cls: str = "") -> str:
        f = self.icon(sp)
        inner = f'<img src="icons/{f}" alt="" loading="lazy" decoding="async">' if f else self.glyph(title, k)
        cnt = f'<span class="n">{esc(n)}</span>' if n not in (None, "", 1, "1") else ""
        return f'<span class="slot{(" " + cls) if cls else ""}">{inner}{cnt}</span>'

    def info(self, rid: str) -> dict:
        p = self.by_id.get(rid)
        it = self.w["items"].get(rid) or {}
        return {"t": p["t"] if p else (it.get("t") or rid.split(":")[-1].replace("_", " ")), "s": p["s"] if p else (it.get("s") or self.w.get("ids", {}).get(rid)),
                "sp": p.get("sp") if p else it.get("sp"), "k": p["k"] if p else "item"}

    def item_link(self, rid: str, n: Any = None) -> str:
        if rid.startswith("#"):
            return self.tag_link(rid[1:], n)
        i = self.info(rid)
        name = self.link(i["s"], i["t"]) if i["s"] in self.by_slug else f"<span>{esc(i['t'])}</span>"
        cnt = f' <span class="c">×{esc(n)}</span>' if n not in (None, "", 1, "1") else ""
        return f'<span class="il">{self.slot(i["sp"], i["t"], i["k"])}{name}{cnt}</span>'

    def cycle(self, mem: list[str]) -> str:
        """data-cyc for slots that cycle through a tag's members: [icon file, name] pairs, first dozen."""
        if len(mem) < 2:
            return ""
        pairs = [[self.icon(i["sp"]) or "", i["t"]] for i in map(self.info, mem[:12])]
        return f" data-cyc='{esc(json.dumps(pairs, ensure_ascii=False, separators=(',', ':')))}'"

    def tag_link(self, tag: str, n: Any = None, opts: list[str] | None = None) -> str:
        mem = opts or self.w["tags"].get(tag) or []
        first = self.info(mem[0]) if mem else None
        if tag:
            label = f'<span title="Any item tagged {esc(tag)}">Any {esc(tag_name(tag))}</span>'
        elif first:
            label = self.link(first["s"], first["t"]) if first["s"] in self.by_slug else esc(first["t"])
        else:
            label = ""
        cnt = f' <span class="c">×{esc(n)}</span>' if n not in (None, "", 1, "1") else ""
        return f'<span class="il"{self.cycle(mem)}>{self.slot(first and first["sp"], first["t"] if first else tag, "item")}{label}{cnt}</span>'

    def slot_for(self, s: dict) -> str:
        if s.get("fl"):
            name = self.w["fluids"].get(s["fl"], s["fl"])
            amt = f' <span class="c">{esc(s["n"])} mB</span>' if s.get("n") else ""
            return f'<span class="il">{self.slot(self.w.get("fluid_icons", {}).get(s["fl"]), name, "potion")}<span>{esc(name)}</span>{amt}</span>'
        if s.get("tag"):
            return self.tag_link(s["tag"], s.get("n"), s.get("o"))
        if len(s.get("o") or []) > 1:
            return self.tag_link("", s.get("n"), s["o"])
        return self.item_link(s["o"][0], s.get("n")) if s.get("o") else "?"

    def station_link(self, name: str) -> str:
        name = name.strip("\x05\x06")  # older snapshots stored unresolved item tokens
        if re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", name):
            info = self.info(name)
            return self.link(info["s"], info["t"]) if info["s"] in self.by_slug else esc(info["t"])
        if "_" in name:
            name = name.replace("_", " ").title()
        p = self.by_title.get(str(name).lower()) or self.by_title.get(re.sub(r"^(Oritech|Create|Core) ", "", str(name)).lower())
        return self.link(p["s"], name) if p else esc(name)

    def ui_slot(self, s: dict | None, big: bool = False) -> str:
        cls = "big" if big else ""
        if not s:
            return f'<span class="slot {cls}"></span>'
        if s.get("fl"):
            n = self.w["fluids"].get(s["fl"], s["fl"])
            sp = self.w.get("fluid_icons", {}).get(s["fl"])
            hint = n + (" · " + str(s["n"]) + " mB" if s.get("n") else "")
            return f'<span class="gs" title="{esc(hint)}">{self.slot(sp, n, "potion", None, cls)}</span>'
        mem = s.get("o") or []
        inf = self.info(mem[0]) if mem else {"t": s.get("tag") or "?", "k": "item", "sp": None, "s": None}
        label = f"Any {tag_name(s['tag'])}" if s.get("tag") else inf["t"]
        inner = self.slot(inf["sp"], inf["t"], inf["k"], s.get("n"), cls)
        if inf["s"] in self.by_slug and len(mem) == 1:
            return f'<a class="gs" href="{self.href(inf["s"])}" title="{esc(label)}">{inner}</a>'
        return f'<span class="gs il" title="{esc(label)}"{self.cycle(mem)}>{inner}</span>'

    # ------------------------------------------------ pieces
    def craft_ui(self, r: dict) -> str:
        outs = "".join(self.ui_slot(o, True) for o in r["out"])
        arrow = '<span class="arrow" aria-hidden="true"></span>'
        if r.get("g"):
            g = r["g"]
            h, w = len(g), max(len(row) for row in g)
            table = re.search("crafting grid", r.get("st") or "", re.I)
            w2, h2 = (max(3, w), max(3, h)) if table else (w, h)
            cells = "".join(self.ui_slot(g[y][x] if y < h and x < len(g[y]) else None) for y in range(h2) for x in range(w2))
            return f'<div class="cui"><div class="cgrid" style="grid-template-columns:repeat({w2}, 36px)">{cells}</div>{arrow}<div class="couts">{outs}</div></div>'
        ins = "".join(self.ui_slot(s) for s in r["in"])
        shapeless = '<div class="sub">Shapeless: any arrangement</div>' if "crafting_shapeless" in (r.get("ty") or "") else ""
        return f'<div class="cui"><div class="cins">{ins}</div>{arrow}<div class="couts">{outs}</div></div>{shapeless}'

    def recipe_table(self, ids: list[int] | None, title: str, anchors: dict[int, str] | None = None,
                     owner: str = "") -> str:
        if not ids:
            return ""
        rows = []
        for i in ids:
            anchor = f' id="{anchors[i]}"' if anchors else ""
            r = self.w["recipes"][i]
            outs = "<br>".join(self.slot_for(o) for o in r["out"])
            outputs = recipe_chain.results(r)
            target = next((key for key in outputs if recipe_chain.for_article(self, key, owner)), None)
            if r.get("id"):
                outs += f'<div>{recipe_chain.link(r, target if len(outputs) > 1 else None)}</div>'
            names = "".join(self.slot_for(s) for s in r["in"])
            t = r.get("time")
            time = f'<div class="sub">{esc(t)}{"" if str(t).endswith("s") else " ticks"}</div>' if t else ""
            rows.append(f'<tr{anchor}><td>{outs}</td><td>{self.craft_ui(r)}<details class="rg"><summary>Ingredients</summary><div class="ings">{names}</div></details></td>'
                        f'<td class="st">{self.station_link(r.get("st") or "")}{time}</td></tr>')
        heading = f"<h2>{esc(title)}</h2>" if title else ""
        return (f'{heading}<div class="tw"><table class="wt recipes"><thead><tr><th>Result</th><th>Recipe</th><th>Station</th></tr></thead>'
                f'<tbody>{"".join(rows)}</tbody></table></div>')

    def drops_table(self, dr: list | None, title: str = "Drops") -> str:
        if not dr:
            return ""
        rows = "".join(
            f'<tr><td>{self.item_link(d["id"])}</td><td class="num">{esc(d["n"])}</td><td><div class="chance"><div class="bar"><i style="width:{min(100, d["p"] * 100):.1f}%"></i></div>'
            f'<span class="num">{d["p"] * 100:.{1 if d["p"] < .1 else 0}f}%</span></div></td><td class="num">{esc(d["r"])}</td></tr>' for d in dr)
        return (f'<h2>{esc(title)}</h2><div class="tw"><table class="wt"><thead><tr><th>Item</th><th>Quantity</th><th>Chance per Roll</th><th>Rolls</th></tr></thead>'
                f'<tbody>{rows}</tbody></table></div>')

    def act_link(self, a: Any) -> str:
        p = self.act_by_no.get(a)
        return self.link(p["s"], f"Act {a}: {self.w['acts'].get(str(a), '')}") if p else f"Act {esc(a)}"

    def mod_link(self, m: str) -> str:
        p = self.mod_page.get(m)
        return self.link(p["s"], p["t"]) if p else esc(self.w["mods"].get(m, m.replace("_", " ").title()))

    def infobox(self, p: Page, art: Callable[[str], str | None]) -> str:
        rows: list[str] = []

        def grp(t: str) -> None:
            rows.append(f'<tr><td colspan="2" class="grp">{esc(t)}</td></tr>')

        def row(k: str, v: Any) -> None:
            if v not in (None, ""):
                rows.append(f"<tr><th>{esc(k)}</th><td>{v}</td></tr>")
        img = ""
        if p.get("art") and art(p["art"]["src"]):
            img = f'<figure><img alt="{esc(p["t"])} concept art" src="{art(p["art"]["src"])}" loading="lazy"><figcaption>{esc(p["art"].get("cap"))}</figcaption></figure>'
            if p.get("sp"):
                img += f'<div class="ib-icon">{self.slot(p["sp"], p["t"], p["k"])}</div>'
        else:
            img = self.slot(p.get("sp"), p["t"], p["k"])
        grp("Details")
        row("Type", esc(self.sub(p)))
        if p.get("m") and p["k"] != "mod" and (p["m"] in self.w["mods"] or p["m"] in self.mod_page):
            row("Mod", self.mod_link(p["m"]))
        if p.get("a") is not None and p["k"] != "act":
            row("Act", self.act_link(p["a"]))
        led = p.get("led") or {}
        if led.get("gate"):
            label = "Where to Look" if p["k"] == "structure" and not self.w["meta"].get("reference") else "Gate"
            row(label, esc(led["gate"]))
        if p.get("min"):
            row("Mineral", esc(p["min"]))
        if p.get("fm"):
            row("Formula", esc(p["fm"]))
        if p.get("mk") and self.w.get("elements"):
            from chart import makeup_chips  # chart.py imports this module
            row("Elements", makeup_chips(p["mk"], self.w["elements"], self.chart_slug, self.href))
        for k, v in p.get("ib") or []:
            if not (k == "Act" and p.get("a") is not None) and not (k == "Mineral" and p.get("min")):
                row(k, self.fix_links(v))
        if p.get("food"):
            f = p["food"]
            grp("Nutrition")
            row("Calories", f'<b>{esc(f.get("calories"))}</b> kcal')
            row("Carbs · protein · fat", f'{esc(f.get("carbs"))} · {esc(f.get("protein"))} · {esc(f.get("fat"))}')
            row("Vitamins", esc(f.get("vitamins")))
            row("Tier", esc(cap(f.get("tier")).replace("_", " ")))
            row("Group", esc(cap(f.get("group")).replace("_", " ")))
        if p.get("ore"):
            o = p["ore"]
            grp("Where to Mine")
            row("Height", f'Y {esc(o.get("min_y"))} to {esc(o.get("max_y"))}')
            row("Vein Size", esc(o.get("size")))
            row("Veins per Chunk", esc(o.get("count")))
        if p.get("biome"):
            b = p["biome"]
            grp("Climate")
            if b.get("temp") is not None:
                row("Temperature", esc(b["temp"]))
            if b.get("rain") is not None:
                row("Downfall", esc(b["rain"]))
            sw = "".join(f'<span class="sw" title="{k}" style="background:#{int(b[k]):06x}"></span>'
                         for k in ("sky", "fog", "water", "grass", "foliage") if b.get(k) is not None)
            if sw:
                row("Colours", f'<span class="swatches">{sw}</span>')
        if p.get("mxp"):
            grp("Exile Core")
            for k, v in p["mxp"].items():
                row(cap(k) + " XP", esc(v))
        if led.get("station") or (led and self.w["meta"].get("reference")):
            grp("Progression" if not self.w["meta"].get("reference") else "Progression ledger")
            lab = {"change": "Change", "mechanism": "How", "station": "Made At", "skill": "Skill", "level": "Skill level",
                   "replaced_by": "Replaced by", "notes": "Notes", "family": "Ledger family"}
            for k, label in lab.items():
                if not led.get(k):
                    continue
                v = self.station_link(led[k]) if k == "station" else esc(led[k])
                if k == "replaced_by" and re.fullmatch(r"[a-z0-9_]+:[a-z0-9_/]+", led[k]):
                    v = self.item_link(led[k])
                if k == "skill" and (sp := self.by_title.get(led[k].lower())):
                    v = self.link(sp["s"], sp["t"])
                row(label, v)
        rid = f'<div class="id">{esc(p["id"])}</div>' if p.get("id") else ""
        return f'<aside class="ib"><div class="ib-h">{esc(p["t"])}</div><div class="ib-img">{img}</div><table>{"".join(rows)}</table>{rid}</aside>'

    def sub(self, p: Page) -> str:
        return " · ".join(x for x in (self.kind(p), p.get("sub") if p.get("sub") and p["k"] != "item" else None) if x)

    def list_labels(self, p: Page) -> tuple[str, str, str]:
        mod = self.w["mods"].get(p.get("m"), "") if p.get("m") else ""
        return p["t"], self.sub(p), mod

    def listing(self, pages: list[Page], letters: bool = False, cols: tuple[str, ...] = ("type", "act", "mod")) -> str:
        """A scannable table of pages: icon and name, then type, act and mod. data-a lets wiki.js filter by act."""
        pages = sorted(pages, key=order_key)
        head = "".join(f'<th{" class=num" if c == "act" else ""}>{c.capitalize()}</th>' for c in cols)
        out, seen = [], set()
        for p in pages:
            if letters and (first := initial(p)) not in seen:
                label = "#" if first == "other" else first
                out.append(f'<tr class="letter" id="letter-{first}"><td colspan="{1 + len(cols)}">{label}</td></tr>')
                seen.add(first)
            _, kind, mod = self.list_labels(p)
            cells = {"type": esc(kind), "act": esc(p.get("a")), "mod": esc(mod)}
            a = f' data-a="{esc(p["a"])}"' if p.get("a") is not None else ""
            tds = "".join(f'<td{" class=num" if c == "act" else ""}>{cells[c]}</td>' for c in cols)
            out.append(f'<tr{a}><td><a class="il" href="{self.href(p["s"])}">{self.slot(p.get("sp"), p["t"], p["k"])}<span>{esc(p["t"])}</span></a></td>{tds}</tr>')
        return f'<div class="tw"><table class="wt list"><thead><tr><th>Page</th>{head}</tr></thead><tbody>{"".join(out)}</tbody></table></div>'

    def navbox(self, key: str, cur: str) -> str:
        n = self.w["navs"].get(key)
        if not n or not n.get("g"):
            return ""
        if not self.w["meta"].get("reference") and sum(len(items) for _, items in n["g"]) > 24:
            # The breadcrumb and category links carry the full list. Keep just the neighbours here.
            for lab, items in n["g"]:
                for i, (slug, _) in enumerate(items):
                    if slug != cur:
                        continue
                    links = []
                    if i:
                        prev, title = items[i - 1]
                        links.append(self.link(prev, "← " + title))
                    if i + 1 < len(items):
                        nxt, title = items[i + 1]
                        links.append(self.link(nxt, title + " →"))
                    if not links:
                        return ""
                    return f'<nav class="related"><b>{esc(self.category_label(n["t"]))}</b> · {" · ".join(links)}</nav>'
            return ""
        rows = "".join(
            f'<div class="nb-row"><b>{esc(lab)}</b><div>{"".join(self.link(s, t, "cur" if s == cur else "") for s, t in items)}</div></div>'
            for lab, items in n["g"] if items)
        return f'<details class="navbox" open><summary>{esc(n["t"])}</summary>{rows}</details>'

    def navs_for(self, p: Page) -> str:
        keys: list[str] = []
        k = p["k"]
        if p.get("nav"):
            keys.append(p["nav"])
        keys += {"skill": [p["s"], "skills"], "boss": ["bosses"], "npc": ["npcs"], "biome": ["biomes"], "material": ["materials"],
                 "food": ["food"], "species": ["species"], "feat": ["feats"], "background": ["feats"]}.get(k, [])
        if k == "perk" and p.get("skill"):
            keys += [p["skill"], "skills"]
        if p.get("m") and ("mod-" + p["m"]) in self.w["navs"] and k in ("item", "block", "mob", "boss"):
            keys.append("mod-" + p["m"])
        return "".join(self.navbox(x, p["s"]) for x in dict.fromkeys(keys))

    def crumbs(self, *parts: str) -> str:
        return f'<div class="crumbs"><a href="index.html">Starfall Wiki</a>{"".join(" › " + x for x in parts)}</div>'

    def path_diagram(self, legs: list) -> str:
        x = y = z = 0
        pts = [(0, 0)]
        for leg in legs:  # [east, north] or [east, north, up] (#1219: reagents move the brew up or down)
            x, y, z = x + leg[0], y + leg[1], z + (leg[2] if len(leg) > 2 else 0)
            if leg[0] or leg[1]:
                pts.append((x, y))
        xs, ys = [p[0] for p in pts], [p[1] for p in pts]
        minx, maxx, miny, maxy = min(xs + [0]) - 1, max(xs + [0]) + 1, min(ys + [0]) - 1, max(ys + [0]) + 1
        w, h = maxx - minx, maxy - miny
        sc = 160 / max(w, h)

        def P(a: float, b: float) -> tuple[str, str]:
            return f"{(a - minx) * sc + 10:.1f}", f"{(maxy - b) * sc + 10:.1f}"
        s, e = P(0, 0), P(*pts[-1])
        depth = f' Fully ground it {"lifts" if z > 0 else "sinks"} the brew {abs(z):g} units.' if z else ""
        return (f'<h2>Path on the cauldron map</h2><p>Each ingredient moves the brew across the cauldron map. Its legs, east and north in map units:{depth}</p>'
                f'<svg class="path" viewBox="0 0 {w * sc + 20:.1f} {h * sc + 20:.1f}"><polyline points="{" ".join(",".join(P(*q)) for q in pts)}" '
                f'fill="none" stroke="var(--res)" stroke-width="3" stroke-linejoin="round" stroke-linecap="round"/>'
                f'<circle cx="{s[0]}" cy="{s[1]}" r="5" fill="var(--brass)"/><circle cx="{e[0]}" cy="{e[1]}" r="5" fill="var(--copper)"/></svg>')

    def by_kind(self, pages: list[Page], heading: Callable[[str], str]) -> str:
        groups: dict[str, list[Page]] = defaultdict(list)
        for q in pages:
            groups[q["k"]].append(q)
        return "".join(f"<h2>{esc(heading(k))}</h2>{self.listing(groups[k], cols=('type', 'act', 'mod'))}" for k in BROWSE if groups.get(k))
