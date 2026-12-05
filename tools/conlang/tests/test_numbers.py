import sys; from pathlib import Path; sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from english import classify, join_numbers, TOKEN
ONES = "zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen".split()
TENS = "_ _ twenty thirty forty fifty sixty seventy eighty ninety".split()
def say(n, hyphen=False, conj=False):
    if n < 20: return ONES[n]
    if n < 100: return TENS[n // 10] + (("-" if hyphen else " ") + ONES[n % 10] if n % 10 else "")
    if n < 1000: return ONES[n // 100] + " hundred" + ((" and " if conj else " ") + say(n % 100, hyphen) if n % 100 else "")
    return say(n // 1000, hyphen) + " thousand" + ((" and " if conj and n % 1000 < 100 else " ") + say(n % 1000, hyphen, conj) if n % 1000 else "")
def value(text):
    ws = join_numbers([classify(t, i == 0, lambda s, w: False) for i, t in enumerate(TOKEN.findall(text))])
    return [w.value for w in ws if "num" in w.pos]
bad = []
for n in range(0, 10000):
    for h in (False, True):
        for c in (False, True):
            if value(say(n, h, c)) != [n]: bad.append((say(n, h, c), value(say(n, h, c))))
extra = {"two dozen": [24], "a dozen": [12], "three score and ten": [70], "two three": [2, 3], "fifty nine": [59],
         "one hundred forty four": [144], "twelve dozen": [144], "one oak": [1]}
for t, want in extra.items():
    if value(t) != want: bad.append((t, value(t)))
print(len(bad), "failures", bad[:8])
