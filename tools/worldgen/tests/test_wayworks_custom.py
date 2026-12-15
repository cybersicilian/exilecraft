"""Offline coverage for the opt-in custom structure substitution."""
from collections import Counter
import json
from pathlib import Path
import sys
import unittest
from tempfile import TemporaryDirectory
from unittest.mock import patch

HERE=Path(__file__).resolve().parent
sys.path.insert(0,str(HERE.parent))
from custom_layouts import MANIFEST, profiles
from wayworks_audit import audit, custom_manifest, dispatch_trace, reconcile, compare_save

JAVA=HERE.parents[2]/'mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/wayworks'


class CustomTest(unittest.TestCase):
    def test_bindings(self):
        specs=json.loads(MANIFEST.read_text())
        self.assertEqual(len(specs),232)
        self.assertEqual(len({r['type'] for r in specs.values()}),103)
        self.assertEqual(Counter(r['layout'] for r in specs.values()),
                         dict(pool=133,wing=16,site=24,terrain=39,forest=20))
        sites=(JAVA/'SitePieces.java').read_text()
        for name,spec in specs.items():
            if spec['layout']=='site':
                self.assertIn('"'+name.split(':',1)[1]+'"',sites)
            if spec['layout'] in ('pool','wing'):
                self.assertIn(':',spec['start_pool'])
            if spec['layout']=='wing':
                for key in ('door','search_chunks','start_jigsaw_name'):
                    self.assertIn(key,spec)
        self.assertEqual(specs['goety:crypt_boss']['exit_pool'],'goety:crypt/boss/corridor_exits')
        self.assertEqual(specs['goety:crypt_vault']['exit_pool'],'goety:crypt/vault/corridor_exits')
        self.assertNotEqual(specs['goety:crypt_vault']['door'],specs['goety:crypt_boss']['door'])

    def test_drift_and_duplicate_ids(self):
        entry=dict(id='demo:unknown',provider='external',type='demo:unknown',definition={})
        with self.assertRaises(ValueError):
            profiles([entry])
        entry.update(definition={'type':'demo:unknown','start_pool':'demo:site'})
        with self.assertRaises(ValueError):
            profiles([entry,entry])
        with self.assertRaises(ValueError):
            custom_manifest([entry])

    def test_native_control_and_wrong_route(self):
        entry=dict(id='demo:keep',provider='external',type='demo:castle',
                   sets=[dict(set='demo:sites',placement=dict(type='demo:special'),weight=1,disabled=False)],
                   definition={'type':'demo:castle','start_pool':'demo:start'})
        records=[entry]
        with patch('wayworks_audit.assets',return_value=({},{})), patch(
                'wayworks_audit.custom_manifest',return_value=profiles(records)):
            control=list(audit(records,None))
            candidate=list(audit(records,None,True))
        self.assertTrue(control[0]['requires_builder'])
        self.assertFalse(candidate[0]['requires_builder'])
        row=dict(id='demo:keep',type='demo:castle',dimension='demo:world',set='demo:sites',
                 placement='demo:special',weight=1,scheduled=True,layout='registered')
        self.assertFalse(reconcile(control,[row])['differences'])
        self.assertEqual(reconcile(candidate,[row])['differences'][0][0],'layout')
        row['layout']='custom/pool'
        self.assertFalse(reconcile(candidate,[row])['differences'])
        self.assertEqual(dispatch_trace(candidate,[])['unobserved'],['demo:keep'])
        line='[server] Wayworks layout attempted demo:keep via pool at [0, 0]'
        self.assertEqual(dispatch_trace(candidate,[line,line])['attempted'],1)
        self.assertTrue(dispatch_trace(candidate,[line.replace('pool','wing')])['differences'])

    def test_saved_chambers_and_dimensions(self):
        records=[dict(id='goety:crypt_boss',route='custom candidate',layout='custom/wing')]
        piece=dict(id='minecraft:jigsaw',pool_element=dict(location='goety:crypt/vault_a'))
        with TemporaryDirectory() as folder:
            root=Path(folder)
            dim=root/'dimensions/demo/deep/place'
            (dim/'region').mkdir(parents=True)
            (root/'DIM-1/region').mkdir(parents=True)
            def starts(path):
                if path==dim:
                    yield 'goety:crypt_boss',2,-3,[piece]
            with patch('wayworks_audit.saved_starts',starts):
                wrong=compare_save(records,root,True)
                self.assertEqual(wrong['differences'][0][:3],['missing chamber','goety:crypt_boss','demo:deep/place'])
                piece['pool_element']['location']='goety:crypt/boss_chamber_a'
                result=compare_save(records,root,True)
                self.assertFalse(result['differences'])
                self.assertEqual(result['overworld_starts'],0)
                self.assertEqual(result['by_dimension'],{'demo:deep/place':1})
                self.assertEqual(len(result['custom_unobserved']),231)
                self.assertIn('goety:crypt_vault',result['custom_unobserved'])

    def test_no_reentry_into_structure_builders(self):
        for name in ('CustomLayouts','CustomPools','ForestPieces','TerrainPieces','SitePieces','PieceFactory','WingDoors'):
            source=(JAVA/(name+'.java')).read_text()
            for method in ('findGenerationPoint','findValidGenerationPoint','generatePieces','assembleJigsawStructure',
                           'generateMansion','createMansion','generateFromStartingPiece'):
                self.assertNotIn(method,source,name)
            self.assertNotIn('.generate(',source)


if __name__=='__main__':
    unittest.main()
