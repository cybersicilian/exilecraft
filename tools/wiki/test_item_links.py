"""Exercise the actual static, filtered and advancement reference paths."""
import json
import re
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import build
from paging import illustrate_rows, write_rows
from step_recipes import StepRecipes
from views import Site


def fixture():
    titles = {"Book and Quill": "item", "Glass Bottle": "item", "Water Bucket": "item", "Snow Block": "block",
              "Empty Focus": "item", "Gaia Pylon": "block", "Resonant Pixie Dust": "item", "The Nether": "biome",
              "Nether Star": "item", "Flint": "item", "Gate": "block", "Gold Block": "block", "Quick": "potion",
              "Ice": "block", "Iron": "material", "Life Flask": "potion", "Deep": "potion"}
    rows = []
    for title, kind in titles.items():
        slug = title.lower().replace(" ", "-")
        rows.append(dict(t=title, s=slug, k=kind, id="test:" + slug, sp={"i": slug}))
    rows.extend([dict(t="Ring", s="ring-a", k="block"), dict(t="Ring", s="ring-b", k="item"),
                 dict(t="Iron", s="iron-finish", k="potion"),
                 dict(t="Loose", s="loose", k="block", var=[["mod:loose_rock", "Loose Rock", 1]])])
    next(r for r in rows if r["t"] == "Life Flask")["brews"] = {"Life Flask I": "bottle-one", "Life Flask II": "bottle-two"}
    items = {"minecraft:iron_ingot": {"s": "iron", "t": "Iron Ingot", "sp": {"i": "ingot"}},
             "mod:gold": {"t": "Pink Gold Block"}, "mod:loose_rock": {"t": "Loose Rock", "s": "loose", "sp": {"i": "rock"}}}
    return Site(dict(meta={}, pages=rows, guides=[], items=items, tags={}, recipes=[], tools=[]),
                lambda spec: spec["i"] + ".png" if spec else None)


