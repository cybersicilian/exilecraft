"""Current multiblock plans. Use the same palettes, overlays and counts as the build book."""
from __future__ import annotations

from collections import Counter, defaultdict
from itertools import groupby
import json
from pathlib import Path
import sys

from advancements import Atlas, slug
from player_text import gameplay_text
from views import esc, slugify

HERE = Path(__file__).resolve().parent
GUIDES = {
    "getting-started": "gravel_riddle", "mill": "windmill", "clay": "kiln",
    "automation": "machine_shop power_loom grand_assembly", "stockpiles": "storehouse grain_silo",
    "fields": "greenhouse spring_house field_gantry", "towns": "spring_house storehouse",
    "cooking": "fish_weir curing_chamber milking_parlour", "alchemy": "great_cauldron",
    "mining": "gravel_riddle arrastra rocker_box deep_bore gas_wash_plant", "materials": "bloomery trip_hammer_forge",
    "crafting": "grand_assembly", "magic": "heartblood_circle observatory",
    "boss-ladder": "descent_rig void_anchor",
}


def source_plans() -> list[dict]:
    # The pack's standalone construction tools use sibling imports.
    sys.path.append(str(HERE.parent / "multiblocks"))
    try:
        from build_book import DATA, book, pattern
        rows = book()
        for path in sorted((DATA / "multiblocks/fortifications").glob("*.json")):
            data = json.loads(path.read_text())
            rows.append(dict(pattern(data), id=path.stem, host="exile_core:fortifications/" + path.stem,
                             act=data["act"], roles={}, bays=[], job=None, formed=False))
        return rows
    finally:
        sys.path.pop()


def batches(row: dict) -> list[dict]:
    job = row["job"]
    if row["host"] in ("exile_core:arrastra", "exile_core:rocker_box"):
        path = HERE.parents[1] / "mods/exile-core/src/main/resources/data/exile_core/exile/ore_processing/pack.json"
        ores = json.loads(path.read_text(encoding="utf-8")).values()
        if row["host"] == "exile_core:arrastra":
            return [dict(input=o["raw"], cost=1, output=o["crushed"], count=1, extra="minecraft:gravel")
                    for o in ores if o.get("crush")]
        return [dict(input=o["crushed"], cost=1, output=o["washed"], count=o["count"])
                for o in ores if o.get("wash")]
    return [job, *job.get("alternatives", [])] if job else []


def address(host: str) -> str:
    return "build-" + host.replace(":", "-").replace("/", "-").replace("_", "-")


def size(row: dict) -> str:
    label = " × ".join(map(str, row["size"]))
    return label + (" · Mirrored" if row["id"].endswith("_mirrored") else "")


def links(label: str, entries: list[str]) -> str:
    if not entries:
        return ""
    return (f'<nav class="related wiki-banner" aria-label="{label}"><b>{label}</b>'
            f'<div>{" · ".join(entries)}</div></nav>')


