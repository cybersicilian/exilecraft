"""Publish the Exilecraft Field Guide inside the static Starfall Wiki."""
from __future__ import annotations

import json
import re
import shutil
from collections import defaultdict
from pathlib import Path

from field_html import (ARCHIVE, HOME, LOG, SECTIONS, SKILLS, check, command, facts, filters, flow, gallery,
                        link, paragraphs, seal, sprite, stations, steps, trial_form)
from field_reference import References
from views import Site, esc, slugify

ROOT = Path(__file__).resolve().parent / "field"
START = [("field-controls", "Controls and Marks"), ("field-rhythm", "Hand Timing"),
         ("field-cutting", "Cutting Patterns"), (SKILLS, "Character Skills")]
PRACTICE = [("field-comparisons", "Measured Comparisons"), ("field-prompts", "Teaching Cards"),
            (ARCHIVE, "Test Results"), (LOG, "My Trial Notes")]

# Keep the illustrated teaching order close to the relevant wiki articles.
PATHS = {
    "guide-getting-started": ["G021", "G023", "G024", "G027", "G010", "G030"],
    "guide-progression": ["G049", "G051", "G053", "E013", "E037", "E133"],
    "guide-gear": ["G053", "G054", "G057", "G056", "G059", "G281"],
    "guide-alchemy": ["G081", "G077", "G079", "G074"],
    "guide-cooking": ["G020", "G010", "G012", "G015", "U002", "U003", "G019"],
    "guide-materials": ["G061", "G034", "G040", "G060", "G225"],
    "guide-towns": ["G082", "G088", "G091", "G110", "G176", "G251"],
    "guide-skills": ["G020", "G160", "G225", "G206"],
    "guide-boss-ladder": ["G194", "G195", "G196", "U012"],
}
# An overview is more useful than listing every individual recipe on a shared station.
TOPICS = {
    "guide-getting-started": ("camp", "shelter"),
    "guide-progression": ("blueprints", "machines", "plant", "cairn"),
    "guide-gear": ("forge", "relics"),
    "guide-alchemy": ("lab", "rites"),
    "guide-cooking": ("kitchen", "farm", "wild"),
    "guide-materials": ("workshop", "forge", "fittings", "energy"),
    "guide-towns": ("town", "people", "storage"),
    "guide-boss-ladder": ("journeys",),
    "guide-removed": ("camp", "kitchen", "workshop"),
    "ritual-cairn": ("cairn", "rites"),
    "cracked-tuning-fork": ("cairn", "rites"),
    "catalytic-plant": ("plant",),
    "blueprint-workbench": ("blueprints", "machines"),
    "brass-machine-core": ("fittings",),
    "workbench": ("workshop",),
    "quern": ("kitchen",),
    "storehouse-controller": ("storage",),
}
TOOLS = {
    "G021": ["Hammerstone"], "G027": ["Bow Drill"], "G167": ["Bloomery"],
    "G210": ["Bandage", "Splint"], "G225": ["Lapidary Wheel"], "G263": ["Mine Prop"],
    "G082": ["Stockpile Post"], "E133": ["Catalytic Plant", "Sample Prism", "Catalyst Window"],
}