class ItemLinkTests(unittest.TestCase):
    def setUp(self):
        self.site = fixture()
        self.links = self.site.references

    def test_starting_supplies_resolve_to_exact_stacks_not_alphabetical_order(self):
        site = fixture()
        site.w["guides"] = [{"s": "guide-character"}]
        for slug, name in (("wheat", "Wheat"), ("wheat_seeds", "Wheat Seeds"),
                           ("cabbage_seeds", "Cabbage Seeds"), ("torch", "Torch"), ("bandage", "Bandage")):
            rid = "minecraft:" + slug if slug != "bandage" else "exile_core:bandage"
            site.pages.append(dict(s=slug, id=rid, t=name, sp={"i": slug}, k="item"))
        site.pages.append(dict(s="homesteader", t="Homesteader", k="background"))
        table = [
            ("Homesteader", "wheat and cabbage seeds", ["minecraft:cabbage_seeds", "minecraft:wheat_seeds"]),
            (None, "wheat", ["minecraft:wheat"]),
        ]
        with patch("item_links.starting_supplies", return_value=table):
            link = site.references
        row = link("<td>wheat and cabbage seeds</td><td>wheat</td>", "guide-character.html")
        self.assertEqual(re.findall(r'href="(.*?)"', row), ["wheat_seeds.html", "cabbage_seeds.html", "wheat.html"])
        self.assertIn('href="wheat_seeds.html"', link("You start with wheat and cabbage seeds.", "homesteader.html"))
        self.assertNotIn("wheat_seeds.html", link("Use wheat.", "other.html"))
        self.assertIn("torch.html", link("Take two torches.", "other.html"))
        self.assertNotIn("torch.html", link("Take two torchs.", "other.html"))
        self.assertEqual(link("Apply 2 bandages and 2 bandages.", "other.html").count("bandage.html"), 2)

    def test_replacements_get_sprites_without_needing_a_recipe(self):
        from reference_context import replaced_references
        rid = "minecraft:dispenser"
        site = fixture()
        ledger = {rid: (0, rid), "minecraft:piston": (1, "minecraft:piston"), "test:unrelated": (2, "test:unrelated")}
        for key in replaced_references(set(ledger)):
            title = key.split(":")[1].title()
            site.w["items"][key] = {"t": title, "sp": {"i": title.lower()}}
        self.assertNotIn("test:unrelated", site.w["items"])
        site.w["equivalents"] = ledger
        text = "Use a dispenser. Watch for dispensers, pistons and TNT."
        linked = site.references(text, "skill-trapfinding.html")
        self.assertEqual(linked.count('href="removed-content.html#equivalent-minecraft:dispenser"'), 2)
        self.assertEqual(linked.count('src="icons/dispenser.png"'), 2)
        self.assertIn('href="removed-content.html#equivalent-minecraft:piston"', linked)
        self.assertEqual(site.references(text, "another.html"), text)

    def test_old_signal_terms_resolve_by_context_even_with_namesakes(self):
        site = fixture()
        for rid, slug, name in [("botania:mana_detector", "detector", "Resonance Detector"),
                                ("create:redstone_link", "link", "Signal Link"),
                                ("ars_nouveau:redstone_relay", "magic", "Signal Relay"),
                                ("computercraft:redstone_relay", "wired", "Signal Relay")]:
            site.pages.append(dict(id=rid, s=slug, t=name, k="block", sp={"i": slug}))
        link = site.references
        self.assertIn('href="detector.html"', link("Place a Mana Detector.", "adv-exile_frontier-first_spark-mana_clock"))
        self.assertEqual(link("Use Signal Links or a Redstone Link Receiver.", "linked-controller").count('href="link.html"'), 2)
        self.assertIn('href="wired.html"', link("Signal Relay", "cc-tweaked"))
        self.assertEqual(link("Signal Relay", "another.html"), "Signal Relay")

    def test_signal_and_filter_bookmarks_keep_named_targets(self):
        from recipe_chain import moved_pages
        moved = dict(moved_pages())
        for old, target in [("redstone-torch--uses--p2", "signal-torch--uses--p2"),
                            ("mana-detector", "resonance-detector"), ("list-filter", "filter"),
                            ("attribute-filter", "filter"), ("mimic-scroll", "routing-filter")]:
            self.assertEqual(moved[old], target)
            self.assertNotIn(target, moved)

    def test_perk_requirements_preserve_hidden_ids_and_avoid_namesakes(self):
        site = fixture()
        for slug, rid, name in [("horn", "minecraft:goat_horn", "Goat Horn"),
                                ("reagent", "mod:horn", "Goat Horn"),
                                ("wheel", "exile_tinkers:lapidary_wheel", "Lapidary Wheel")]:
            site.pages.append(dict(s=slug, id=rid, k="item", t=name, sp={"i": slug}))
        rid = "minecraft:grindstone"
        site.w["items"][rid] = {"t": "Grindstone", "sp": {"i": "wheel-block"}}
        site.row_links[rid] = "removed-content.html#equivalent-" + rid
        link = site.references
        step = link("Use a wheel, grindstone or stonecutter. Use a grindstone.", "skill-gemcutting.html")
        self.assertEqual(step.count('href="removed-content.html#equivalent-minecraft:grindstone"'), 2)
        self.assertEqual(step.count("wheel-block.png"), 2)
        self.assertIn('href="wheel.html"', step)
        self.assertNotIn("wheel.html", link("a wheel of cheese", "skill-cooking.html"))
        self.assertIn('href="horn.html"', link("Blow a goat horn.", "skill-summoning.html"))
        self.assertNotIn("horn.html", link("a goat horn", "other.html"))
        self.assertNotIn("removed-content", link("grindstone", "other.html"))

    def test_perk_families_and_materials_keep_their_meaning(self):
        site = fixture()
        for slug, name, rid in [("energy-wire", "Energy Wire", "exile_core:wire_bundle"),
                                ("leather", "Leather", "minecraft:leather"),
                                ("stick", "Stick", "minecraft:stick")]:
            site.pages.append(dict(s=slug, id=rid, k="item", t=name, sp={"i": slug}))
        site.pages.append(dict(s="energy-wire-core", t="Energy Wire", k="item",
                               var=[["exile_core:red_wire", "Red Energy Wire", 3]], sp={"i": "wire"}))
        link = site.references
        wire = link("a spare energy wire", "skill-engineering.html")
        self.assertIn('href="energy-wire-core.html"', wire)
        self.assertNotIn('href="energy-wire.html"', wire)
        self.assertNotIn("energy-wire-core.html", link("Energy Wire", "other.html"))
        cloth = link("one leather, worn leather armour and leather gear", "skill-tailoring.html")
        self.assertEqual(cloth.count('href="leather.html"'), 1)
        self.assertIn("worn leather armour and leather gear", cloth)
        self.assertIn('href="stick.html"', link("stick and off-hand string", "skill-recovery.html"))
        self.assertNotIn("stick.html", link("stick a flag by a charge", "skill-bomb-squad.html"))

    def test_perk_names_are_neither_stations_nor_items(self):
        from wiki_stations import StationMentions
        self.site.w["recipes"] = [{"st": "Smoker"}]
        stations = StationMentions(self.site)
        title = ('<div class="perk-heading"><img alt=""><div id="perk-smoker"><strong>Smoker</strong>'
                 '<div class="perk-meta"><span>Level 15</span></div></div></div>')
        body = stations(title + "<p>Use a Smoker.</p>", "skill-husbandry.html")
        self.assertTrue(body.startswith(title))
        self.assertEqual(body.count('class="station-link"'), 1)
        self.assertIn('>Smoker</a>.', body)

    def test_commands_and_materials_do_not_link_to_namesake_objects(self):
        from item_links import ItemLinks
        for name in ("Dress", "Scoop", "Fuse", "Hide", "Saddle", "Drain", "Track", "Stick", "Chisel",
                     "Movement", "Clear Glass", "Cut Stone", "Rose", "Pump", "Sling", "Display", "Shielded"):
            slug = name.lower().replace(" ", "-")
            self.site.pages.append(dict(t=name, s=slug, k="item", id="test:" + slug, sp={"i": slug}))
        link = ItemLinks(self.site)
        for text in ("Dress a block.", "Scoop lava.", "Fuse a table.", "Hide or reveal it.", "Saddle it.",
                     "Drain charge.", "Track the weather.", "Stick a note to it.", "Chisel four blocks.",
                     "Movement controls.", "Cut stone at a station.", "A cut stone in a case.",
                     "Mix rose gold.", "Pump water.", "Sling the carcass.", "Display new things.",
                     "A shielded or missed blow."):
            with self.subTest(text=text):
                self.assertEqual(link(text), text)
        self.assertIn('href="stick.html"', link("Use a stick to check the water."))
        self.assertIn('href="stick.html"', link("Fit 2 sticks to 4 planks."))
        self.assertEqual(link("Sticks to its target."), "Sticks to its target.")
        self.assertIn('href="chisel.html"', link("Use a chisel six times."))
        for name in ("Scoop", "Dress", "Sling", "Chisel", "Stick"):
            self.assertIn(f'href="{name.lower()}.html"', link("Use a " + name + "."))

    def test_skill_objects_distinguish_namesakes_and_verbs(self):
        from item_links import ItemLinks
        for name, rid in [("Photograph", "exposure:photograph"), ("Photo", "meadow:photo"),
                          ("Lead", "minecraft:lead"), ("Map", "minecraft:filled_map"), ("Empty Map", "minecraft:map"),
                          ("Map", "other:map"), ("Resonance Coil", "exile_core:resonance_coil"),
                          ("Coil", "species:coil"), ("Chisel", "exile_tinkers:chisel")]:
            self.site.pages.append(dict(t=name, s=rid.replace(":", "-"), k="item", id=rid, sp={"i": rid[1:]}))
        link = ItemLinks(self.site)
        for page, phrase, slug in [
            ("photography", "Send a photo to an ally.", "exposure-photograph"),
            ("engineering", "Use the map.", "minecraft-map"),
            ("getting-lost", "Carry a map.", "minecraft-filled_map"),
            ("arcana", "Draw power from a coil.", "exile_core-resonance_coil"),
            ("riding", "Each link takes one lead.", "minecraft-lead"),
            ("masonry", "chisel or flint", "exile_tinkers-chisel"),
        ]:
            self.assertIn(f'href="{slug}.html"', link(phrase, f"skill-{page}.html"))
        self.assertEqual(link("lead three mounts", "skill-riding.html"), "lead three mounts")
        self.assertEqual(link("chisel a rough block", "skill-masonry.html"), "chisel a rough block")

    def test_known_glass_ingredients_share_grid_controls_and_keep_specific_items(self):
        from item_links import ItemLinks
        self.site.w["tags"] = {"c:glass_blocks/colorless": ["test:glass-bottle", "test:ice"]}
        self.site.pages.append(dict(t="Clear Glass", s="clear", k="block", id="tconstruct:clear_glass"))
        links = ItemLinks(self.site)
        phrase = 'Set 3 clear glass beside a Water Bucket.'
        row = links(phrase, "glass-bottle.html")
        self.assertIn('3 ×', row)
        self.assertIn('data-amount="3 ×"', row)
        self.assertIn('data-amount="6 ×"', links("Shape six clear glass blocks.", "glass-bottle.html"))
        self.assertIn('data-tag="c:glass_blocks/colorless"', row)
        self.assertIn('>Any Clear Glass Block<', row)
        self.assertIn('href="water-bucket.html"', row)
        self.assertEqual(links(row, "glass-bottle.html"), row)
        specific = links('Use Clear Glass.', "clear-armor-stand.html")
        self.assertIn('href="clear.html"', specific)
        self.assertNotIn('data-tag=', specific)
        pane = links('Shape eight blocks of clear glass.', 'adv-exile_frontier-shards_and_steam-amber_pool.html')
        self.assertIn('data-amount="8 ×"', pane)
        self.assertNotIn('blocks of', pane)
        self.assertNotIn('data-tag=', links('Clear glass.', 'light-bulb.html'))
        self.assertNotIn('data-tag=', links('<a href="else.html">clear glass</a>', "glass-bottle.html"))

    def test_registered_ingredients_and_tools_are_not_commands(self):
        from item_links import ItemLinks
        for name, rid in (("Fuse", "superbwarfare:fusee"), ("Diamond", "minecraft:diamond"),
                          ("Lead", "minecraft:lead"), ("Saw", "exile_tinkers:saw"), ("String", "minecraft:string"),
                          ("Bank Terminal", "numismatics:bank_terminal"), ("Terminal", "cyberspace:terminal")):
            slug = rid.split(":")[1]
            self.site.pages.append(dict(t=name, s=slug, k="item", id=rid, sp={"i": slug}))
        link = ItemLinks(self.site)
        self.assertEqual(link("Lead a pack animal.", "skill-tailoring.html"), "Lead a pack animal.")
        self.assertIn('href="lead.html"', link("Use a lead.", "skill-tailoring.html"))
        self.assertIn('href="fusee.html"', link("explosives, a fuse", "mortar-shell.html"))
        self.assertIn('href="bank_terminal.html"', link("At the terminal.", "adv-exile_commons-commons-bank.html"))
        self.assertIn('href="terminal.html"', link("Use a terminal.", "skill-cybernetics.html"))
        self.assertEqual(link("Crouch and saw a log."), "Crouch and saw a log.")
        self.assertEqual(link("Set four coils in a diamond.", "guide-crafting.html"), "Set four coils in a diamond.")
        self.assertEqual(link("Use string and string it high.").count("string.html"), 1)
        self.assertIn('href="diamond.html"', link("Use a diamond."))

    def test_only_prelinked_advance_previews_skip_the_normal_pass(self):
        from wiki_stations import StationMentions
        self.site.w["recipes"] = [{"st": "Smoker"}]
        stations = StationMentions(self.site)
        text = ("Use a Smoker and a <a href='water-bucket.html'>Water Bucket</a>. "
                "Fill another <em>Water</em> Bucket.")
        preview = f'<template id="about-adv-test">{text}</template>'
        element = f"<template id='el-0'>{text}</template>"
        self.assertEqual(self.links(stations(preview, "advancements.html")), preview)
        panel = self.links(stations(element, "periodic-table.html"))
        self.assertEqual(panel.count('class="station-link"'), 1)
        self.assertEqual(panel.count('class="item-ref"'), 2)
        self.assertEqual(panel.count('src="icons/water-bucket.png"'), 2)

    def test_map_preview_uses_identical_controls_and_escapes_the_description(self):
        from advancements import Atlas
        site = fixture()
        site.w["tags"] = {"c:glass_blocks/colorless": ["test:ice"]}
        site.w["recipes"] = [{"st": "Smoker"}]
        atlas = Atlas.__new__(Atlas)
        atlas.site = site
        text = 'Shape six clear glass blocks with a Water Bucket. <raw> & "plain"'
        name = "adv-exile_frontier-tolling_ring-ring_iron_pot"
        body = atlas.rich_description(name, text)
        self.assertIn('data-tag="c:glass_blocks/colorless"', body)
        self.assertIn('data-amount="6 ×"', body)
        self.assertIn('href="water-bucket.html"', body)
        self.assertNotIn("<raw>", body)
        self.assertIn("&lt;raw&gt; &amp;", body)
        self.assertFalse(atlas.rich_description("plain", "Use a Water Bucket."))
        self.assertIn('class="station-link"', atlas.rich_description("step", "Use a Smoker."))

    def test_knapping_references_loose_variants_and_not_construction_blocks(self):
        site = fixture()
        rid = "exile_tinkers:loose_andesite"
        group = next(p for p in site.pages if p["s"] == "loose")
        group["var"].append([rid, "Loose Andesite", 1])
        group["sp"] = {"i": "loose"}
        site.w["items"][rid] = {"t": "Loose Andesite", "s": "loose", "sp": {"i": "andesite"}}
        for item in ("andesite", "flint"):
            site.pages.append(dict(t=item.title(), s="real-" + item, k="block",
                                   id="minecraft:" + item, sp={"i": item}))
        start = site.references("Use flint. No flint? Use andesite. Gather a loose rock.", "guide-getting-started.html")
        self.assertEqual(start.count("real-flint.html"), 2)
        self.assertIn("loose.html#variant-" + rid, start)
        self.assertIn('href="loose.html"', start)
        self.assertNotIn("real-andesite.html", start)
        self.assertIn("real-andesite.html", site.references("Use andesite.", "guide-mill.html"))

    def test_entries_avoid_generic_parts_and_preserve_step_icons(self):
        from item_links import Target
        for label in ("Cell", "Hammer", "Ingot", "Plate", "Shell", "Forge", "Essence"):
            target = Target("unrelated", "part.png", "Item", label)
            self.assertFalse(self.links.specific("1 " + label, 2, len(label) + 2, target))
        self.links.ids["minecraft:book"] = Target("book", "item.png", "Item", "Book")
        flow = ('<ol class="fg-flow"><li><img class="fg-pixel" src="field/icon-book-012345abc.png" alt="">'
                '<div><b>Book</b><small>Sign it</small></div></li></ol>')
        control = self.links(flow, "field-journal.html")
        self.assertEqual(control.count("item.png"), 1)
        self.assertIn('href="book.html"', control)
        self.assertIn("Sign it", control)
        self.assertNotIn("fg-pixel", control)
        self.assertIn("fg-pixel", self.links(flow.replace(">Book<", ">Open<"), "field-journal.html"))

    def test_ingredient_namesakes_need_specific_evidence(self):
        from item_links import Target
        links = self.links
        target = links.ids["test:water-bucket"]
        links.ids["cosmetic:bucket"] = Target("hat", "hat.png", "Item", "Water Bucket")
        links.names["water bucket"] = None
        links.bind("step", ["cosmetic:bucket", "test:water-bucket"])
        self.assertFalse(links.segments("Fit a water bucket", "step"))
        links.bind("step-a", ["test:water-bucket"])
        self.assertEqual(links.segments("Fit a water bucket", "step-a")[1][0], target)
        self.assertFalse(links.segments("Fit a water bucket", "step-b"))

    def test_single_ingredients_and_uppercase_parents(self):
        from item_links import Target
        saw = Target("saw", "saw.png", "Item", "Saw")
        self.assertTrue(self.links.specific("Fit a saw into the slot.", 6, 9, saw))
        self.assertFalse(self.links.specific("I saw a wolf.", 2, 5, saw))
        self.assertFalse(self.links.specific("Use a saw head.", 6, 9, saw))
        self.assertTrue(self.links.segments("Needs resonant pixie dust"))
        self.assertFalse(self.links.segments("Legacy Gold Block"))

    def test_qualified_item_outweighs_mechanic_and_colliding_variant_names_are_distinct(self):
        from item_links import ItemLinks
        self.site.pages.append(dict(t="Tide fishing", s="tide-fishing", k="mechanic"))
        self.site.pages.append(dict(t="Line", s="line", k="item", sp={"i": "line"}))
        for rid in ("tide:fishing_line", "mod:fishing_line"):
            self.site.w["items"][rid] = {"t": "Fishing Line", "s": "line", "sp": {"i": rid}}
            self.site.row_links[rid] = "line.html#variant-" + rid
        links = ItemLinks(self.site)
        self.assertNotEqual(links.ids["tide:fishing_line"].url, links.ids["mod:fishing_line"].url)
        self.assertEqual(links("Tide fishing takes fishing line."), "Tide fishing takes fishing line.")
        self.assertIn('href="line.html#variant-tide:fishing_line"', links("Take Tide fishing line."))
        links.bind("deep-line", ["mod:fishing_line"])
        self.assertIn('href="line.html#variant-mod:fishing_line"', links("Take fishing line.", "deep-line.html"))

    def test_article_and_ingredient_scope_avoid_namesakes(self):
        from item_links import ItemLinks
        self.site.pages.extend([
            dict(t="Specimen Case", s="specimen-case", k="block", id="exile_core:specimen_case", sp={"i": "case"}),
            dict(t="Specimen Case", s="insects", k="mechanic"),
            dict(t="Tin Stone", s="tin-stone", k="block", sp={"i": "tin"}),
            dict(t="Lead", s="lead", k="material", sp={"i": "metal"}),
            dict(t="Lead", s="lead-item", k="item", id="minecraft:lead", sp={"i": "rope"}),
            dict(t="Wheat", s="wheat", k="item", id="minecraft:wheat", sp={"i": "wheat"}),
        ])
        for rid in ("exile_wilderness:cassiterite_ore", "test:variant"):
            self.site.w["items"][rid] = {"t": "Tin Stone", "s": "tin-stone", "sp": {"i": rid}}
            self.site.row_links[rid] = "tin-stone.html#variant-" + rid
        links = ItemLinks(self.site)
        self.assertEqual(links("Specimen Case", "skill-gemcutting.html"), "Specimen Case")
        self.assertIn('href="specimen-case.html"', links("Use a specimen case.", "field-specimen-case.html"))
        self.assertIn('href="tin-stone.html"', links("Mine Tin Stone."))
        self.assertIn('href="tin-stone.html#variant-exile_wilderness:cassiterite_ore"',
                      links("Mine tin stone.", "adv-exile_frontier-first_spark-bronze.html"))
        self.assertIn('href="lead-item.html"', links("Hold a lead."))
        self.assertIn('src="icons/rope.png"', links("Tie your lead to a fence."))
        for phrase in ("Let it lead you.", "Cast a lead frame.", "Dissolve the lead.", "Feed wheat dust."):
            self.assertEqual(links(phrase), phrase)
        self.assertIn('href="wheat.html"', links("Feed wheat into a mill."))

    def test_actions_keep_their_objects_and_variant_destinations(self):
        from item_links import ItemLinks
        rows = self.site.pages
        for name in ("Brush", "Suspicious Sand", "Bait", "Fishing Net", "Oak Drawer"):
            rows.append(dict(t=name, s=name.lower().replace(" ", "-"), k="item", sp={"i": "test"}))
        rows.extend([dict(t="Gravel", s="gravel", k="block", id="minecraft:gravel", sp={"i": "rock"}),
                     dict(t="Suspicious Gravel", s="suspicious-gravel", k="block",
                          id="minecraft:suspicious_gravel", sp={"i": "find"})])
        self.site.w["items"]["create_integrated_farming:fishing_net"] = {"t": "Fishing Net", "s": "fishing-net"}
        self.site.w["items"]["storagedrawers:oak_full_drawers_2"] = {"t": "Oak Full Drawers 2", "s": "oak-drawer"}
        links = ItemLinks(self.site)
        markup = links("Make a brush. Brush suspicious sand. Bait the trap. Use bait. Take a loose rock.")
        linked = links("Brush suspicious sand or gravel. Take gravel.")
        self.assertIn('href="suspicious-gravel.html"', linked)
        self.assertIn('href="gravel.html"', linked)
        self.assertEqual(markup.count('href="brush.html"'), 1)
        self.assertEqual(markup.count('href="bait.html"'), 1)
        self.assertIn('href="suspicious-sand.html"', markup)
        self.assertIn('href="loose.html#variant-mod:loose_rock"', markup)
        self.assertIn('href="oak-drawer.html"', links("Place a two slot oak drawer",
                                                      "adv-exile_frontier-first_spark-parts_wall.html"))
        self.assertIn('href="fishing-net.html"', links("Requires a fishing net", "field-skill-reference.html"))

    def test_audited_guides_and_steps(self):
        for phrase, target in [
            ("use a Book and Quill", "book-and-quill"), ("Place Resonant Pixie Dust", "resonant-pixie-dust"),
            ("and Gaia Pylon.", "gaia-pylon"), ("A glass bottle takes a draught", "glass-bottle"),
            ("Fill it with a water bucket", "water-bucket"), ("4 × Empty Focus", "empty-focus"),
            ("Hold 4 × Snow Block", "snow-block"), ("with Empty Focus", "empty-focus"),
            ("The Wither drops the Nether Star.", "nether-star"), ("two glass bottles", "glass-bottle"),
            ("use flint", "flint"), ("a loose rock", "loose#variant-mod:loose_rock"),
        ]:
            with self.subTest(phrase=phrase):
                result = self.links(f"<p>{phrase}. Then {phrase}.</p><td>{phrase}</td>")
                page, separator, fragment = target.partition("#")
                url = page + ".html" + separator + fragment
                self.assertEqual(result.count(f'href="{url}"'), 3)
                self.assertEqual(result.count('<img '), 3)
                self.assertEqual(self.links(result), result)

    def test_explicit_links_and_ambiguity(self):
        text = ("A ring of bells. Iron. 5 WIDE × 4 DEEP. A quick change. A loose stone. Pink Gold Block. "
                "Polished Gold Block. A Gate. <th>Water Bucket</th><code>Glass Bottle</code>"
                "<a href='manual.html'>Glass Bottle</a><button>Water Bucket</button>"
                "<label>Empty Focus</label><svg><text>Snow Block</text></svg>"
                "<h2>Water Bucket</h2><p>unknown:flint #test:flint</p><script>'Snow Block'</script>")
        self.assertEqual(self.links(text), text)
        self.assertEqual(self.links("Water Bucket", "water-bucket.html"), "Water Bucket")
        self.assertEqual(self.links("Water Bucket", "removed-content.html"), "Water Bucket")
        anchor = "<a href='ring-b.html#crafting' class='custom'>Ring</a>"
        linked = self.links(anchor)
        self.assertIn("href='ring-b.html#crafting'", linked)
        self.assertIn("custom item-ref", linked)
        self.assertEqual(linked.count("<a "), 1)

    def test_rows_and_comparisons_are_content(self):
        row = '<th scope="row">Water Bucket</th><th scope="col">Water Bucket</th>'
        self.assertEqual(self.links(row).count('href="water-bucket.html"'), 1)
        terms = "<dl><dt>Empty Focus</dt><dd>with Empty Focus</dd></dl>"
        self.assertEqual(self.links(terms).count('href="empty-focus.html"'), 2)

    def test_names_split_by_emphasis_and_entities(self):
        for phrase in ["<em>Glass</em> Bottle", "Glass <strong>Bottle</strong>", "<b>Glass</b> <i>Bottle</i>"]:
            result = self.links("Use " + phrase + " &amp; " + phrase + ".")
            self.assertEqual(result.count('href="glass-bottle.html"'), 2)
            self.assertIn(phrase, result)
            self.assertIn("&amp;", result)
        text = '<a href="other.html"><em>Glass</em> Bottle</a><code>Glass <b>Bottle</b></code>'
        self.assertEqual(text, self.links(text))

    def test_item_ids_articles_and_tiers(self):
        text = self.links("Use Iron Ingots and Life Flask II. Keep Life Flask I.")
        self.assertEqual(text.count('href="life-flask.html"'), 2)
        self.assertEqual(text.count('href="iron.html"'), 1)
        for icon in ("ingot", "bottle-one", "bottle-two"):
            self.assertIn("icons/" + icon + ".png", text)
        self.assertNotIn("iron-finish", text)
        native = self.site.item_link("minecraft:iron_ingot", 3)
        self.assertEqual(self.links(native), native)
        self.assertRegex(native, r'<a [^>]*href="iron.html">.*icons/ingot.png.*Iron Ingot.*×3.*</a>')

    def test_results_and_ingredients_by_id(self):
        slot = {"o": ["test:empty-focus"], "n": 4}
        recipe = dict(id="test:craft", ty="minecraft:crafting_shapeless", st="Crafting Grid",
                      **{"in": [slot], "out": [{"o": ["test:ice"]}]})
        figure = StepRecipes(self.site, {}).figure(recipe)
        caption, grid = figure.split('<div class="step-diagram" role="group"')
        self.assertIn('href="ice.html"', caption)
        self.assertIn('icons/ice.png', caption)
        self.assertIn('recipe-chain.html?recipe=test:craft', caption)
        for target in ("empty-focus", "ice"):
            self.assertIn(f'href="{target}.html"', grid)
            self.assertIn(f'icons/{target}.png', grid)

    def test_guide_item_and_advancement_are_sibling_actions(self):
        from reference_context import GUIDED
        source = "<a href='adv-exile_core-glyphcraft-focus.html'>Empty Focus</a>"
        with patch.dict(GUIDED, {"empty focus": "test:empty-focus"}):
            shown = self.links(source, "guide-magic.html")
            self.assertEqual(self.links(source, "another.html"), source)
            self.assertIn('href="empty-focus.html" class="item-ref"', shown)
            self.assertIn('</a><a href="adv-exile_core-glyphcraft-focus.html" class="adv-ref"', shown)
            self.assertIn('aria-label="View Advancement for Empty Focus"', shown)
            self.assertEqual(shown.count("<a "), 2)
        self.assertEqual(self.links(source, "guide-magic.html"), source)

    def test_named_bases_follow_the_ledger_even_with_identical_titles(self):
        from reference_context import gate_item
        self.assertEqual(gate_item("verb: serve: shows test:ring on a plate"), "test:ring")
        self.assertEqual(gate_item("one job, one recipe (test:ring, #103)"), "test:ring")
        self.assertFalse(gate_item("design history: see test:ring"))
        self.links.ids["test:ring"] = self.links.pages["ring-b"]
        for phrase in ("A Ring set on a plate", "A look of Ring: made from it at a Chipped bench"):
            shown = self.links.gate("test:ring", phrase, "other")
            self.assertEqual(re.sub(r"<[^>]+>", "", shown), phrase)
            self.assertIn("ring-b.html", shown)
            self.assertIn(">Ring</a>", shown)
            self.assertNotIn("ring-a.html", shown)
            self.assertEqual(self.links.gate("test:unknown", phrase, "other"), phrase)

    def test_compact_map_text_and_labels_are_plain_data(self):
        from advancements import Atlas
        note = "Place an Empty Focus. Then use an Empty Focus <again> & finish."
        runs = self.links.segments(note)
        self.assertEqual("".join(r if isinstance(r, str) else r[1] for r in runs), note)
        self.assertEqual([r[0].slug for r in runs if not isinstance(r, str)], ["empty-focus"] * 2)
        with TemporaryDirectory() as tmp:
            obj = Atlas.__new__(Atlas)
            obj.out = Path(tmp)
            data = {"adv-test": [note]}
            self.assertEqual(obj.notes(data), obj.notes(data))
            file, = obj.out.glob("adv-notes-*.js")
            self.assertEqual(json.loads(file.read_text().split("=", 1)[1][:-2]), data)
            self.assertFalse(obj.notes({}))

    def test_technical_member_is_no_item_and_a_sample_names_its_source(self):
        from item_links import ItemLinks
        for rid, label in (("props:parts/sword", "Sword Template"), ("props:shard", "Flint Shard")):
            self.site.member_links[rid] = "parts.html#member-" + rid
            self.site.w["items"][rid] = {"t": label}
        self.site.w["items"]["props:parts/sword"]["record"] = "Model Part"
        self.site.w["items"]["props:shard"].update(sp={"i": "flint"}, pictured="Flint (example)")
        links = ItemLinks(self.site)
        self.assertEqual(links("Use Sword Template."), "Use Sword Template.")
        for text in [links("Use Flint Shard."), self.site.item_link("props:shard")]:
            self.assertIn("Pictured · Flint (example)", text)
            self.assertIn('href="parts.html#member-props:shard"', text)
            self.assertEqual(text.count("<img"), 1)

    def test_collection_names_require_context_and_skip_perk_headings(self):
        from item_links import ItemLinks
        for rid, label in [("simplehats:floweronhead", "Flower Head"), ("meals:hot_wings", "Hot Wings")]:
            self.site.member_links[rid] = "set.html#member-" + rid
            self.site.w["items"][rid] = {"t": label, "sp": {"i": rid}}
        self.site.pages.append(dict(t="Meals", s="meals", k="mod", m="meals"))
        links = ItemLinks(self.site)
        text = "The hot wings of the labyrinth. A flower head. Collect a Flower Head."
        self.assertEqual(links(text), text)
        self.assertIn("#member-meals:hot_wings", links("Try hot wings.", "meals.html"))
        self.assertIn("#member-meals:hot_wings", links("Make Hot Wings."))
        links.bind("kitchen", ["meals:hot_wings"])
        self.assertIn("#member-meals:hot_wings", links("Try hot wings.", "kitchen.html"))
        heading = '<div class="perk-heading"><div id="perk-h"><strong>Snow Block</strong></div></div>'
        body = links(heading + "<p>Hold a Snow Block.</p>")
        self.assertTrue(body.startswith(heading))
        self.assertEqual(body.count("snow-block.html"), 1)

    def test_station_id_disambiguates_the_cutting_board(self):
        from item_links import ItemLinks
        for mod in ("farmersdelight", "portable"):
            self.site.pages.append(dict(t="Cutting Board", s=mod, k="block", id=mod + ":cutting_board"))
        self.site.recipes.append({"st": "FD Cutting", "in": []})
        self.site.pages.append(dict(t="Slices", s="slices", k="item", rc=[0]))
        links = ItemLinks(self.site)
        phrase = "Use a cutting board."
        self.assertEqual(links(phrase), phrase)
        self.assertIn('href="farmersdelight.html"', links(phrase, "slices.html"))

    def test_member_name_collisions_are_not_actions_or_hats(self):
        from item_links import Target
        example = Target("props:swing", "swing.png", "Item", "Swing", "props.html#member-props:swing")
        self.assertFalse(self.links.specific("Swing the pick", 0, 5, example))

    def test_dynamic_rows_and_accessible_practice_prompts(self):
        row = "<tr><td>Hold 4 × Snow Block. Use a Water Bucket.</td></tr>"
        with TemporaryDirectory() as tmp:
            path = Path(tmp)
            file = write_rows(path, "field-ice--rows", [row])
            illustrate_rows(path, self.links)
            self.assertEqual(json.loads((path / file).read_text()), [self.links(row)])
        prompt = '<label><strong>First Attempt</strong><span>4 × Snow Block</span><textarea name="a"></textarea></label>'
        shown = self.links(prompt)
        self.assertIn('href="snow-block.html"', shown)
        self.assertIn('name="a"', shown)
        self.assertIn('aria-describedby="trial-a-help"', shown)
        self.assertNotRegex(shown, r'<label[^>]*>(?:(?!</label>).)*<a ')

    def test_first_pass_keeps_repeats_and_preserves_legacy_links(self):
        wiki = build.Wiki()
        wiki.page("dust", t="Pixie Dust", k="item", slug="pixie-dust")
        with patch.object(build, "W", wiki), patch.object(build, "TITLE_MAP", {}):
            text = "Pixie Dust and Pixie Dust. <code>Pixie Dust</code>"
            result = build.autolink(text, build.build_title_re(), "other", set(), player=True)
            self.assertEqual(result.count("href='#pixie-dust'"), 2)
            self.assertIn("<code>Pixie Dust</code>", result)

    def test_evidence_uses_id_even_when_label_is_hidden(self):
        keyed = self.links("<p>test:flint #test:flint</p>")
        self.assertEqual(keyed.count('href="flint.html"'), 1)
        self.assertIn("test:flint</a> #test:flint", keyed)
        exact = "minecraft:iron_ingot"
        original = '<div class="id">' + exact + '</div><code>' + exact + '</code>'
        panel = self.links(original + "<p>Use " + exact + ". Add " + exact + ".</p>", "another.html")
        self.assertTrue(panel.startswith(original))
        self.assertEqual(panel.count('href="iron.html"'), 2)
        self.assertEqual(panel.count('>minecraft:iron_ingot</a>'), 2)
        self.assertNotIn("<a ", self.links("Tinkers parts with minecraft:iron_ingot, minecraft:iron_ingot"))
        self.assertNotIn("<a ", self.links("/function minecraft:iron_ingot"))
        self.assertEqual(self.links("minecraft:iron_ingot", "iron.html"), exact)


if __name__ == "__main__":
    unittest.main()
