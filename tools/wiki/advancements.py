"""The Ledger's own advancement trees as static, interlinked wiki pages.

Tree position follows display parents. Only earned criteria are prerequisites.
Read the shipped data, including the game's checklist translations, so neither
the authoring tools nor a second copy of the progression rules are needed.
"""
from __future__ import annotations

from collections import defaultdict
from hashlib import sha256
from functools import cached_property
import base64
import re
import json
from pathlib import Path

from views import Site, esc
from power_terms import prose
from step_recipes import StepRecipes
from wiki_stations import StationMentions
from player_text import gameplay_text


ROLES = {"main": ("◆", "Main path"), "choice": ("⑂", "Route option"), "side": ("□", "Side quest")}


def mark(role):
    symbol, text = ROLES[role]
    return f'<span class="adv-key {role}"><i aria-hidden="true">{symbol}</i>{text}</span>'


def read(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def slug(rid: str) -> str:
    # Resource IDs stay stable through display-name changes and translations.
    return "adv-" + rid.replace(":", "-").replace("/", "-")


class Atlas:
    def __init__(self, site: Site, mods: Path = Path(__file__).resolve().parents[2] / "mods"):
        self.site = site
        self.out = None
        self.reference = site.w["meta"].get("reference")
        self.nodes = {}
        self.pending = set()
        self.tabs = {}
        self.roles = {}
        self.roots = {}
        self.walkthroughs: dict[str, str] = {}
        self.lang = {}
        self.branches = defaultdict(list)
        self.next = defaultdict(list)
        index = mods / "exile-core/src/main/resources/assets/exile_core/progress/tabs.json"
        self.assets = index.parents[1]
        self.recipes = StepRecipes(site, read(index.with_name("recipes.json")))
        for row in read(index):
            root = row["root"]
            self.roles.update(dict.fromkeys(row.get("main", []), "main"))
            self.roles.update(dict.fromkeys(row.get("choices", []), "choice"))
            ns, path = root.split(":")
            resources = mods / ns.replace("_", "-") / "src/main/resources"
            if ns not in self.lang:
                self.lang[ns] = read(resources / "assets" / ns / "lang/en_us.json")
            data = resources / "data" / ns
            tab = read(data / "exile/tabs" / (path.split("/")[0] + ".json"))
            if tab["root"] != root:
                raise ValueError(f"Mismatched Ledger root {root}")
            self.tabs[root] = tab
            for rid in [root, *tab["nodes"]]:
                if rid in self.nodes:
                    raise ValueError(f"Duplicate advancement {rid}")
                node = read(data / "advancement" / (rid.split(":")[1] + ".json"))
                # The pack pins upstream Oritech. Fork recipes are conditional too,
                # so an item in the design ledger need not be in the shipped game.
                # Reference builds retain the full design tree.
                if not self.reference and any(
                    c["type"] == "neoforge:item_exists"
                    and ((c["item"].startswith("exile_core:route_") and c["item"].endswith("_pending"))
                         or (c["item"].startswith("oritech:") and (mods.parent / "pack/mods/oritech.pw.toml").is_file()
                             and c["item"] in {"oritech:laser_mirror", "oritech:laser_receiver"}))
                    for c in node.get("neoforge:conditions", [])
                ):
                    self.pending.add(rid)
                    continue
                self.roots[rid] = root
                self.nodes[rid] = node
                if rid != root:
                    self.branches[node["parent"]].append(rid)
                for criterion in node["criteria"].values():
                    for dep in criterion.get("conditions", {}).get("advancements", []):
                        if rid not in self.next[dep]:
                            self.next[dep].append(rid)

        for rid in self.nodes:
            self.site.references.bind(slug(rid), self.related_ids(rid))
        for rid in self.pending:
            self.next.pop(rid, None)
        for root, tab in self.tabs.items():
            if self.pending:
                tab["nodes"] = [rid for rid in tab["nodes"] if rid not in self.pending]
            reached, pending = set(), [root]
            while pending:
                rid = pending.pop()
                if rid in reached:
                    raise ValueError(f"Cycle in {root}")
                reached.add(rid)
                pending.extend(self.branches[rid])
            if reached != {root, *tab["nodes"]}:
                raise ValueError(f"Disconnected tree in {root}")
        for dep in self.next:
            if dep.split(":")[0] in self.lang and dep not in self.nodes:
                raise ValueError(f"Unknown prerequisite {dep}")

    def text(self, rid, field="title"):
        key = self.nodes[rid]["display"][field]["translate"]
        return self.lang[rid.split(":")[0]][key]

    def about(self, rid):
        text = self.text(rid, "description")
        if self.reference:
            return text
        # Discovery mode hides numeric skill gates, even on route mirrors.
        # Keep the practical instructions after the gate.
        text = re.sub(r"Below ([A-Z][a-z]+) level \d+ the craft can fail\.", r"Low \1 can cause the craft to fail.", text)
        return gameplay_text(re.sub(r"^Reach (?:[A-Z][a-z]+ )+(?:level )?[0-9]+\. ", "", text))

    def icon(self, rid):
        node = self.nodes[rid]
        item = node["display"]["icon"]["id"]
        specs = self.site.w.get("adv_icons", {})
        # Try the actual rendered file, not just a model that may have failed
        # to draw. Older snapshots have only the ordinary item/page index.
        for spec in (specs.get(item), self.site.info(item)["sp"]):
            if spec and self.site.icon(spec):
                return spec
        for criterion in node["criteria"].values():
            for alt in criterion.get("conditions", {}).get("match", "").split("|"):
                spec = self.site.info(alt)["sp"]
                if spec and self.site.icon(spec):
                    return spec
        return specs.get(self.roots[rid])

    def group(self, root):
        act = self.tabs[root].get("act")
        return f"Act {act}" if act is not None else "Trade"

    def link(self, rid, context=None):
        title = self.text(rid)
        if context and self.roots[rid] != context and rid != self.roots[rid]:
            title = f"{self.text(self.roots[rid])} · {title}"
        return self.site.link(slug(rid), title)

    def notes(self, notes):
        """One small lookup per tree. External data also works in offline copies.

        Store plain strings and exact destinations. Text is never parsed as
        markup by the browser. Multiple views of the same tree reuse the file.
        """
        if not notes or self.out is None:
            return ""
        data = json.dumps(notes, ensure_ascii=False, separators=(",", ":"))
        name = "adv-notes-" + sha256(data.encode()).hexdigest()[:16] + ".js"
        (self.out / name).write_text("window.advancementNotes=" + data + ";\n", encoding="utf-8")
        return f'<script src="{name}" defer></script>'

    @cached_property
    def station_mentions(self):
        return StationMentions(self.site)

    def rich_description(self, key: str, text: str) -> str:
        """Use article controls for recipe tags and stations, even in offline map previews.

        Only these cases need a template. Other descriptions use the compact
        text and item data shared between views of the same advancement.
        """
        linked = self.station_mentions(esc(text), key + ".html")
        body = self.site.references(linked, key)
        return body if "data-choices=" in body or 'class="station-link"' in body else ""

    def screen(self, root):
        """Left-to-right display tree. Pack disjoint subtrees into the same rows."""
        def layout(rid):
            positions = {}
            bottom = {}
            centers = []
            for child in self.branches.get(rid, []):
                subtree = layout(child)
                offset = max((bottom[x] + 1 - y for x, y in subtree.values() if x in bottom), default=0)
                for key, (x, y) in subtree.items():
                    positions[key] = x + 1, y + offset
                    bottom[x] = max(bottom.get(x, 0), y + offset)
                centers.append(positions[child][1])
            # Start on a connected path, even when two branches span dozens of rows.
            anchor = 0 if rid == root or len(centers) < 3 else 1
            positions[rid] = (0, centers[anchor] if centers else 0)
            return positions

        points = {k: (64 + x * 100, 60 + round(y * 70)) for k, (x, y) in layout(root).items()}
        width = max(x for x, y in points.values()) + 64
        height = max(y for x, y in points.values()) + 60
        edges, nodes, previews, notes, descriptions = [], [], [], {}, []
        for rid in [root, *self.tabs[root]["nodes"]]:
            x, y = points[rid]
            # Keep the first small diagram available offline. Other steps already
            # have a complete recipe at the node's destination.
            deferred = ""
            if not previews and (preview := self.recipes.preview(rid, slug(rid))) and len(preview) < 4096:
                previews.append(preview)
            elif next(self.recipes.choices(rid), None):
                deferred = " data-preview"
            display = self.nodes[rid]["display"]
            frame = display["frame"]
            role = self.roles.get(rid, "side")
            symbol, kind = ROLES[role]
            if rid != root:
                px, py = points[self.nodes[rid]["parent"]]
                edges.append((role, f"M{px} {py}h50V{y}H{x}"))
            title = self.text(rid)
            about = prose(self.about(rid))
            key = slug(rid)
            if self.out and (body := self.rich_description(key, about)):
                descriptions.append(f'<template id="about-{esc(key)}">{body}</template>')
                detail = ""
            elif self.out and (runs := self.site.references.segments(about, key)):
                notes[key] = [
                    run if isinstance(run, str) else
                    [run[0].url or run[0].slug + ".html", run[0].icon, run[0].kind, run[0].name, run[1]]
                    for run in runs]
                detail = ""
            else:
                detail = f' data-about="{esc(about)}"'
            slot = self.site.slot(self.icon(rid), title, "item")
            nodes.append(f'<a class="adv-node {esc(frame)} {role}" href="{slug(rid)}.html" id="node-{slug(rid)}" '
                         f'style="left:{x}px;top:{y}px" aria-label="{esc(title)} · {kind}"'
                         f'{detail}{deferred}>{slot}<i aria-hidden="true">{symbol}</i></a>')

        # Main paths paint last on coincident sections. The node and its incoming
        # branch always use the same role, independent of its challenge frame.
        paths = {r: "".join(d for role, d in edges if role == r) for r in ROLES}
        lines = "".join(f'<path id="paths-{r}" d="{paths[r]}"/><use class="{r}" href="#paths-{r}"/>'
                        for r in reversed(ROLES) if paths[r])
        legend = "".join(mark(r) for r in ROLES if paths[r] or r == self.roles.get(root, "side"))

        def tabs(acts):
            links = []
            for key, tab in self.tabs.items():
                if ("act" in tab) != acts:
                    continue
                current = ' aria-current="page"' if key == root else ""
                label = esc(self.group(key) + " · " + self.text(key))
                slot = self.site.slot(self.icon(key), self.text(key), "act")
                links.append(f'<a href="{slug(key)}.html#screen" title="{label}" aria-label="{label}"{current}>{slot}</a>')
            group = "Acts" if acts else "Trades"
            return f'<nav class="adv-tabs" aria-label="{group}"><b>{group}</b>{"".join(links)}</nav>'

        bg = self.nodes[root]["display"].get("background", "")
        style = ""
        if bg.startswith("exile_core:textures/gui/advancements/backgrounds/"):
            tile = self.assets / bg.split(":")[1]
            if tile.is_file():
                png = base64.b64encode(tile.read_bytes()).decode()
                style = f' style="background-image:url(data:image/png;base64,{png})"'
        return (f'<section class="adv-screen" id="screen" aria-label="Advancement tree">{tabs(True)}'
                f'<div class="adv-bar"><strong>{self.group(root)} · {esc(self.text(root))}</strong>'
                '<button hidden data-home type="button">Recenter</button></div>'
                f'<div class="adv-legend">{legend}</div>'
                f'<div class="adv-window" tabindex="0" role="region" aria-label="Drag or scroll to explore"{style}>'
                f'<div class="adv-plane" style="width:{width}px;height:{height}px">'
                f'<svg width="{width}" height="{height}" aria-hidden="true">{lines}</svg>'
                + "".join(nodes) + '</div></div>'
                '<div class="adv-info"><b>Drag or scroll to explore</b><span>'
                'Select an icon to see what you need.</span>' + "".join(previews) + '</div>' + tabs(False) + '</section>'
                + ''.join(descriptions) + self.notes(notes))

    def directory(self):
        acts, trades = [], []
        for root, tab in self.tabs.items():
            is_act = "act" in tab
            mark = f'<b>{self.group(root)}</b>' if is_act else ""
            slot = self.site.slot(self.icon(root), self.text(root), "act")
            (acts if is_act else trades).append(
                f'<li><a href="{slug(root)}.html">{mark}{slot}<strong>{esc(self.text(root))}</strong>'
                f'<small>{len(tab["nodes"])} steps</small></a></li>')
        return (f'<article class="page atlas">{self.site.crumbs()}<h1>Advancement Map</h1>'
                + self.screen(next(iter(self.tabs))) +
                '<p>Acts run in order. You can work on trades alongside them.</p>'
                '<nav class="atlas-jump"><a href="#acts">Story Acts ↓</a> · <a href="#trades">Trades ↓</a></nav>'
                '<div class="atlas-columns"><section><h2 id="acts">Story Acts</h2>'
                f'<ol class="act-path">{"".join(acts)}</ol></section><section><h2 id="trades">Trades</h2>'
                f'<ul>{"".join(trades)}</ul></section></div></article>')

    def tree(self, root):
        tab = self.tabs[root]

        def branch(rid):
            title = self.text(rid)
            status = mark(self.roles.get(rid, "side"))
            kids = self.branches.get(rid, [])
            children = '<ul>' + "".join(map(branch, kids)) + '</ul>' if kids else ""
            return (f'<li id="{slug(rid)}"><a href="{slug(rid)}.html"><strong>{esc(title)}</strong>'
                    f'<small>{status}</small></a>{children}</li>')

        return ('<h2 id="branches">Text Tree</h2><p>The lines match the Ledger. A parent step isn’t always required.</p>'
                '<ul class="adv-tree">' + "".join(map(branch, self.branches[root])) + '</ul>')

    def skipped(self, criterion):
        cond = criterion.get("conditions", {})
        deps = cond.get("advancements", [])
        return bool(deps) and all(dep in self.pending for dep in deps)

    def criterion(self, rid, name):
        c = self.nodes[rid]["criteria"][name]
        if c["trigger"] == "minecraft:tick":
            return "Opens automatically when you enter the world."
        if not self.reference and c["trigger"] == "exile_core:skill":
            return "Reach the level shown in your Ledger."
        cond = c.get("conditions", {})
        deps = [dep for dep in cond.get("advancements", []) if dep not in self.pending]
        if deps and all(dep in self.nodes for dep in deps):
            lead = "Complete "
            if len(deps) > 1:
                lead += "one" if cond.get("any") else "all"
                return lead + '<ul>' + "".join(f'<li>{self.link(d, self.roots[rid])}</li>' for d in deps) + '</ul>'
            return lead + self.link(deps[0], self.roots[rid])
        key = f"betteradvancements.criterion.{rid}.{name}"
        return esc(self.lang[rid.split(":")[0]][key])

    def related_ids(self, rid):
        ids = [self.nodes[rid]["display"]["icon"]["id"]]
        for c in self.nodes[rid]["criteria"].values():
            match = c.get("conditions", {}).get("match", "")
            if isinstance(match, str):
                ids.extend(match.split("|"))
        return ids

    def related(self, rid):
        pages = {}
        for item in self.related_ids(rid):
            info = self.site.info(item)
            target = info["s"] or self.site.w.get("ids", {}).get(item)
            if target in self.site.by_slug:
                pages[target] = self.site.link(target, self.site.by_slug[target]["t"])
        return " · ".join(pages.values())

    def hub(self, rid):
        root = self.roots[rid]
        node, tab = self.nodes[rid], self.tabs[root]
        title = self.text(rid)
        trail = [self.site.link("advancements", "Advancement Map")]
        if rid != root:
            trail.append(f'<a href="{slug(root)}.html#node-{slug(rid)}">{esc(self.text(root))} map</a>')
        meta = [self.group(root)]
        if rid == root:
            meta.append('<a href="#branches">Text Tree ↓</a>')
        else:
            meta.append(node["display"]["frame"].capitalize())
            meta.append(mark(self.roles.get(rid, "side")))
        slot = self.site.slot(self.icon(rid), title, "item")
        parts = [f'<article class="page atlas">{self.site.crumbs(*trail)}',
                 f'<h1>{slot} {esc(title)}</h1><p class="adv-meta">{" · ".join(meta)}</p>',
                 self.screen(rid) if rid == root else '',
                 (f'<p>{esc(self.about(rid))}</p>' if self.about(rid) else ""),
                 self.recipes.section(rid),
                 '<h2>How to Earn It</h2><ul class="adv-criteria">']
        for group in node["requirements"]:
            # EarnedTrigger treats an absent prerequisite as met.
            if any(self.skipped(node["criteria"][name]) for name in group):
                continue
            choices = [self.criterion(rid, name) for name in group]
            if len(choices) > 1:
                parts.append('<li>Choose One<ul>' + "".join(f"<li>{c}</li>" for c in choices) + "</ul></li>")
            else:
                parts.append(f"<li>{choices[0]}</li>")
        parts.append("</ul>")
        if guide := self.walkthroughs.get(rid):
            parts.append(f'<h2>Field Guide</h2><p>{guide}</p>')
        related = self.related(rid)
        if related:
            parts.append(f"<h2>Related Pages</h2><p>{related}</p>")
        if rid == root:
            parts.append(self.tree(root))
        else:
            parent = node["parent"]
            parts.append(f'<h2>On the Map</h2><p>Parent · {self.link(parent)}</p>')
            kids = self.branches.get(rid, [])
            if kids:
                parts.append('<p>Branches · ' + " · ".join(map(self.link, kids)) + '</p>')
        if self.next.get(rid):
            links = (self.link(d, root) for d in self.next[rid])
            parts.append('<h2>Counts Toward</h2><p>' + " · ".join(links) + '</p>')
        return "".join(parts) + "</article>"

    def write(self, write, title, out=None):
        self.out = out
        write("advancements.html", f"Advancement Map · {title}", self.directory())
        rows = [["Advancement Map", "advancements", "Guide", "", ""]]
        for rid, root in self.roots.items():
            name = self.text(rid)
            group = self.group(root) if rid == root else self.text(root)
            write(slug(rid) + ".html", f"{name} · {group} · {title}", self.hub(rid), self.about(rid))
            icon = self.site.icon(self.icon(rid)) or ""
            rows.append([name, slug(rid), f"Advancement · {group}", icon, rid])
        return rows
