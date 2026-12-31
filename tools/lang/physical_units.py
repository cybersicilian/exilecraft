"""Display conversions for measured literals in player guides. Keep IDs and recipe data native.

The numerical contract is shared with exile-rules PhysicalUnits. Only convert complete,
unambiguous quantities here. Runtime arguments, clock circuits, fuel burn values and
numbers of building blocks need context at the point that supplies the value.
"""
import re
from decimal import Decimal

TICKS_PER_SECOND = 20
JOULES_PER_FE = 100
WATTS_PER_SU = 10
PREFIXES = ("", "k", "M", "G", "T", "P", "E")
# Require a complete number, including any grouping. Never eat part of a format,
# identifier, variable range, decimal, or a cost per unit we cannot interpret.
_AMOUNT = re.compile(
    r"(?<![\w.,%$/])(?P<value>\d{1,3}(?:[, \u00a0]\d{3})+|\d+)(?P<fraction>\.\d+)?[ \u00a0]*"
    r"(?P<prefix>[kKMGT]?|million|billion)[ \u00a0]*(?P<unit>FE|RF|AE|SU|su|mB|items?|ticks?)"
    r"(?P<rate>/(?:t|tick)| (?:per|a|each) (?:game )?tick)?(?![\w/])")


def _plain(value):
    return format(value, 'f').rstrip('0').rstrip('.') if value % 1 else str(int(value))


def _si(value, unit):
    index = 0
    while abs(value) >= 1000 and index + 1 < len(PREFIXES):
        index += 1
        value /= 1000
    return f"{_plain(value)} {PREFIXES[index]}{unit}"


def stored(fe):
    return _si(Decimal(fe) * JOULES_PER_FE, 'J')


def _replace(match):
    value = Decimal(re.sub(r'[,\s]', '', match['value']) + (match['fraction'] or ''))
    unit, rate = match['unit'], match['rate']
    prefix = match['prefix'].replace('K', 'k')
    if unit in ('FE', 'RF', 'AE'):
        if unit == 'AE':
            value *= 2  # AE2 common config, 0.5 AE per FE.
        prefix = {'million': 'M', 'billion': 'G'}.get(prefix, prefix)
        value *= 1000 ** PREFIXES.index(prefix)
        return _si(value * JOULES_PER_FE * TICKS_PER_SECOND, 'W') if rate else stored(value)
    if not prefix and not rate and unit in ('su', 'SU'):
        return _si(value * WATTS_PER_SU, 'W')
    if not prefix and rate and unit in ('item', 'items', 'mB'):
        symbol = 'mB' if unit == 'mB' else 'items'
        return f"{_plain(value * TICKS_PER_SECOND)} {symbol}/s"
    if not prefix and not rate and unit in ('tick', 'ticks'):
        return f"{_plain(value / TICKS_PER_SECOND)} s"
    return match[0]


def needs_translation(text):
    return any(unit in text for unit in ('FE', 'RF', 'AE', 'tick', 'mB/t', 'SU', 'su', 'items/t', 'item/t')) and bool(_AMOUNT.search(text))


def display(text):
    if not needs_translation(text):
        return text
    # A number followed by a second, equivalent spelling would otherwise appear twice.
    text = re.sub(r"\b20 ticks (?:per|a) second\b", "normal speed", text)
    text = re.sub(r"\b20 ticks \((?:one|1) second\)", "1 second", text)
    text = re.sub(r"\b([1-9][0-9]*) seconds? +\(([0-9,]+) ticks?\)",
                  lambda m: m[0].split(" (")[0] if int(m[1]) * TICKS_PER_SECOND == int(m[2].replace(",", "")) else m[0],
                  text)
    text = re.sub(r"\b([0-9,]+) ticks? \(([0-9.]+) s\)",
                  lambda m: m[2] + " s" if Decimal(m[1].replace(",", "")) / TICKS_PER_SECOND == Decimal(m[2]) else m[0],
                  text)
    return _AMOUNT.sub(_replace, text)