class ConstructionPages:
    def __init__(self, atlas: Atlas):
        self.atlas = atlas
        self.site = atlas.site
        self.families = defaultdict(list)
        self.acts = defaultdict(list)
        self.steps = defaultdict(list)
        self.titles = {}
        self.uses = {}
        self.builds = defaultdict(dict)
        self.earned = defaultdict(dict)
        self.instructions = {}
        self.lang = {}
        for path in sorted((HERE.parents[1] / "mods").glob("*/src/main/resources/assets/*/lang/en_us.json")):
            self.lang.update(json.loads(path.read_text(encoding="utf-8")))
        self.routes = json.loads((self.atlas.assets / "progress/routes.json").read_text())
        for row in source_plans():
            host = row["host"]
            self.families[host].append(row)
            if host not in self.titles:
                self.acts[row["act"]].append(host)
                self.titles[host] = self.words(row, "")
                self.uses[host] = self.words(row, "use.")
            for job in batches(row):
                for field in ("input", "output", "extra"):
                    if field in job:
                        self.bind(self.builds, job[field], host)
            for key in row["choices"]:
                for item in row["keys"][key]:
                    if ":" in item and not item.startswith("#"):
                        self.bind(self.builds, item, host)
        self.connect()

    def words(self, row: dict, kind: str) -> str:
        ns, name = row["host"].split(":")
        prefix = ns + ".multiblock." + kind
        value = self.lang.get(prefix + name) or self.lang.get(prefix + row["id"])
        if not value and row.get("bank"):
            # A storage frame has a Ledger operation instead of a hand-process recipe.
            route = next(r for r in self.routes.values() if r.get("plan", {}).get("family") == row["host"])
            value = self.lang[route["title"] + (".desc" if kind else "")]
        # "Planned batches" in the Lumber Mill tip describes a cut, not future content.
        value = gameplay_text((value or "").replace("planned batches of lumber", "batches of lumber"))
        if not value:
            raise ValueError(f"Missing Ledger text for {prefix}{name}")
        return value

    def bind(self, index: dict, item: str, target: str) -> None:
        key = self.site.info(item)["s"]
        if key in self.site.by_slug and not self.site.by_slug[key].get("cut"):
            index[key][target] = None

    def connect(self) -> None:
        routes = self.routes
        for rid, node in self.atlas.nodes.items():
            if operation := routes.get(rid, {}).get("operation"):
                paragraphs = [esc(self.lang[operation + "." + key]) for key in ("supply", "run", "result")]
                if route := self.lang.get(operation + ".next"):
                    # The Ledger's .next field points to the production route goal.
                    goal = "exile_frontier:shards_and_steam/working_the_line"
                    title = esc(self.atlas.text(goal))
                    paragraphs.append(esc(route).replace(title, self.atlas.link(goal), 1))
                self.instructions[slug(rid)] = "<h2>First Run</h2>" + "".join(f"<p>{p}</p>" for p in paragraphs)
            plan = routes.get(rid, {}).get("plan")
            if plan:
                host = plan["family"]
                if host not in self.families or self.families[host][0]["act"] != plan["act"]:
                    raise ValueError(f"Stale Ledger plan for {rid}: {host}")
                self.steps[host].append(rid)
                self.builds[slug(rid)][host] = None
            # Use the Ledger’s objective and recipe lists instead of scanning display icons.
            for rule in node["criteria"].values():
                cond = rule.get("conditions", {})
                trigger = rule["trigger"]
                if trigger == "exile_core:skill":
                    key = "skill-" + slugify(cond["skill"])
                    page = self.site.by_slug.get(key, {})
                    if page.get("k") == "skill" and not page.get("cut"):
                        self.earned[key][rid] = None
                elif trigger in ("exile_core:holding", "exile_core:slain", "exile_core:where") or (
                    trigger == "exile_core:hint" and cond.get("trigger") in ("craft", "place", "eat", "look", "pickup")
                ):
                    match = cond.get("match") or cond.get("biome") or cond.get("dimension") or ""
                    for item in match.split("|"):
                        self.bind(self.earned, item.strip(), rid)
            for item in self.atlas.recipes.targets.get(rid, []):
                self.bind(self.earned, item, rid)

        for host, layouts in self.families.items():
            if not self.act_steps(host):
                raise ValueError(f"No public advancement for {host}")
            for row in layouts:
                controller = row["choices"][row["ctrl"]]
                if controller.startswith("minecraft:"):
                    continue
                for rid in self.steps[host]:
                    if rid != self.atlas.roots[rid] and "/route_" not in rid:
                        self.bind(self.earned, controller, rid)
        for act, hosts in self.acts.items():
            if page := self.site.act_by_no.get(act):
                self.builds[page["s"]].update(dict.fromkeys(hosts))
        for guide, ids in GUIDES.items():
            for key in ids.split():
                host = "exile_core:" + key
                if host not in self.families:
                    raise ValueError(f"Unknown plan in {guide}: {host}")
                self.builds["guide-" + guide][host] = None
        for page, hosts in self.builds.items():
            if not page.startswith("guide-") and self.site.by_slug.get(page, {}).get("k") != "act":
                continue
            for host in hosts:
                goals = self.act_steps(host)
                if goals:
                    self.earned[page][goals[-1]] = None

    def act_steps(self, host: str) -> list[str]:
        return [rid for rid in self.steps[host] if rid != self.atlas.roots[rid]
                and "/route_" not in rid and "act" in self.atlas.tabs[self.atlas.roots[rid]]]

    def plan_link(self, host: str) -> str:
        return self.site.link(address(host), self.titles[host])

    def step_link(self, rid: str) -> str:
        root = self.atlas.roots[rid]
        if rid == root:
            return self.site.link(slug(root), self.atlas.group(root) + " Map")
        label = self.atlas.text(rid)
        if "/route_" in rid:
            label += " (Main Path)"
        elif "act" not in self.atlas.tabs[root]:
            label = self.atlas.text(root) + " · " + label
        return self.site.link(slug(rid), label)

    def annotate(self, name: str, body: str) -> str:
        key = name.removesuffix(".html")
        if key in ("guide-progression", "advancements"):
            extra = '<p class="related"><a href="multiblocks.html">Multiblock Plans by Act →</a></p>'
        elif key in self.builds or key in self.earned or key in self.instructions:
            plans = [self.plan_link(host) for host in self.builds.get(key, {})]
            goals = [self.step_link(rid) for rid in self.earned.get(key, {}) if f'{slug(rid)}.html' not in body]
            extra = links("Build Plans", plans) + links("Related Advancements", goals)
        else:
            return body
        if key in self.instructions:
            body = body.replace("</article>", self.instructions[key] + "</article>", 1)
        return body.replace("</h1>", "</h1>" + extra, 1)

    def directory(self) -> str:
        out = [f'<article class="page">{self.site.crumbs()}<h1>Multiblock Plans</h1>',
               '<p>Choose a build by what it does. Each plan lists materials, layers and related advancements. '
               'In the Ledger, open <b>Home → Multiblocks</b>. With blueprint tools unlocked, use <b>Home → Blueprint</b>.</p>',
               '<nav class="related" aria-label="Jump to Act">' + " · ".join(
                   f'<a href="#act-{act}">Act {act}</a>' for act in self.acts) + '</nav>']
        for act, hosts in self.acts.items():
            out.append(f'<h2 id="act-{act}">Act {act}</h2><div class="tw"><table class="wt">'
                       '<thead><tr><th>Build</th><th>Use</th><th>Advancements</th></tr></thead><tbody>')
            for host in sorted(hosts, key=self.titles.get):
                steps = [self.step_link(r) for r in self.steps[host] if r != self.atlas.roots[r]]
                out.append(f'<tr><td>{self.plan_link(host)}</td><td>{esc(self.uses[host])}</td>'
                           f'<td>{" · ".join(steps)}</td></tr>')
            out.append('</tbody></table></div>')
        return "".join(out) + '</article>'

    def operations(self, row: dict) -> str:
        if not row["job"]:
            return ""
        out = ['<h2>Inputs and Results</h2><div class="tw"><table class="wt"><thead><tr>'
               '<th>Input</th><th>Result</th></tr></thead><tbody>']
        for job in batches(row):
            item = self.site.item_link(job["input"], job["cost"])
            if "output" in job:
                result = self.site.item_link(job["output"], job["count"])
            else:
                effect = job["effect"].split(":")[-1].replace("_", " ").title()
                result = f'{esc(effect)} for {job["seconds"]} seconds'
            if "extra" in job:
                result += " + " + self.site.item_link(job["extra"], 1)
            out.append(f'<tr><td>{item}</td><td>{result}</td></tr>')
        return "".join(out) + '</tbody></table></div>'

    def dressing(self, host: str) -> str:
        if host == "exile_core:arrastra":
            tips = ("Keep all eight spaces around the plate clear. Feed raw pieces to the plate, one metal at a time. "
                    "Each turn takes three seconds at base speed. A fitted chute sends the crushed ore to a "
                    '<a href="build-exile-core-rocker-box.html">Rocker Box</a>. '
                    "Drain gravel separately from the bed below. If either output backs up, grinding stops.")
            frame = "the corner stones of the floor"
        elif host == "exile_core:rocker_box":
            tips = ('Feed crushed ore from an <a href="build-exile-core-arrastra.html">Arrastra</a> into the plate. '
                    "A stream must flow beside an open side at box height. Put the source one block upstream. "
                    "Still water stops the stroke and leaves the charge in place. Collect nuggets from the bed "
                    "or fit a chute. Allow two seconds per piece at base speed.")
            frame = "the two bracing logs"
        else:
            return ""
        return ('<h2>Automation and Fittings</h2><p>' + tips + '</p><p>Replace ' + frame +
                ' with machine frames to mount fittings. Use an inlet for feed, an outlet for the bed and a crank '
                'for hand power. Check the panel for a blocked stroke or a full outlet. '
                '<a href="guide-mining.html">Compare Hand Methods and Sifter Meshes →</a></p>')

    def materials(self, row: dict) -> str:
        cells = Counter("".join(line for layer in row["layers"] for line in layer))
        out = ['<div class="tw"><table class="wt"><thead><tr><th>Key</th><th>Material</th>'
               '<th>Count</th><th>Also Fits</th></tr></thead><tbody>']
        for key, chosen in row["choices"].items():
            count = cells[key]
            if chosen in ("air", "any", "minecraft:water"):
                item = {"air": "Keep Clear", "any": "Unrestricted", "minecraft:water": "Water"}[chosen]
                count = f"{count} cells"
            else:
                item = self.site.item_link(chosen)
                if chosen.endswith("_door"):
                    count //= 2
            options = [self.site.item_link(v) for v in row["keys"][key]
                       if v != chosen and v not in ("air", "any", "minecraft:air")]
            mark = " · Controller" if row["ctrl"] == key else ""
            if role := row["roles"].get(key):
                mark += " · " + esc(role.replace("_", " ").title())
            out.append(f'<tr><th scope="row"><code>{esc(key)}</code>{mark}</th><td>{item}</td>'
                       f'<td class="num">{count}</td><td>{" · ".join(options) or "—"}</td></tr>')
        return "".join(out) + '</tbody></table></div>'

    def layout(self, row: dict) -> str:
        key = row["id"]
        out = [f'<h2 id="{key}">{size(row)}</h2>', self.materials(row)]
        first = 1
        for layer, repeat in groupby(row["layers"]):
            last = first + sum(1 for _ in repeat) - 1
            heading = f"Layer {first}" if first == last else f"Layers {first}–{last}"
            grid = "\n".join(line.replace(" ", "·") for line in layer)
            out.append(f'<figure><figcaption><b>{heading}</b> · <a href="#{key}">Materials ↑</a></figcaption>'
                       f'<pre tabindex="0" aria-label="{heading}" style="overflow:auto;line-height:1.4;'
                       'letter-spacing:.8ch;background:var(--panel-2);padding:1em;width:fit-content;max-width:100%">'
                       f'{esc(grid)}</pre></figure>')
            first = last + 1
        return "".join(out)

    def page(self, host: str) -> str:
        rows = self.families[host]
        base = rows[0]
        directions = [self.atlas.about(rid) for rid in self.act_steps(host)]
        trail = self.site.crumbs(f'<a href="multiblocks.html#act-{base["act"]}">Multiblock Plans · Act {base["act"]}</a>')
        out = [f'<article class="page">{trail}<h1>{esc(self.titles[host])}</h1><p>{esc(self.uses[host])}</p>',
               links("Related Advancements", [self.step_link(r) for r in self.steps[host]]),
               self.instructions[slug(self.act_steps(host)[0])], self.operations(base), self.dressing(host), '<h2>How to Build It</h2>',
               *(f'<p>{esc(text)}</p>' for text in directions if text),
               '<p>In the Ledger, select the advancement and choose <b>Open Build Plan</b> '
               'or press <kbd>Shift</kbd> + <kbd>Enter</kbd>. Check <b>Materials</b>, then choose <b>Hologram</b>. '
               'Aim at the front edge and press the Ledger key to pin it. Double outlines mark obstructions.</p>']
        ns = host.split(":")[0]
        finish = self.lang.get(f'{ns}.multiblock.finish.{base["id"]}')
        if not finish:
            if host.startswith("exile_core:fortifications/"):
                finish = "Use the controller on top of the barrel with an empty hand to check the site."
            elif not base["formed"]:
                finish = self.lang["exile_core.ledger.frames.controller"]
            elif not any("hammer" in tip.lower() for tip in directions):
                finish = self.lang["exile_core.ledger.frames.strike"]
        if finish and any("Strike the mesh with a loose stone" in tip for tip in directions):
            finish = ""
        out.append(f'<p>{esc(finish or "")} <a href="field-pin-a-building-guide.html">Pin a Building Guide →</a></p>')
        if base["bays"]:
            out.append('<h3>Expansions</h3><ul>' + "".join(
                f'<li><b>{esc(b["name"])}</b> · {esc(b["effect"])}</li>' for b in base["bays"]) + '</ul>')
        out.append('<p>Sizes show width × depth × height. Start at layer 1. The front is at the bottom of each grid. '
                   'Match each symbol exactly, including lowercase letters. Dots mark spaces outside the pattern.</p>')
        if len(rows) > 1:
            out.append('<nav class="related" aria-label="Choose a Size">' +
                       " · ".join(f'<a href="#{r["id"]}">{size(r)}</a>' for r in rows) + '</nav>')
        out.extend(self.layout(r) for r in rows)
        return "".join(out) + '</article>'

    def write(self, write, title: str) -> list[list[str]]:
        write("multiblocks.html", "Multiblock Plans · " + title, self.directory())
        index = [["Multiblock Plans", "multiblocks", "Guide", "", "", "blueprints holograms layers"]]
        for host, rows in self.families.items():
            name, use = self.titles[host], self.uses[host]
            write(address(host) + ".html", f"{name} · Multiblock Plans · {title}", self.page(host), use)
            topics = " ".join(r["id"].replace("_", " ") for r in rows)
            index.append([name, address(host), f'Multiblock · Act {rows[0]["act"]}', "", "", f"{topics} {use}"])
        return index