class FieldGuide:
    def __init__(self, site: Site, root: Path = ROOT):
        self.site, self.root = site, root
        self.groups = {g["slug"]: g for g in self.read("sections")}
        self.entries = {}
        self.catalog = {}
        for key in self.groups:
            records = self.read(f"sections/{key}")
            for row in records:
                if row["section"] != key or row["id"] in self.entries:
                    raise ValueError(f'Invalid field entry {row["id"]}')
                self.entries[row["id"]] = row
            self.catalog[key] = sorted(records, key=lambda r: (bool(r.get("newer")), r["title"].casefold()))
        self.contents = [r for rows in self.catalog.values() for r in rows]
        self.current = [r for r in self.contents if not r.get("newer")]
        self.results = {f.stem: self.read("tables/" + f.stem) for f in sorted((root / "tables").glob("*.json"))}
        self.drills = {}
        self.practice = defaultdict(list)
        for drill in self.read("comparisons"):
            slug = "field-compare-" + slugify(drill["heading"])
            if slug in self.drills:
                raise ValueError(f"Duplicate practice URL {slug}")
            self.drills[slug] = drill
            for key in drill["guides"]:
                self.practice[key].append((slug, drill["heading"]))
        self.training = {v["name"] for v in self.read("skills")}
        self.reference = defaultdict(list)
        for key, data in self.results.items():
            column = data.get("guide")
            if column is None or key in {"processes", "screenshots", "action-sources", "setups", "needs-a-direct-check"}:
                continue
            for value in dict.fromkeys(v[column] for v in data["rows"]):
                for code in value.split():
                    if key not in self.reference[code]:
                        self.reference[code].append(key)
        self.wiki = defaultdict(list)
        self._connect()
        self.build_plans: dict[str, str] = {}
        self.advancements: dict[str, tuple[str, ...]] = {}
        self.index = []

    def read(self, name):
        return json.loads((self.root / f"{name}.json").read_text(encoding="utf-8"))

    def _connect(self):
        # Never infer an identity from a shared name if the required mod or edition is missing.
        titles = defaultdict(list)
        for p in self.site.pages:
            if not p.get("cut") and p["k"] in {"block", "item", "station", "room", "mechanic",
                                              "vehicle", "boss", "material", "food"}:
                titles[slugify(p["t"])].append(p["s"])
        reverse = defaultdict(list)
        controllers = {r[0]: r[2] for r in self.results["hand-machines"]["rows"]}
        self.articles = defaultdict(list)
        for slug, topics in TOPICS.items():
            if slug in self.site.by_slug and not self.site.by_slug[slug].get("cut"):
                for topic in topics:
                    self.articles[topic].append(slug)
                reverse[slug] = []
        for key, row in self.entries.items():
            targets = list(row.get("articles", []))
            for rid in row.get("targets", []):
                targets.append(self.site.info(rid).get("s") or self.site.w.get("ids", {}).get(rid))
            names = list(TOOLS.get(key, []))
            if key in controllers:
                names.append(controllers[key])
            if not targets:
                names.append(row["title"].split(" • ")[0])
            for name in names:
                matches = titles[slugify(name)]
                if len(matches) == 1:
                    targets.extend(matches)
            for slug in dict.fromkeys(targets):
                if not slug or slug not in self.site.by_slug or self.site.by_slug[slug].get("cut"):
                    continue
                self.wiki[key].append(slug)
                preferred = row.get("newer", key)
                if preferred not in reverse[slug]:
                    reverse[slug].append(preferred)
        for slug, keys in {**reverse, **PATHS}.items():
            if slug not in self.site.by_slug or self.site.by_slug[slug].get("cut"):
                continue
            groups = [(SECTIONS + key, self.groups[key]["title"]) for key in TOPICS.get(slug, ())]
            body = self.connections(keys) + self.nav(groups + [(HOME, "Browse the Field Guide →")], "Field Guide Sections")
            self.site.extra.setdefault(slug, []).append(("In Practice", body))

    def readings(self, targets):
        return self.nav([(s, self.site.by_slug[s]["t"]) for s in dict.fromkeys(targets)], "Related Wiki Articles")

    def publish(self, slug, name, desc, body, kind="Field Guide", parent=None, edition="", aliases="", icon=""):
        crumb = [link("index", "Starfall Wiki")]
        if slug != HOME:
            crumb.append(link(HOME, "Field Guide"))
        if parent:
            crumb.append(link(*parent))
        trail = '<span aria-hidden="true"> / </span>'.join(crumb)
        head = f'<nav aria-label="Breadcrumbs" class="crumbs">{trail}</nav>'
        if edition:
            head += f'<p class="fg-kicker">{esc(edition)}</p>'
        head += f'<h1>{esc(name)}</h1>'
        if desc:
            head += f'<p class="fg-lead">{esc(desc)}</p>'
        suffix = "" if slug == HOME else self.nav([(HOME, "Field Guide"), *START[:2], (LOG, "My Trial Notes")], "At the Foot of the Page")
        article = f'<article class="page fg">{head}{body}<footer>{suffix}</footer></article>'
        self.write_page(slug + ".html", f"{name} · {self.title}", article, desc, "field")
        self.index.append([name, slug, kind + (f" · {edition}" if edition else ""), icon, aliases])

    def label(self, key):
        if key == "G008":
            return "Finding the Beat"
        return self.entries[key]["title"]

    def item(self, key: str, anchor="", name=""):
        slug = "field-rhythm" if key == "G008" else self.entries[key]["slug"]
        return link(slug, name or self.label(key), anchor)

    @staticmethod
    def nav(targets, label="Field Guide"):
        content = "".join(link(slug, title) for slug, title in targets)
        return f'<nav class="fg-links" aria-label="{esc(label)}">{content}</nav>' if content else ""

    def connections(self, keys):
        items = "".join(self.item(k) for k in dict.fromkeys(keys))
        return f'<div class="fg-links">{items}</div>' if items else ""

    def results_links(self, keys):
        return self.nav([(self.results[k]["slug"], self.results[k]["title"]) for k in keys], "Related Tables")

    def results_for(self, ids):
        keys = list(dict.fromkeys(v for key in ids for v in self.reference[key]))
        return "<h3>Related Tables</h3>" + self.results_links(keys) if keys else ""

    def ledger_links(self, *keys: str, compact: bool = False) -> str:
        links = dict.fromkeys(link for key in keys for link in self.advancements.get(key, ()))
        if not links:
            return ""
        text = "Related Advancements · " + " · ".join(links)
        return f'<small>{text}</small>' if compact else f'<p class="related">{text}</p>'

    def _directory(self, entries, trials=False):
        output = []
        for r in entries:
            key, title, slug = r["id"], esc(r["title"]), esc(r["slug"])
            version = esc(r["edition"])
            name = f'<a class="fg-name" href="{slug}.html{"#practice" if trials else ""}">{sprite(r["icon"])}<b>{title}</b></a>'
            topic = esc(self.groups[r["section"]]["title"])
            hint = " ".join(v + " " + action for _, v, action in r.get("flow", []))
            if trials:
                more = f'<td>{check(r["check"])}</td><td><a href="{slug}.html#practice" data-progress>Open</a></td>'
            else:
                more = f'<td>{esc(r["aim"])}</td>'
            output.append(f'<tr data-match data-code="{slug}" data-build="{version}" data-also="{topic} {esc(hint)}">'
                          f'<td>{name}<small>{version}</small>{self.ledger_links(key, compact=True) if not trials else ""}</td>{more}</tr>')
        header = "<th>Evidence</th><th>My Notes</th>" if trials else "<th>What to Do</th>"
        return (f'<div class="tw"><table class="wt fg-table fg-directory"><thead><tr><th>Walkthrough</th>{header}</tr></thead>'
                f'<tbody>{"".join(output)}</tbody></table></div>')

    def home(self):
        rows = []
        for key, group in self.groups.items():
            sample = self.entries[group["feature"]]
            picks = [sample["id"]] + [r["id"] for r in self.catalog[key] if not r.get("newer") and r is not sample][:2]
            n = sum(not r.get("newer") for r in self.catalog[key])
            browse = link(SECTIONS + key, group["title"])
            examples = " · ".join(self.item(k) for k in picks)
            rows.append(f'<tr><th scope="row"><div class="fg-name">{sprite(sample["icon"],32)}{browse}</div></th>'
                        f'<td>{examples}</td><td class="num">{n}</td></tr>')
        header = ('<div class="fg-feature"><div><h2>First Day in Camp</h2><p>Chip a blade, light a fire and prepare a meal. '
                  'At each station, aim at the part you want to use.</p>' + self.connections(["G021", "G027", "G010"])
                  + '</div>' + self.feature("G010") + '</div>')
        body = (filters("Find a process, tool or result", True)
                + '<section data-overview><nav class="fg-jump" aria-label="Field Guide Shortcuts">'
                  '<a href="#sections">All Sections ↓</a><a href="#field-tests">Field Tests ↓</a>'
                + link(LOG, "My Trial Notes") + '</nav>' + header + self.nav(START, "Learn the Controls")
                + '<h2 id="sections">Browse by Section</h2><div class="tw"><table class="wt fg-table fg-shelves">'
                  '<thead><tr><th>Section</th><th>Walkthroughs</th><th class="num">Tasks</th></tr></thead>'
                + f'<tbody>{"".join(rows)}</tbody></table></div></section>'
                + '<details data-directory id="directory"><summary>All Walkthroughs by Edition</summary>'
                + self._directory(self.contents) + '</details><h2 id="field-tests">Field Tests</h2>'
                + '<p>Compare measured results, check an earlier version or keep your own notes in this browser.</p>'
                + self.nav(PRACTICE, "Testing"))
        self.publish(HOME, "Exilecraft Field Guide", f"{len(self.current)} tasks in {len(self.groups)} sections. "
                     "Choose your edition to find the steps, diagrams and skills for each task.",
                     body, aliases="diegetic processes handbook how to crafting survival stations")

    def feature(self, key):
        row = self.entries[key]
        fig = row["figures"][0]
        name, w, h = fig["img"]
        return (f'<a class="fg-feature-art" href="{esc(row["slug"])}.html"><img src="field/{esc(name)}" width="{w}" height="{h}" '
                f'alt="{esc(fig["alt"])}" fetchpriority="high"><span>{esc(row["title"])} · {esc(row["edition"])} →</span></a>')

    def section(self, key):
        group = self.groups[key]
        data = self.catalog[key]
        latest, archive = [[r for r in data if bool(r.get("newer")) == flag] for flag in (False, True)]
        example = self.entries[group["feature"]]
        h = ['<div class="fg-feature"><div><h2>Try First</h2>', self.item(example["id"]),
             paragraphs([example["aim"]]), '</div>', self.feature(example["id"]), '</div>']
        if key == "plant":
            h.append(self.results_links(["catalytic-plant"]))
        elif key in ("cairn", "rites"):
            h.append(self.results_links(["ritual-cairn", "rite-conditions"]))
        elif key == "machines":
            h.append(self.results_links(["hand-machines", "machine-stock", "frame-checks"]))
        elif key == "camp":
            h.append(self.nav(START))
        h += [filters("Find a walkthrough", True), '<section data-cluster><h2>Walkthroughs</h2>',
              self._directory(latest), '</section>']
        if archive:
            h += ['<section data-cluster><h2>Earlier Editions</h2>', self._directory(archive), '</section>']
        if self.articles[key]:
            h.extend(["<h2>Related Wiki Articles</h2>", self.readings(self.articles[key])])
        self.publish(SECTIONS + key, group["title"], group["blurb"], "".join(h), "Field Guide Section")

    def versions(self, row):
        choices = [row["id"], *row.get("versions", [])]
        result = []
        for key in sorted(choices, key=lambda k: self.entries[k]["edition"], reverse=True):
            version = self.entries[key]["edition"]
            if len(choices) > 2 and key != row["id"]:
                version += " · " + self.label(key)
            if key == row["id"]:
                result.append(f'<strong aria-current="page">{esc(version)}</strong>')
            else:
                result.append(self.item(key, name=version))
        return '<nav class="fg-editions" aria-label="Walkthrough edition">' + "".join(result) + '</nav>'

    def technique(self, row):
        related = []
        for name in dict.fromkeys([row.get("skill")] + row.get("training", [])):
            if name in self.training:
                related.append(link(SKILLS, name, slugify(name)))
        if not related:
            related = [link(SKILLS, "Training and Level Bonuses")]
        return ('<div class="fg-tech"><section><h2>Player Technique</h2>' + paragraphs([row["technique"]]) +
                '</section><details id="skills"><summary>Character Skills</summary>'
                f'<h3>{esc(row.get("skill") or "No Skill Requirement")}</h3>{paragraphs([row["effect"]])}'
                f'<div class="fg-links">{"".join(related)}</div></details></div>')

    def findings(self, row):
        body = [check(row["check"]), paragraphs([row.get("finding")])]
        alerts = list(dict.fromkeys(row.get("alerts", [])))
        if alerts:
            body.append(paragraphs(alerts))
        if row.get("kits") or row.get("cards"):
            body += ['<h3>Test World Setup</h3><p>Use a fresh test world. Setup commands can replace blocks, '
                     'add items or change local conditions. Do not run them in a save you want to keep.</p>']
            for cmd, name in row.get("kits", []):
                body += [command(cmd), paragraphs([name])]
            for entry in row.get("cards", []):
                body.append(link("field-prompts", "Nightly .8 Teaching Card", slugify(entry["id"])))
                body.append(paragraphs([entry["prompt"]]))
                if not any(entry["setup"] == cmd for cmd, _ in row.get("kits", [])):
                    body.append(command(entry["setup"]))
        body += [paragraphs(row.get("tips", [])), self.results_for([row["id"]])]
        return ('<details id="checks"><summary>Test Results and Setup</summary>' + "".join(body) + '</details>')

    def procedure(self, row):
        key = row["id"]
        group = self.groups[row["section"]]
        h = [self.versions(row)]
        if plans := self.build_plans.get(key):
            h.append(f'<p class="related">Current Build Plans · {plans}</p>')
        h.append(self.ledger_links(key))
        if row.get("note"):
            h.append(f'<p class="fg-warning">{esc(row["note"])}</p>')
        if row.get("difference"):
            h.append(f'<p class="fg-edition-note">{esc(row["difference"])}</p>')
        if row.get("newer") and not row.get("difference"):
            h.append(f'<p>For Nightly .8, see {self.item(row["newer"])}.</p>')
        tips = []
        if row.get("parts"):
            target = row["parts"][0]["heading"]
            tips.append(f'<a href="#{slugify(target)}">{esc(target)} ↓</a>')
        if any(p.get("layer") for p in row.get("parts", [])):
            tips.append('<a href="#layers">Layer Plans ↓</a>')
        tips += ['<a href="#skills">Character Skills</a>', '<a href="#practice">Try It</a>', '<a href="#checks">Checks</a>']
        h += ['<nav aria-label="On This Page" class="fg-jump">' + "".join(tips) + '</nav>', flow(row),
              '<div class="fg-split fg-instructions"><div>', gallery(row["figures"], True), seal(row),
              '</div><div><h2>Steps</h2>', steps(row["steps"])]
        if row.get("cue"):
            h.append(f'<p class="fg-cue">{esc(row["cue"])}</p>')
        h.extend([paragraphs(row.get("notes", [])), '</div></div>', facts(row.get("facts", [])),
                  self.technique(row), stations(row.get("parts", []))])
        related = []
        for next_id in row.get("related", []):
            other = self.entries[next_id]
            suffix = " · " + other["edition"] if row["edition"] != other["edition"] else ""
            related.append((other["slug"], other["title"] + suffix))
        if row.get("library"):
            related.append(("field-" + row["library"], "Hand Timing" if row["library"] == "rhythm" else "Cutting Patterns"))
        if related:
            h += ["<h2>Related Walkthroughs</h2>", self.nav(related, "Related Walkthroughs")]
        articles = self.wiki[key] + [s for s in self.articles[row["section"]] if s.startswith("guide-")]
        if row["section"] in ("cairn", "rites", "plant"):
            articles.extend(s for s in self.articles[row["section"]] if not s.startswith("guide-"))
        if articles:
            h += ["<h2>Related Wiki Articles</h2>", self.readings(articles)]
        if self.practice[key]:
            h += ["<h2>Measured Comparisons</h2>", self.nav(self.practice[key], "Measurements")]
        h += [self.findings(row), trial_form(row)]
        aliases = " ".join([group["title"], *(v for _, v, _ in row.get("flow", []))])
        self.publish(row["slug"], row["title"], row["aim"], "".join(h), "Field Guide",
                     (SECTIONS + row["section"], group["title"]), aliases=aliases,
                     icon=row["icon"])
        self.index[-1][2] += " · " + row["edition"]

    def journal(self):
        h = ['<p>Each walkthrough has five spaces for your starting conditions, three attempts and the outcome. '
             'Complete means you filled in all five. A recorded attempt can include a failure.</p>',
             self.nav(PRACTICE[:-1], "Test References"),
             '<div class="fg-save" data-journal hidden><output data-total></output>'
             '<button data-download type="button">Export All Notes</button>'
             '<button data-import type="button">Import Notes</button><input type="file" accept=".json,application/json" hidden>'
             '<span role="status" data-saved></span></div>',
             '<noscript>You can read all three practice prompts without JavaScript. Use your own notebook to record results.</noscript>',
             filters("Filter by task, section or result", True, True), self._directory(self.contents, True)]
        self.publish(LOG, "My Trial Notes", "Notes stay in this browser on this device. Export a backup before changing browsers "
                     "or clearing site data. Import adds missing entries and keeps your existing notes.", "".join(h))

    def write(self, write, title, out):
        self.write_page, self.title = write, title
        shutil.copytree(self.root / "media", out / "field")
        for name in {r["icon"] for r in self.contents}:
            shutil.copyfile(out / "field" / name, out / "icons" / name)
        self.home()
        for key in self.groups:
            self.section(key)
        for row in self.current:
            self.procedure(row)
        for row in self.contents:
            if row.get("newer"):
                self.procedure(row)
        self.journal()
        References(self).write()
        return self.index
