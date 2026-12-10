"""Urun's translator (docs/urun.md): the lexicon is sound, the fixtures hold, and the files it writes are current."""
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from grammar import Translator  # noqa: E402
from lang import Urun  # noqa: E402
from urun import check, inline, render  # noqa: E402


class UrunTest(unittest.TestCase):
    u = Urun.load()

    def test_lexicon_fixtures_and_written_files(self):
        self.assertEqual([], check(self.u))

    def test_numbers_count_in_twelves(self):
        self.assertEqual("gurtai", self.u.number(14))
        self.assertEqual("kavgurlom", self.u.number(59))
        self.assertEqual("masgur", self.u.number(60))
        self.assertEqual("mogkavgurdus", self.u.number(200))
        self.assertEqual("kavgurlomta", self.u.ordinal(59))

    def test_a_number_in_words_is_its_figure(self):
        t = Translator(self.u)
        for n in [*range(0, 200), *range(200, 10000, 37), 1000, 1100, 1144, 9999]:
            words = _spell(n)
            want = render(t.translate(f"{n} oaks."))
            self.assertEqual(want, render(t.translate(f"{words} oaks.")), words)
        self.assertEqual(render(t.translate("24 oaks.")), render(t.translate("two dozen oaks.")))
        self.assertEqual(render(t.translate("144 oaks.")), render(t.translate("one hundred and forty-four oaks.")))

    def test_endings_join_by_rule(self):
        self.assertEqual("rukut", self.u.affix("ruk", "t"))
        self.assertEqual("kurlayim", self.u.affix("kurla", "im"))
        self.assertEqual("rukimut", self.u.suffixes("ruk", "im", "t"))

    def test_a_coined_word_is_stable_and_new(self):
        a, b = Urun.load(), Urun.load()
        self.assertEqual(a.coin("lantern"), b.coin("lantern"))
        self.assertNotIn(a.coin("lantern"), {w for w in Urun.load().all_words()})

    def test_inline_keeps_what_each_word_stands_for(self):
        line = inline(Translator(self.u).translate("Einhar planted the oak."))
        self.assertEqual("Einhar rukut|oak piraka|plant.", line)
        self.assertEqual("Einhar rukut piraka.", render(Translator(self.u).translate("Einhar planted the oak.")))


ONES = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split()
TENS = "_ _ twenty thirty forty fifty sixty seventy eighty ninety".split()


def _spell(n: int) -> str:
    """English for 0 to 9999, as people write it: thousand, hundred, tens with a hyphen."""
    if n < 20:
        return ONES[n]
    if n < 100:
        return TENS[n // 10] + ("-" + ONES[n % 10] if n % 10 else "")
    if n < 1000:
        return ONES[n // 100] + " hundred" + (" and " + _spell(n % 100) if n % 100 else "")
    return _spell(n // 1000) + " thousand" + (" " + _spell(n % 1000) if n % 1000 else "")


if __name__ == "__main__":
    unittest.main()
