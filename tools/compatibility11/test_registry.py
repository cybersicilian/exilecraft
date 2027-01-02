import unittest
import registry


class RegistryTest(unittest.TestCase):
    def test_missing_types_and_generated_expressions_are_distinct(self):
        old = {'Old.java': '''
DeferredRegister.Blocks BLOCKS = make();
DeferredRegister.Items ITEMS = make();
DeferredRegister<BlockEntityType<?>> TYPES = make();
DeferredRegister.DataComponents COMPONENTS = make();
DeferredBlock<Foo> FOO = BLOCKS.registerBlock("foo", factory);
ITEMS.registerSimpleBlockItem(FOO);
TYPES.register("foo", factory);
COMPONENTS.registerComponentType("charge", factory);
BLOCKS.registerBlock(prefix + suffix, factory);
'''}
        new = {'New.java': 'DeferredRegister.Blocks BLOCKS = make(); BLOCKS.registerBlock("foo", factory);'}
        result = registry.compare(old, new)
        self.assertEqual([x['id'] for x in result['missing']['item']], ['foo'])
        self.assertEqual([x['id'] for x in result['missing']['block_entity']], ['foo'])
        self.assertEqual([x['id'] for x in result['missing']['component']], ['charge'])
        self.assertEqual(result['missing']['block'], [])
        self.assertEqual(result['unresolved']['old'][0]['expression'], 'prefix + suffix')


if __name__ == '__main__':
    unittest.main()
