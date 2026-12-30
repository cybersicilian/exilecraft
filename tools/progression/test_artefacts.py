"""Offline checks for the Artefact generator, its shared data and the assembly bench."""
import csv
import json
from pathlib import Path
from tempfile import TemporaryDirectory
from types import SimpleNamespace
import unittest
from unittest.mock import patch

import artefacts as catalogue
import artefact_items as items
import artefact_sources as sources
from check_duplicate_recipes import Tags, ingredient, match_multiset, overlaps
from resource_entries import merge_entries


class SharedResources(unittest.TestCase):
    def setUp(self):
        folder = TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.file = Path(folder.name) / "shared.json"

    def test_valid_tag_keeps_its_order_and_format(self):
        tag = {"replace": False, "values": [items.ref("wand"), "other:tool", items.ref("staff")]}
        raw = json.dumps(tag, separators=(",", ":")) + "\n"
        self.file.write_text(raw)
        self.assertEqual(items.merged_tag(self.file, ["staff", "wand"]), raw)

    def test_only_managed_refs_are_reconciled(self):
        before = {"id": "#other:tools", "required": False}
        after = "#exile_tinkers:artefacts"
        old = [before, items.ref("old"), "other:a", "#exile_tinkers:artefacts/wand", items.ref("wand"), after]
        self.file.write_text(json.dumps({"replace": True, "values": old}))
        raw = items.merged_tag(self.file, ["staff", "wand"])
        self.assertEqual(json.loads(raw), {"replace": True, "values": [
            before, "other:a", items.ref("wand"), items.ref("staff"), after]})
        self.file.write_text(raw)
        self.assertEqual(items.merged_tag(self.file, ["staff", "wand"]), raw)
        self.assertEqual(json.loads(items.merged_tag(self.file, []))["values"], [before, "other:a", after])

    def test_tag_that_lost_its_last_form(self):
        tag = "mod:weapons"
        self.file.write_text(json.dumps({"values": [items.ref("sword"), "other:kept"]}))
        tags = {tag: {"#exile_tinkers:artefacts/sword", "other:kept"}}
        with patch.object(items, "tag_path", return_value=str(self.file)):
            with patch.object(items, "JAR", None):
                self.assertNotIn(tag, items.form_tags(["sword"], tags))
            with patch.object(items, "JAR", object()):
                forms = items.form_tags(["sword"], tags)[tag]
                self.assertEqual(json.loads(items.merged_tag(self.file, forms))["values"], ["other:kept"])

    def test_new_tag_and_invalid_wanted_entries(self):
        self.assertEqual(json.loads(items.merged_tag(self.file, ["sword"])), {"values": [items.ref("sword")]})
        with self.assertRaises(ValueError):
            items.merged_tag(self.file, ["sword", "sword"])
        with self.assertRaises(ValueError):
            merge_entries(self.file, "entries", "own:", ["other:hook"])

    def test_loot_keeps_interleaved_hooks_and_trailing_trophies(self):
        a, b, c = ("exile_tinkers:artefacts/" + name for name in ("old", "one", "two"))
        foreign = ["other:first", "other:middle", "exile_tinkers:trophy_warden"]
        data = {"replace": False, "entries": [foreign[0], a, foreign[1], b, foreign[2]], "note": "keep"}
        self.file.write_text(json.dumps(data))
        with patch.object(sources, "GLM", self.file):
            raw = sources.glm_text([b, c])
            self.assertEqual(json.loads(raw), {**data, "entries": [foreign[0], foreign[1], b, c, foreign[2]]})
            self.file.write_text(raw)
            self.assertEqual(sources.glm_text([b, c]), raw)
            self.assertEqual(json.loads(sources.glm_text([c, b]))["entries"],
                             [foreign[0], foreign[1], c, b, foreign[2]])


class FittingChoices(unittest.TestCase):
    def setUp(self):
        good = SimpleNamespace(change="keep", act=5)
        late = SimpleNamespace(change="keep", act=6)
        cut = SimpleNamespace(change="cut", act=4, where="test")
        rows = {"mod:early": good, "mod:late": late, "mod:removed": cut}
        self.known = SimpleNamespace(look=lambda kind, key: rows.get(key))

    def test_each_slot_needs_an_early_choice(self):
        self.assertFalse(sources.check_fittings("wand", [["mod:early", "mod:late"]], 5, self.known))
        self.assertTrue(sources.check_fittings("wand", ["mod:early", "mod:late"], 5, self.known))
        self.assertTrue(sources.check_fittings("wand", [["mod:late"]], 5, self.known))

    def test_alternatives_cannot_hide_invalid_items(self):
        for slot in ([], ["mod:early", "mod:early"], ["mod:early", "mod:missing"],
                     ["mod:early", "mod:removed"], ["mod:early", ["mod:late"]]):
            with self.subTest(slot=slot):
                self.assertTrue(sources.check_fittings("wand", [slot], 5, self.known))

    def test_overlap_checks_alternatives_tags_and_quantity(self):
        seen, tags = {}, Tags({"mod:heads": {"mod:a", "mod:b"}})
        spec = {"parts": ["mod:x", "mod:y"], "fittings": [{"tag": "mod:heads"}, {"item": "mod:c"}]}
        self.assertIsNone(sources.remember_plan(seen, tags, "other", spec))
        first = {"parts": ["mod:y", "mod:x"], "fittings": [{"item": "mod:c"}, sources.fitting(["mod:d", "mod:b"])]}
        self.assertEqual(sources.remember_plan(seen, tags, "wand", first), "other")
        separate = {**first, "fittings": [{"item": "mod:c"}, {"item": "mod:c"}]}
        self.assertIsNone(sources.remember_plan(seen, tags, "double", separate))


