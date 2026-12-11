import importlib.util
from pathlib import Path
import tempfile
import unittest

spec = importlib.util.spec_from_file_location('yardstick', Path(__file__).with_name('yardstick.py'))
yardstick = importlib.util.module_from_spec(spec)
spec.loader.exec_module(yardstick)

class ExportTest(unittest.TestCase):
    def test_plus_enriches_without_double_counting_and_ignores_unknown_ids(self):
        with tempfile.TemporaryDirectory() as directory:
            base = Path(directory) / 'legends.xml'
            plus = Path(directory) / 'plus.xml'
            base.write_text('''<world><historical_figures><historical_figure><id>1</id></historical_figure><historical_figure><id>2</id></historical_figure></historical_figures><sites><site><id>4</id></site></sites><historical_events><historical_event><id>8</id><year>9</year><type>hf died</type><hfid>1</hfid></historical_event></historical_events></world>''')
            plus.write_text('''<world><historical_events><historical_event><id>8</id><type>hf died</type><site_id>4</site_id><target_hfid>99</target_hfid></historical_event></historical_events></world>''')
            counts, figures, told, sites, told_sites, years = yardstick.df_data(base, plus)
            self.assertEqual((counts['hf died'], figures, told, sites, told_sites, years), (1, 2, 1, 1, 1, 10))

if __name__ == '__main__': unittest.main()
