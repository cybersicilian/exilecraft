"""Player and reference guide boundaries. Run with python3 tools/wiki/test_player.py."""
import unittest
from unittest.mock import patch

import build
import layout
import player_content
import player_tables
from advancements import Atlas
from player_text import gameplay_text
from views import Site


class PlayerWikiTests(unittest.TestCase):
    def test_power_readings_keep_link_targets_and_raw_evidence(self):
        from sitegen import player_page

        raw = '<a href="minecraft-comparator.html" title="Comparator Signal">The lever cut the comparator signal.</a>'
        shown = '<a href="minecraft-comparator.html" title="Output Signal">The lever cut the output signal.</a>'
        self.assertEqual(player_page(raw), shown)
        self.assertEqual(player_page(shown), shown)
        self.assertEqual(player_page('<img src="redstone.png" alt="Redstone Dust">'),
                         '<img src="redstone.png" alt="Cinnabar Dust">')

    def test_imported_wiring_instructions_before_linking(self):
        from player_text import lookup_label, player_line
        for raw, expected in (
            ("A redstone signal", "A signal"), ("a cinnabar pulse", "a signal pulse"),
            ("Cinnabar Dust", "Cinnabar Dust"), ("comparator signal", "output signal"),
            ("Select the Train Track then place the Observer nearby",
             "Select the Train Track then place the Train Observer nearby"),
            ("A comparator can be used to read the current battery level", ""),
        ):
            self.assertEqual(player_line(raw), expected)
        for dial in ("Stressometer", "Speedometer"):
            self.assertIn("Extract", player_line(f"Comparators can emit signals relative to the {dial}"))
        self.assertEqual(lookup_label("minecraft:comparator", "Signal Comparator"), "Check a Storage Level")
        self.assertEqual(lookup_label("create:content_observer", "Smart Observer"), "Smart Observer")

    def test_guide_references_keep_only_named_survivors(self):
        items = [{"id": "q:crate", "change": "keep", "act": 1, "station": "create:mechanical_press"},
                 {"id": "q:replaced", "change": "merge"}, {"id": "q:unused", "change": "keep"},
                 {"id": "q:hidden", "change": "hide"}, {"id": "q:removed", "change": "cut"}]
        rows = build.guide_ledger_rows(items, "q", {"q:crate", "q:replaced", "q:hidden", "q:removed"})
        self.assertEqual(list(rows), [{"item": "q:crate", "_family": "q", "act": "1",
                                       "change": "keep", "station": "create:mechanical_press"}])

    def test_editorial_notes_stay_out_of_requirements(self):
        for suffix in (" (Ian, 28 Nov 2026)", " (Ian, 2026-11-28)", " (#1234)"):
            self.assertEqual(gameplay_text("Steel anvil" + suffix), "Steel anvil")
        self.assertEqual(gameplay_text("Crafted at the mill (Act 3)"), "Crafted at the mill (Act 3)")
        self.assertEqual(gameplay_text("Design call for Ian: add a recipe"), "")
        self.assertEqual(gameplay_text("Planned for the next release"), "")
        self.assertEqual(gameplay_text("Iron (was an emerald)"), "Iron")
        self.assertEqual(gameplay_text("A photo stamps the room it was taken in"), "A photo stamps the room it was taken in")

    def test_public_guides_do_not_depend_on_editorial_copy(self):
        with patch.object(build, "W", build.Wiki()), patch.object(build, "TITLE_MAP", {}):
            build.W.page("set", t="Apotheosis (default)", slug="apotheosis-default")
            build.W.page("mod", t="Apotheosis", slug="apotheosis")
            build.W.page("vise", t="Gunsmith's Vise", slug="gunsmith-s-vise")
            build.W.page("person", t="Gunsmith", slug="gunsmith")
            guides = build.guides(None, False)
            pages = {g["s"]: g["html"] for g in guides}
            self.assertIn("href='#apotheosis'", pages["guide-gear"])
            self.assertIn("Sigil of Socketing", pages["guide-gear"])
            self.assertIn("href='#gunsmith-s-vise'>gunsmith’s vise", pages["guide-gear"])
            self.assertNotIn("href='#gunsmith'", pages["guide-gear"])
            self.assertIn("crafting stump", pages["guide-gear"])
            for station in ("Tinker Station", "smithing table"):
                self.assertNotIn(station, " ".join(pages.values()))
            self.assertNotIn("ledger-design-calls", pages)
            self.assertFalse(any("Ian" in body or "design document" in body for body in pages.values()))
            self.assertTrue(all(g["html"] or g["gen"] for g in guides))

    def test_spellbuilding_reads_the_live_parts_and_focus_stats(self):
        site = Site({"meta": {"reference": False}, "pages": [], "guides": []}, lambda spec: None)
        diagrams = player_tables.insert_tables(site, "<p>{{wand-parts}}</p>")
        self.assertEqual(diagrams.count('<svg '), 3)
        self.assertIn('aria-label="Focus Crystal. Keep row 1 columns 4, 5.', diagrams)
        self.assertIn("Wand Binding", diagrams)
        self.assertIn("Wand Shaft", diagrams)
        self.assertIn('viewBox="0 0 16 16"', diagrams)
        self.assertIn('viewBox="0 0 8 8"', diagrams)
        table = player_tables.insert_tables(site, "<p>{{focus-crystals}}</p>")
        self.assertIn('Starglass</th><td>3</td><td>1</td><td>Lightning, Evocation</td>', table)
        self.assertIn('Shardglass</th><td>4</td><td>1</td><td>Ice, Nature, Holy</td>', table)
        self.assertIn('Choir Prism</th><td>5</td><td>3</td>', table)

    def test_spell_editor_explains_every_recipe_glyph(self):
        glyphs = player_tables.read(player_tables.ROOT / "tools/wiki/player/glyphs.json")
        language = player_tables.read(player_tables.resources("exile_core") / "assets/exile_core/lang/en_us.json")
        prefix = "exile_core.spell_page.word."
        actions = {key.removeprefix(prefix): action for key, action in language.items() if key.startswith(prefix)}
        self.assertEqual(set(actions), {key.replace(":", ".") for key in glyphs})
        self.assertTrue(all(action.strip() for action in actions.values()))
        self.assertEqual(actions["ars_nouveau.glyph_projectile"], "Fire a bolt")
        self.assertEqual(actions["ars_nouveau.glyph_harm"], "Deal damage")
        filters = {key for key, glyph in glyphs.items() if glyph["role"] == "Filter"}
        self.assertEqual(filters, {key for key in glyphs if ":glyph_filter_" in key})
        self.assertEqual(actions["not_enough_glyphs.glyph_filter_dark"], "In darkness only")
        pairs = "exile_core.spell_page.pair."
        for key, action in language.items():
            if key.startswith(pairs):
                namespace, glyph, source, augment = key.removeprefix(pairs).split(".")
                self.assertIn(f"{namespace}:{glyph}", glyphs)
                self.assertEqual(glyphs[f"{source}:{augment}"]["role"], "Augment")
                self.assertTrue(action.strip())

    def test_glyph_recipes_cover_all_books_and_craftable_inputs(self):
        data = {"meta": {"reference": False}, "pages": [], "guides": [], "items": {},
                "tags": {"irons_spellbooks:evocation_focus": ["create:brass_sheet", "exile_frontier:bell_shard"]}}
        site = Site(data, lambda spec: None)
        body = player_tables.glyph_recipes(site)
        first, second, third = body.split("<h2>")[1:]
        self.assertEqual([part.count('scope="row"') for part in (first, second, third)], [55, 39, 24])
        self.assertIn("Filter all 118 entries", body)
        self.assertIn('data-rows=""', body)
        self.assertIn("Projectile<br>", first)
        self.assertIn('arrow rack, <button', first)
        self.assertIn('data-tag="minecraft:arrows"', first)
        self.assertIn('>Any Arrow</strong>', first)
        self.assertIn('Harm<br><span class="sub">Act 3 · Evocation', first)
        self.assertIn('earth essence, <span class="part-qty">2 ×</span>', first)
        self.assertIn('data-tag="c:ingots/iron"', first)
        self.assertIn('>Any Iron Ingot</strong>', first)
        self.assertIn('flint, <button', first)
        self.assertIn('data-tag="irons_spellbooks:evocation_focus"', first)
        self.assertIn('>Any Evocation Focus Ingredient</strong><span class="tag-size">2</span>', first)
        import json
        choices = [json.loads(raw) for _, raw in site.ingredients.bundles.values()]
        evocation = next(row for row in choices if row[2][0][0] == "irons_spellbooks:evocation_focus")
        self.assertEqual({row[0] for row in evocation[0]}, {"create:brass_sheet", "exile_frontier:bell_shard"})
        self.assertIn("Conjure Magelight", first)
        self.assertIn("lantern, sunwort bloom", first)
        self.assertRegex(first, r'data-amount="2 ×" data-tag="c:gems/source"[^>]*><strong>Any Source Gem</strong>'
                                r'[^<]*(?:<span class="tag-size">\d+</span>)?</button>, resonium dust')
        self.assertNotIn("Block of Redstone", body)
        self.assertNotIn('data-tag="c:storage_blocks/redstone"', body)
        self.assertIn('data-tag="exile_core:cordage"', body)
        self.assertIn('>Any Cordage</strong>', body)
        self.assertIn("Effect · Base cost 25", first)
        for role, count in [("Form", 12), ("Effect", 77), ("Filter", 16), ("Augment", 13)]:
            self.assertEqual(body.count(f"{role} · Base cost "), count)
        self.assertIn('data-tag="minecraft:arrows"', second)
        self.assertIn('</button>, wilden spike', second)
        self.assertIn("millstone", second)
        self.assertIn("2 × tinkers anvil", second)
        self.assertIn("mason table", third)
        self.assertIn("Homing Projectile", body)
        self.assertIn("Redirect Placement", body)

    def test_reference_preserves_design_notes(self):
        doc = build.Doc(build.HERE / build.CONF["design_src"])
        guides = {g["s"]: g for g in build.reference_guides(doc)}
        self.assertIn("Gear rule:", guides["guide-gear"]["html"])
        self.assertIn("ledger-design-calls", guides)

    def test_spellbuilding_guides_link_both_ways_and_render_the_live_tables(self):
        with patch.object(build, "W", build.Wiki()), patch.object(build, "TITLE_MAP", {}):
            guides = [g for g in build.guides(None, False)
                      if g["s"] in ("guide-magic", "guide-spellbuilding", "guide-wand-decks", "guide-glyph-recipes",
                                    "guide-rune-power", "guide-signal-wiring")]
            data = {"meta": {"reference": False}, "pages": [], "guides": guides, "items": {}}
            site = Site(data, lambda spec: None)
            player_content.connect(site, Atlas(site))
            bodies = {g["s"]: layout.view_guide(site, g) for g in guides}
            self.assertIn("guide-spellbuilding.html", bodies["guide-magic"])
            self.assertIn("guide-wand-decks.html", bodies["guide-spellbuilding"])
            self.assertIn("guide-spellbuilding.html", bodies["guide-wand-decks"])
            self.assertIn("Harm Bolt", bodies["guide-spellbuilding"])
            self.assertIn("Read Spell Order", bodies["guide-spellbuilding"])
            self.assertIn("Move Amplify after Harm", bodies["guide-spellbuilding"])
            self.assertIn("guide-glyph-recipes.html", bodies["guide-spellbuilding"])
            self.assertIn("guide-spellbuilding.html", bodies["guide-glyph-recipes"])
            self.assertNotIn("{{", bodies["guide-glyph-recipes"])
            self.assertIn("Starglass</th>", bodies["guide-wand-decks"])
            self.assertNotIn("{{", bodies["guide-wand-decks"])
            self.assertIn("Make a Spell Decide", bodies["guide-spellbuilding"])
            for phrase in ("Try Spell Flights", "Share an Inscription", "F6", "Dragonfly", "Black Sun",
                           "Winter’s Return", "Fireworks", "Thunderloom", "Will-o’-the-Wisp", "Dormant",
                           "E1-BJAES-ANAES-ANSQ6-9HJBJ-SB2BG-JACAE-ZJ9DH-A"):
                self.assertIn(phrase, bodies["guide-spellbuilding"])
            self.assertIn("guide-rune-power.html", bodies["guide-spellbuilding"])
            power = bodies["guide-rune-power"]
            self.assertIn("guide-spellbuilding.html", power)
            self.assertIn("guide-signal-wiring.html", power)
            self.assertIn("Signal Links", power)
            self.assertIn("directly under Store", power)
            for phrase in ("Hydroangeas", "Gourmaryllis", "Conduit Binder", "Resonance Distributor",
                           "Conservation", "Livingrock", "Abundance", "Fluix", "Manasteel", "Cobalt",
                           "Resonance Reclaimer", "Petal Apothecary", "Blood Altar", "Emergency"):
                self.assertIn(phrase, power)
            self.assertNotIn("{{", power)
            spellbook = bodies["guide-spellbuilding"]
            for phrase in ("2 m east", "36 Resonance", "46/450", "Train Arcana and Channeling"):
                self.assertIn(phrase, spellbook)
            for stale in ("Only spells spend", "directly underneath it", "one step east of the top-right"):
                self.assertNotIn(stale, spellbook)
            decks = bodies["guide-wand-decks"]
            for phrase in ("Check a Spell Against Your Wand", "Adept Focus", "Mage Conduit", "Familiar Inscription",
                           "Upgrade Wand", "3 power", "9 complexity", "3 parallel", "Machine Gun", "Summoner"):
                self.assertIn(phrase, decks)
            for phrase in ("Choose What to Test", "Build a Working Deck", "When Ripe Crop", "Is Not Powered",
                           "Growing Crop", "Seek Foe", "When Wet", "Repeat Ripe Crop", "Nature-tuned"):
                self.assertIn(phrase, decks)
            self.assertNotIn("16 blocks each way", decks)
            topics = {g["s"]: g["topics"] for g in guides}
            for phrase in ("logic card", "when ripe crop", "growing crop", "is not powered", "seek foe", "when wet"):
                self.assertIn(phrase, topics["guide-wand-decks"])
            for phrase in ("priority", "hydroangeas", "gourmaryllis", "conduit", "blackstone"):
                self.assertIn(phrase, topics["guide-rune-power"])
            for phrase in ("wand capacity", "complexity", "parallel", "sockets"):
                self.assertIn(phrase, topics["guide-wand-decks"])
            for phrase in ("spellforging", "resonance rune", "spell flights", "inscription", "recall"):
                self.assertIn(phrase, topics["guide-spellbuilding"])

    def test_map_omits_pending_steps_and_links(self):
        atlas = Atlas(Site({"meta": {"reference": False}, "pages": [], "guides": []}, lambda spec: None))
        reference = Atlas(Site({"meta": {"reference": True}, "pages": [], "guides": []}, lambda spec: None))
        self.assertEqual(set(reference.nodes) - set(atlas.nodes), atlas.pending)
        for rid in atlas.pending:
            self.assertNotIn(rid, atlas.next)
            self.assertNotIn(rid, atlas.roots)

    def test_each_act_has_its_own_rendered_icon(self):
        from icons import render

        wiki = build.Wiki()
        with (patch.object(build, "W", wiki), patch.object(build, "ALL_ROOTS", []),
              patch.object(build, "ACT_NAMES", {}), patch.object(build, "TITLE_MAP", {})):
            for key in build.CONF["act_icons"].values():
                ns, name = key.split(":")
                assets = build.ROOT / build.MODS[ns]["dir"] / "src/main/resources/assets"
                wiki.tex[key] = assets / ns / "textures" / (name + ".png")
            build.read_player_progression()
            build.assign_slugs()
            data = build.export()
            data.update(meta={"reference": False}, guides=[])
            images = {key: path.read_bytes() for key, path in wiki.tex.items() if key in wiki.used_tex}
            site = Site(data, lambda spec: spec["i"].split("/")[-1] + ".png" if spec else None)
            index = site.listing(site.acts)
            progression = layout.progression_table(site)
            home = layout.view_main(site, 0)
            rendered = set()
            for act in site.acts:
                sprite = act["sp"]
                image = render(sprite, images, {})
                self.assertTrue(image, act["t"])
                rendered.add(image)
                source = f'src="icons/{site.icon(sprite)}"'
                self.assertIn(source, site.infobox(act, lambda _: None))
                self.assertIn(source, index)
                self.assertIn(source, progression)
                self.assertIn(source, home)
            self.assertEqual(len(rendered), len(site.acts))

    def test_player_ladder_only_links_existing_bosses(self):
        wiki = build.Wiki()
        wiki.item_page("exile_frontier:tolling_ring", "boss")
        resources = build.ROOT / "mods/exile-frontier/src/main/resources"
        with (patch.object(build, "W", wiki), patch.object(build, "ALL_ROOTS", [("frontier", resources)]),
              patch.object(build, "ACT_NAMES", {}), patch.object(build, "TITLE_MAP", {})):
            build.read_player_progression()
            build.assign_slugs()
            data = build.export()
            data["guides"] = build.guides(None, False)
            data["meta"] = {"reference": False}
            site = Site(data, lambda spec: None)
            bodies = {g["s"]: layout.view_guide(site, g) for g in data["guides"]}
            self.assertIn("tolling-ring.html", bodies["guide-boss-ladder"])
            self.assertNotIn("ooze-regent.html", bodies["guide-boss-ladder"])
            self.assertIn("Lodestar", bodies["guide-progression"])
            self.assertNotIn("Ian", bodies["guide-progression"])
            self.assertEqual(len(site.acts), 11)
            mender = site.by_title["mender"]
            self.assertEqual(dict(mender["ib"])["Room"], "Bedroom")


if __name__ == "__main__":
    unittest.main()