class CatalogueContracts(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.src = catalogue.load()
        cls.by_id = {e["id"]: e for e in catalogue.entries(cls.src)}
        cls.root = Path(catalogue.ROOT)

    def test_core_acts_match_their_boss_shares(self):
        with (self.root / "docs/progression/ledger/bosses.csv").open(newline="") as f:
            acts = {r["item"]: r["act"] for r in csv.DictReader(f)}
        data = self.root / "mods/exile-core/src/main/resources/data/exile_core/exile/progression/bosses.json"
        rules = {r["id"]: r["act"] for r in json.loads(data.read_text())["entries"]}
        lang = self.root / "mods/exile-frontier/src/main/resources/assets/exile_frontier/lang/en_us.json"
        names = json.loads(lang.read_text())
        for boss, key, aid in [("mowziesmobs:frostmaw", "frostmaw", "frostmaw_tusk"),
                               ("mowziesmobs:sculptor", "sculptor", "sculptors_wand"),
                               ("irons_spellbooks:fire_boss", "tyros", "brand_staff")]:
            with self.subTest(boss=boss):
                ns, name = boss.split(":")
                shares = self.root / "datapacks/exile-progression/data" / ns / "exile/boss_shares"
                share = json.loads((shares / f"{name}.json").read_text())
                core = f"exile_frontier:{key}_core"
                self.assertEqual((share["boss"], share["core"]), (boss, core))
                self.assertEqual(self.src["fitting_names"][core], names[f"item.exile_frontier.{key}_core"])
                self.assertEqual(acts[core], acts["mob:" + boss])
                self.assertEqual(rules[core], int(acts[core]))
                self.assertIn(core, sources.choices(self.src["fittings"][aid][-1]))

    def test_wand_keeps_both_routes_on_one_unique_plan(self):
        wand = self.by_id["sculptors_wand"]
        spec = catalogue.spec(self.src, wand)
        plan = sources.plan(self.src, wand)
        self.assertEqual((spec["act"], spec["plan"]), (5, plan["output"]))
        self.assertEqual(plan["parts"], sources.parts("wand"))
        cells = [ingredient(v, Tags({})) for v in plan["fittings"]]

        def accepts(*ids):
            return match_multiset(cells, [{v} for v in ids], overlaps)

        metals = ["tconstruct:cobalt_ingot", "exile_frontier:cinderite_ingot"]
        for item in ("minecraft:pointed_dripstone", "exile_frontier:sculptor_core"):
            self.assertTrue(accepts(item, *metals))
            self.assertFalse(accepts(item, metals[0]))
        self.assertFalse(accepts(*metals))
        self.assertFalse(accepts(*metals, "minecraft:pointed_dripstone", "exile_frontier:sculptor_core"))
        self.assertFalse(accepts(*metals, "minecraft:stone"))

    def test_crossbows_copy_the_pack_form_and_keep_their_verbs(self):
        base = items.form_definition("crossbow")
        crossbows = [aid for aid, e in self.by_id.items() if e["form"] == "crossbow"]
        self.assertEqual(len(crossbows), 9)
        for aid in crossbows:
            with self.subTest(artefact=aid):
                registered = catalogue.born(self.src)[aid][0]
                expected = items.with_trait(base, registered)
                self.assertEqual(json.loads((Path(items.DEFS) / f"{aid}.json").read_text()), expected)

    def test_loot_rolls_still_precede_legendary_and_trophy_hooks(self):
        hooks = json.loads(Path(sources.GLM).read_text())["entries"]
        rolls = [f"exile_tinkers:artefacts/act_{a['act']}/{sources.modifier_name(table)}"
                 for a in self.src["acts"] for table in a["tables"]]
        self.assertEqual([h for h in hooks if h.startswith("exile_tinkers:artefacts/")], rolls)
        last = hooks.index(rolls[-1])
        for prefix in ("exile_tinkers:legendary/", "exile_tinkers:trophy_"):
            self.assertLess(last, next(i for i, h in enumerate(hooks) if h.startswith(prefix)))

    def test_comments_are_not_modifier_registrations(self):
        src = catalogue.load()
        src["born"]["hushing_staff"][0] = "hush"
        src["born"]["tidal_staff"][0] = "undertow"
        errors = catalogue.validate_born(src, catalogue.entries(src))
        self.assertEqual(len(errors), 2)
        self.assertTrue(any("hushing_staff" in msg and "found 0" in msg for msg in errors))
        self.assertTrue(any("tidal_staff" in msg and "found 0" in msg for msg in errors))

    def test_born_ids_and_gem_offers(self):
        traits = catalogue.born(self.src)
        self.assertEqual(traits["hushing_staff"][0], "hushcall")
        self.assertEqual(traits["tidal_staff"][0], "drag_under")
        offers = [e for e in self.by_id.values() if e["source"] == "buy"]
        self.assertEqual(len(offers), 44)
        for e in offers:
            amount = catalogue.spec(self.src, e)["price"]
            self.assertIn(f"{amount} garnet beads", sources.gate(self.src, e, amount))


if __name__ == "__main__":
    unittest.main()
