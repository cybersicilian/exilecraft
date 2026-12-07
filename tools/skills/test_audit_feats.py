import unittest

from audit_feats import audit


class FeatAuditTest(unittest.TestCase):
    def test_reports_effects_and_production_literals_without_claiming_behavior(self):
        feats = [{'id': 'first'}, {'id': 'second'}, {'id': 'third'}]
        sources = {'a.java': 'String id = "first"; // "second"\n',
                   'b.java': '/* "second" */ String id = "third_extra";'}
        self.assertEqual(audit(feats, {'second': {'damage': {'fire': 0}}}, sources), [
            ('first', None, ['a.java']),
            ('second', {'damage': {'fire': 0}}, []),
            ('third', None, []),
        ])


if __name__ == '__main__':
    unittest.main()
