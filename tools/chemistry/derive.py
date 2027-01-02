"""Exploratory zero-loss proposals only. Lossy routes cannot establish an equality."""
from collections import Counter, defaultdict
from fractions import Fraction
from balance import expand


def equations(snapshot):
    for key, row in snapshot["recipes"].items():
        try:
            for i, outcome in enumerate(expand(row, snapshot["tags"], snapshot["remainders"])):
                coefficients = Counter(outcome.outputs)
                coefficients.update(outcome.returns)
                coefficients.update(outcome.waste)
                coefficients.subtract(outcome.inputs)
                yield (key, i), {k: n for k, n in coefficients.items() if n}
        except (KeyError, TypeError, ValueError, AttributeError):
            # Unsupported paths are always blockers in check.py.
            continue


def solve(snapshot, anchors):
    """Propagate single unknowns both ways, including cycles anchored by recycling."""
    known = dict(anchors)
    sources = {}
    pending = list(equations(snapshot))
    conflicts = []
    while pending:
        proposals = defaultdict(dict)
        later = []
        for source, eq in pending:
            missing = eq.keys() - known.keys()
            if len(missing) > 1:
                later.append((source, eq))
                continue
            residual = Counter()
            for key, coefficient in eq.items():
                if key in known:
                    for symbol, n in known[key].items():
                        residual[symbol] += Fraction(n) * coefficient
            if not missing:
                if any(n > 0 for n in residual.values()):
                    conflicts.append(source)
                continue
            key = next(iter(missing))
            bill = {s: -n / eq[key] for s, n in residual.items() if n}
            proposals[key][source] = bill
        if not proposals:
            break
        for key, candidates in proposals.items():
            bill = next(iter(candidates.values()))
            required = set(snapshot["items"].get(key, []))
            if (not bill or min(bill.values()) <= 0 or not required <= bill.keys()
                    or any(row != bill for row in candidates.values())):
                conflicts.extend(candidates)
                continue
            known[key] = bill
            sources[key] = list(candidates)
        pending = later
    return known, sources, conflicts
