"""Offline regression checks. None of these launches or initializes Minecraft."""
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

HERE = Path(__file__).resolve().parent
sys.path.insert(0,str(HERE.parent))
from wayworks_audit import classify, reconcile, terminal

SOURCE = HERE.parents[2] / 'mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/wayworks'


class ReplacementTest(unittest.TestCase):
    def test_late_plan(self):
        with tempfile.TemporaryDirectory() as tmp:
            subprocess.run(['javac','-proc:none','-d',tmp,SOURCE/'PlanChoices.java',HERE/'PlanProbe.java'],check=True)
            subprocess.run(['java','-cp',tmp,'com.cybersicilian.exile_wilderness.world.wayworks.PlanProbe',tmp],check=True)

    def test_all_palettes(self):
        root={'blocks':[{'state':0}],'palettes':[[{'Name':'minecraft:stone'}],[{'Name':'minecraft:jigsaw'}]]}
        with patch('wayworks_audit.read_nbt',return_value=root):
            self.assertFalse(terminal(b''))
            root['palettes'][1][0]['Name']='minecraft:oak_log'
            self.assertTrue(terminal(b''))
            root['blocks'].clear()
            self.assertFalse(terminal(b''))

    def test_every_weighted_choice_must_be_safe(self):
        spec=dict(type='minecraft:jigsaw',start_pool='demo:sites',size=1)
        a=dict(weight=2,element=dict(element_type='minecraft:single_pool_element',location='demo:hut'))
        b=dict(weight=1,element=dict(element_type='minecraft:legacy_single_pool_element',location='demo:well'))
        empty=dict(weight=1,element=dict(element_type='minecraft:empty_pool_element'))
        pools={'demo:sites':[dict(elements=[a,b,empty])]}
        templates={'demo:hut':{True},'demo:well':{True}}
        self.assertEqual(classify(spec,pools,templates),'direct candidate')
        for field,value in [('pool_aliases',[{}]),('start_jigsaw_name','test'),('size',0)]:
            self.assertEqual(classify(dict(spec,**{field:value}),pools,templates),'special start')
        for answer in [{False},{None},{True,False}]:
            templates['demo:well']=answer
            self.assertNotEqual(classify(spec,pools,templates),'direct candidate')
        templates['demo:well']={True}
        b['weight']=62
        self.assertEqual(classify(spec,pools,templates),'pool size')
        b['weight']=1
        b['element']['element_type']='demo:custom'
        self.assertEqual(classify(spec,pools,templates),'custom or compound')

    def test_membership_checks_are_dimension_aware(self):
        placement=dict(type='minecraft:random_spread',spacing=28,separation=5)
        group=dict(set='demo:sites',placement=placement,weight=3,disabled=False)
        model=[dict(id='demo:hut',type='minecraft:jigsaw',sets=[group],route='direct candidate')]
        live=dict(id='demo:hut',type='minecraft:jigsaw',weight=3,dimension='minecraft:overworld',
                  set='demo:sites',placement=placement['type'],spacing=28,separation=5,terraces=True,direct=True)
        other=dict(live,dimension='demo:other',terraces=False,direct=False)
        feature={'feature':'demo:inline','dimension':'minecraft:overworld'}
        report=reconcile(model,[live,other,feature])
        self.assertEqual(report['features'],[feature])
        self.assertFalse(report['differences'])
        self.assertEqual(len(reconcile(model,[])['unobserved']),1)
        changed=dict(live,weight=1,spacing=10,direct=False)
        self.assertEqual({row[0] for row in reconcile(model,[live,changed])['differences']},
                         {'weight','spacing','route','repeated membership'})
        group['disabled']=True
        self.assertEqual(reconcile(model,[live])['differences'][0][0],'unexpected or disabled')


if __name__=='__main__':
    unittest.main()
