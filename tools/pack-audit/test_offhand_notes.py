import json
import tempfile
import unittest
from pathlib import Path

import offhand_notes as check


class OffhandNotesTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.java = self.root / check.CORE / 'java/example'
        self.java.mkdir(parents=True)
        for path in (check.LANG, check.TAG):
            (self.root / path).parent.mkdir(parents=True)
        self.note("Use this in your offhand.")
        self.tags()

    def note(self, text):
        (self.root / check.LANG).write_text(json.dumps({check.PREFIX + 'generic': text}))

    def tags(self, *ids):
        (self.root / check.TAG).write_text(json.dumps({'values': ids}))

    def item(self, guard='', marker=''):
        (self.java / 'Gauge.java').write_text(f"""
            class Gauge extends Item {marker} {{
                public InteractionResult useOn(UseOnContext context) {{
                    {guard}
                    return InteractionResult.SUCCESS;
                }}
            }}""")

    def audit(self):
        return check.audit(self.root, actions=())

    def test_new_action_and_marker(self):
        self.item('// implements OffhandUse.Tool\n')
        self.assertIn('Gauge', self.audit()[0])
        self.item(marker='implements OffhandUse.Tool')
        self.assertEqual([], self.audit())
        self.note('Use this gauge.')
        self.assertIn('must mention', self.audit()[0])

    def test_only_exclude_unconditional_main_hand_guard(self):
        self.item('if (context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;')
        self.assertEqual([], self.audit())
        self.item('if (context.getHand() == InteractionHand.MAIN_HAND) return InteractionResult.SUCCESS;')
        self.assertTrue(self.audit())

    def test_all_registered_variants(self):
        self.item()
        (self.java / 'Registry.java').write_text("""
            class Registry {
                Object a = ITEMS.registerItem("small", Gauge::new);
                Object b = ITEMS.register("large", () -> new Gauge());
            }""")
        self.tags("exile_core:small")
        self.assertEqual(1, len(self.audit()))
        self.assertIn("exile_core:large", self.audit()[0])
        self.tags("exile_core:small", {"id": "exile_core:large", "required": False})
        self.assertEqual([], self.audit())

    def test_event_handler_and_supplies(self):
        path = self.java / 'Survey.java'
        path.write_text('if (player.getOffhandItem().is(Items.PAPER)) copy();')
        self.assertEqual([], self.audit())
        path.write_text('if (player.getOffhandItem().is(Survey.GAUGE.get())) measure();')
        self.assertIn('Survey.GAUGE', self.audit()[0])

    def test_new_rule_needs_translation_and_live_registration(self):
        path = self.java / 'Survey.java'
        path.write_text('OffhandUse.register("exile_core.ledger.offhand.gauge", Survey::gauge);')
        self.assertIn('gauge must mention', self.audit()[0])
        path.write_text('// OffhandUse.register("exile_core.ledger.offhand.gauge", Survey::gauge);')
        self.assertIn('Missing offhand rule', check.audit(self.root, actions=['gauge'])[0])

    def test_skill_hand_and_helper_calls(self):
        (self.java / 'Survey.java').write_text("""
            if (surveyTool(p.getOffhandItem())) measure();
            if (c.o.getItem() instanceof GaugeItem) measure();
        """)
        result = '\n'.join(self.audit())
        self.assertIn('surveyTool', result)
        self.assertIn('GaugeItem', result)

    def test_removed_display_path(self):
        client = self.java / 'client'
        client.mkdir()
        (client / 'ItemResearch.java').write_text('var hint = ItemThing.source(stack);')
        self.assertIn('display path', self.audit()[0])
