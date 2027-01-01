"""The Field Guide's lookup pages, comparisons and evidence tables."""
from __future__ import annotations

from collections import defaultdict
from typing import TYPE_CHECKING

from field_html import (ARCHIVE, LOG, SKILLS, art, command, facts, filters, gallery, heading, link,
                        paragraphs, part, prose, sprite, table)
from views import esc, slugify

if TYPE_CHECKING:
    from fieldguide import FieldGuide


class References:
    def __init__(self, book: FieldGuide):
        self.book = book

    def controls(self):
        d = self.book.read("controls")
        h = ['<div class="fg-warning">Avoid holding H over Draconic Crystals in BC27. The demonstration can crash '
             'the game. Sneak and tap H to browse the hint journal. Holding H while sneaking clears it.</div>',
             facts(d["facts"]),
             '<h2 id="marks">Reading a Station</h2><p>Rest the crosshair on a station within reach. Look beside '
             'the target for a mark. A brass mark tells you what to check before trying again.</p>']
        for pos, (icon, name, body, example) in enumerate(d["marks"]):
            if pos == 5:
                h += ['<h3>At the Quern</h3>', facts(d["example"]), self.book.item("G020"),
                      '<h2 id="conditions">When a Station Refuses</h2>']
            related = self.book.item(example) if example else ""
            h.append(f'<div class="fg-mark">{sprite(icon, 38)}<div><strong>{esc(name)}</strong>'
                     f'<p>{esc(body)} {related}</p></div></div>')
        h += ['<h2>Find a Clue</h2><dl class="fg-pairs">']
        for clue, key in d["clues"]:
            h.append(f'<div><dt>{esc(clue)}</dt><dd>{self.book.item(key)}</dd></div>')
        h += ['</dl>', link("field-rhythm", "Practise Hand Timing →")]
        self.book.publish("field-controls", d["title"], d["intro"], "".join(h))

    @staticmethod
    def timing_practice(patterns):
        choices = []
        for pattern in patterns:
            gaps = " ".join(map(str, pattern["gaps"]))
            selected = " selected" if pattern["name"] == "Crank" else ""
            choices.append(f'<option value="{gaps}" data-feel="{esc(pattern["feel"])}"{selected}>'
                           f'{esc(pattern["name"])} · {esc(pattern["use"])}</option>')
        return (f'<section id="try" data-timing hidden><h2>Try Five Taps</h2>'
                '<p>Tap once to begin, then tap each time the rings meet. You can also focus the dial and press Space. '
                'Compare the same five strokes at three skill levels.</p>'
                '<div class="fg-instrument"><button type="button" data-strike aria-label="Tap the dial" '
                'aria-describedby="beat-plan"><span data-ring></span><strong>Start</strong></button>'
                '<div class="fg-meter"><div class="fg-controls"><select aria-label="Tool rhythm" data-tool>'
                + "".join(choices) + '</select><button type="button" data-restart>Reset</button></div>'
                '<p id="beat-plan"></p><output data-beat aria-live="polite"></output>'
                '<div class="fg-counts" aria-label="Estimated work by skill level">'
                + "".join(f'<div><span>Level {level}</span><strong data-level="{level}">0</strong></div>'
                          for level in (1, 30, 60)) + '</div>'
                '<p class="fg-observed" data-gaps></p></div></div>'
                '<p class="meta">Practice estimate in work units at a 12-tick tempo. The browser rounds each gap to the '
                'nearest tick at 20 ticks per second. Server timing and hunger can change the result in play.</p></section>')

    def rhythm(self):
        sections = self.book.read("rhythm")
        sections[0]["wide"] = sections[1]["wide"] = True
        card = self.book.read("controls")["card"]
        body = self.timing_practice(sections[1]["patterns"])
        body += "".join(part(data, key) for data, key in zip(sections, ("ring", "rhythms", "quern")))
        body += ('<h2>Finding the Swing</h2>' + paragraphs([card["prompt"], card["setup"]]) +
                 self.book.connections(["G020", "G038", "G053", "G160"]) +
                 self.book.results_links(["timing", "quern-trials", "wheel-rhythm"]))
        self.book.publish("field-rhythm", "Hand Timing", "Practise the closing ring, then compare five taps at the quern.", body)

    def cutting(self):
        d = self.book.read("cutting")
        h = [self.book.connections(["G021", "G023"]), part(d["start"], "read"), part(d["technique"], "grain"),
             '<h2>Stone and Knife Patterns</h2>', filters("Find a part or material")]
        for group in d["tools"]:
            h.append(f'<section data-cluster><h3>{esc(group["heading"])}</h3><p>{esc(group["intro"])}</p>')
            for item in group["items"]:
                name = f'{group["kind"]} · {item["name"]}'
                props = item["properties"]
                numbers = [(k, v) for k, v in props if isinstance(v, int)]
                text = [(k, v) for k, v in props if not isinstance(v, int)]
                anchor = slugify(name)
                h.append(f'<div class="fg-pattern" data-match id="{anchor}">{art(item["img"])}'
                         f'<div><h3><a href="#{anchor}">{esc(name)}</a></h3>{facts(text)}'
                         + table([[k for k, _ in numbers], [v for _, v in numbers]], name) + '</div></div>')
            h.append(paragraphs([group.get("note")]) + '</section>')
        self.book.publish("field-cutting", "Cutting Patterns", "Keep the solid squares. Clear every cross. Dots are empty space.", "".join(h))

    def skills(self):
        skills = self.book.read("skills")
        h = [part(self.book.read("learning"), "foundation"),
             '<h2>Training, Level Bonuses and Perks</h2><p>These BC27 examples show the effects of one bonus at a time. '
             'The Ledger shows your current bonuses. Perks apply only when you have chosen them.</p>',
             filters("Find a skill, perk or activity")]
        articles = {p["t"]: p["s"] for p in self.book.site.pages if p["k"] == "skill"}
        for s in skills:
            slug = slugify(s["name"])
            h.append(f'<details id="{slug}" data-match><summary>{esc(s["name"])}</summary>'
                     f'<p><strong>Practice</strong> · {esc(s["how"])}</p>')
            if s["name"] in articles:
                h.append(link(articles[s["name"]], f'{s["name"]} Perks by Level →'))
            if s.get("foundation") and s["foundation"] != "—":
                h.append(f'<p><strong>Foundation</strong> · {esc(s["foundation"])}</p>')
            h.append(self.book.connections(s.get("guides", [])))
            if s.get("bonuses"):
                h.append(table([["Effect", "Basis", "Level 1", "Level 30", "Level 60", "Level 99", "Reading"],
                                *s["bonuses"]], s["name"]))
            h.extend(self.perk(p) for p in s.get("perks", []))
            h.append("</details>")
        for p in self.book.read("extra-perks"):
            h.append(f'<details id="perk-{slugify(p["name"])}" data-match><summary>{esc(p["skill"])} · '
                     f'{esc(p["name"])}</summary>{self.perk(p)}</details>')
        self.book.publish(SKILLS, "Character Skills", "Choose a skill to see what trains it and which bonuses affect your work.", "".join(h))

    def perk(self, item: dict) -> str:
        need = item.get("needs")
        text = f'<p>Requires {esc(need)}.</p>' if need and need != "—" else ""
        return (f'<h3>{esc(item["name"])} · {esc(item["level"])}</h3><p>{esc(item.get("branch"))}</p>'
                + paragraphs([item["effect"]]) + text + self.book.connections(item.get("guides", [])))

    def comparisons(self):
        index = []
        for slug, d in self.book.drills.items():
            links = self.book.connections(d["guides"])
            index.append(f'<tr data-match><td>{link(slug,d["heading"])}</td><td>{links}</td></tr>')
            h = [links, self.book.ledger_links(*d["guides"]), gallery(d.get("figures", []))]
            for block in d["blocks"]:
                if "heading" in block:
                    h.append(f'<h2>{esc(block["heading"])}</h2>')
                if "table" in block:
                    h.append(table(block["table"], d["heading"]))
                if "facts" in block:
                    h.append(facts(block["facts"]))
                if "prose" in block:
                    h.append(paragraphs([block["prose"]]))
            h.append(self.book.results_for(d["guides"]))
            self.book.publish(slug, d["heading"], d["intro"], "".join(h), "BC27 Comparison",
                              ("field-comparisons", "Measured Comparisons"), "BC27")
        body = (filters("Find an action or comparison") + '<div class="tw"><table class="wt fg-table">'
                '<thead><tr><th>Experiment</th><th>Try It At</th></tr></thead>'
                f'<tbody>{"".join(index)}</tbody></table></div>')
        self.book.publish("field-comparisons", "Measured Comparisons",
                          "Change a tool, a skill or the surroundings. These BC27 trials show how the result changes.", body)

    def register(self):
        groups = defaultdict(list)
        for key, data in self.book.results.items():
            slug, title, version = data["slug"], data["title"], data["edition"]
            def cell(i, value):
                if data.get("guide") != i or value == "—":
                    return esc(value)
                names = " · ".join(self.book.item(k) for k in value.split())
                if key in {"hand-machines", "machine-stock", "frame-checks"}:
                    return names + self.book.ledger_links(*value.split(), compact=True)
                return names

            toolbar = filters("Filter this table") if len(data["rows"]) > 10 else ""
            content = toolbar + table([data["head"], *data["rows"]], title, cell, True) + paragraphs([data.get("note")])
            if key in {"catalytic-plant", "ritual-cairn", "rite-conditions"}:
                # Shared machine goal, once above the recipes rather than in every row.
                entries = dict.fromkeys(row[data["guide"]] for row in data["rows"])
                content = self.book.ledger_links(*entries) + content
            self.book.publish(slug, title, data.get("intro", ""), content, "Field Results", (ARCHIVE, "Test Results"), version)
            groups[data["section"]].append(f'<tr data-match><td>{link(slug, title)}</td><td>{esc(version)}</td>'
                                           f'<td class="num">{len(data["rows"]):,}</td></tr>')
        sections = [
            '<p>BC27 has 510 distinct server checks across 538 attempts. Of the 248 processes, 112 passed their direct '
            'checks, 20 need another attempt and 116 still need a direct check. A conditional check can stop before '
            'the action finishes.</p><p>The Nightly .7 workbench captures and rule checks are separate. Nightly .8 '
            'layouts, costs and prompts still need to be tried in play. A model shows how the blocks fit together.</p>',
            self.book.results_links(["retest-first", "needs-a-direct-check", "nightly-checks", "failed-checks"]),
            '<h2>Try a Comparison</h2>', self.book.nav([("field-comparisons", "Measured Comparisons"),
                                                       ("field-prompts", "Teaching Cards"), (LOG, "Trial Notes")]),
            filters("Find a table or edition")]
        for name in ("Workshop Reference", "Test Results", "Measurements"):
            sections.append(f'<section data-cluster><h2 id="{slugify(name)}">{name}</h2>'
                            '<div class="tw"><table class="wt fg-table"><thead><tr><th>Table</th><th>Edition</th>'
                            f'<th class="num">Rows</th></tr></thead><tbody>{"".join(groups[name])}</tbody></table></div></section>')
        self.book.publish(ARCHIVE, "Test Results",
                          "Check the edition before comparing results. An installed kit or an opened demonstration confirms only the setup.",
                          "".join(sections))

    def cards(self):
        cards = [("G008", self.book.read("controls")["card"])]
        for key, row in self.book.entries.items():
            cards.extend((key, card) for card in row.get("cards", []))
        h = ['<p>Use the setup commands only in a disposable test world with permission. They can replace nearby '
             'blocks, change conditions and add items. In survival, look at the target and tap H. Record the '
             'first prompt before trying the action.</p>', filters("Find a hint, object or command")]
        for key, card in sorted(cards, key=lambda pair: self.book.label(pair[0])):
            h.append(f'<section class="fg-prompt" id="{slugify(card["id"])}" data-match>'
                     f'<h3>{self.book.item(key)}</h3>{paragraphs([card["prompt"]])}{command(card["setup"])}</section>')
        self.book.publish("field-prompts", "Teaching Cards", "Find the Nightly .8 prompt for a station or situation. "
                          "A linked BC27 walkthrough describes that edition’s controls.", "".join(h), edition="Nightly .8")

    def write(self):
        self.controls()
        self.rhythm()
        self.cutting()
        self.skills()
        self.comparisons()
        self.register()
        self.cards()
