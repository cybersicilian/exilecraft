"""Check the Hold resource graph and exercise its failure cases without a game or JVM."""
import io
import json
import unittest
from PIL import Image
import hold_assets as assets

def errors(outputs):
    problems = []
    a, d = assets.ASSETS, assets.DATA
    blocks = ('hold_shell', 'hold_frame', 'lamp_polyp', 'dead_lamp_polyp')
    for name in blocks:
        for folder in ('blockstates', 'models/block', 'models/item'):
            if a / folder / (name + '.json') not in outputs: problems.append(name + ': missing ' + folder)
        if d / 'loot_table/blocks' / (name + '.json') not in outputs: problems.append(name + ': missing loot')
    for path, data in outputs.items():
        if path.suffix == '.png':
            if Image.open(io.BytesIO(data)).size != (16, 16): problems.append(str(path) + ': size')
        if '/models/block/' in str(path):
            model = json.loads(data)
            for ref in model.get('textures', {}).values():
                if ref.startswith('exile_wilderness:block/'):
                    target = a / 'textures/block' / (ref.split('/')[-1] + '.png')
                    if target not in outputs: problems.append(str(path) + ': texture')
    for path, data in outputs.items():
        if '/blockstates/' not in str(path): continue
        for value in json.loads(data)['variants'].values():
            model = value['model']
            if model.startswith('exile_wilderness:block/'):
                target = a / 'models/block' / (model.split('/')[-1] + '.json')
                if target not in outputs: problems.append(str(path) + ': model')
    tag = json.loads(outputs[d / 'tags/block/hold_growth_frames.json'])
    if 'exile_wilderness:hold_frame' not in tag['values']: problems.append('frame tag')
    return problems

class AssetGraphTest(unittest.TestCase):
    def test_assets_resolve(self): self.assertEqual(errors(assets.outputs), [])
    def test_missing_texture_is_rejected(self):
        outputs = dict(assets.outputs); del outputs[assets.ASSETS / 'textures/block/hold_shell.png']
        self.assertTrue(any('texture' in error for error in errors(outputs)))
    def test_missing_model_is_rejected(self):
        outputs = dict(assets.outputs); del outputs[assets.ASSETS / 'models/block/lamp_polyp_2.json']
        self.assertTrue(any('model' in error for error in errors(outputs)))
    def test_missing_frame_tag_member_is_rejected(self):
        outputs = dict(assets.outputs); outputs[assets.DATA / 'tags/block/hold_growth_frames.json'] = b'{"values": []}'
        self.assertIn('frame tag', errors(outputs))
    def test_wrong_dimensions_are_rejected(self):
        outputs = dict(assets.outputs); data = io.BytesIO(); Image.new('RGB', (8, 8)).save(data, format='PNG')
        outputs[assets.ASSETS / 'textures/block/hold_shell.png'] = data.getvalue()
        self.assertTrue(any('size' in error for error in errors(outputs)))
if __name__ == '__main__': unittest.main()
