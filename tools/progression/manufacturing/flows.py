"""Find self-financing material flows or check a positive price for every real stock.

A row records outputs minus inputs. A loop may run several different rows
together and spend any of their by-products. A nonnegative combination with
no deficits and at least one real surplus is a counterexample. Conversely, if
every row is nonprofitable at some strictly positive *material* valuation,
no such surplus exists. Those weights are not shop prices.

The linear solver only proposes answers. Check every inequality or the
entire counterexample with fractions, including when Python runs with -O.
"""
from __future__ import annotations

from collections import Counter
from dataclasses import dataclass
from fractions import Fraction
from math import gcd, lcm
from typing import Iterable, Mapping
import warnings

Amount = int | Fraction
Change = Mapping[str, Amount]


@dataclass(frozen=True)
class Flow:
    name: str
    change: Change


@dataclass(frozen=True)
class Finding:
    steps: list[tuple[Fraction, Flow]]
    surplus: Change


@dataclass(frozen=True)
class Result:
    rows: int
    remaining: int
    stocks: int
    finding: Finding | None = None


def closed(rows: list[Flow]) -> list[Flow]:
    """A row with an irreplaceable net cost cannot be part of any closed gain."""
    while rows:
        made = {key for row in rows for key, n in row.change.items() if n > 0}
        candidates = [row for row in rows if all(n >= 0 or k in made for k, n in row.change.items())]
        if len(candidates) == len(rows):
            break
        rows = candidates
    return rows


def verify_prices(rows: Iterable[Flow], prices: Change, virtual: set[str]) -> None:
    for row in rows:
        for key in row.change:
            if key not in prices or prices[key] < int(key not in virtual):
                raise ArithmeticError(f"Unverified material price for {key}")
        if sum(prices[key] * n for key, n in row.change.items()) > 0:
            raise ArithmeticError(f"Unverified material balance at {row.name}")


def verify_steps(steps: list[tuple[Fraction, Flow]], virtual: set[str]) -> Finding:
    net = Counter()
    for times, row in steps:
        if times <= 0:
            raise ArithmeticError(f"Nonpositive witness quantity at {row.name}")
        for item, n in row.change.items():
            net[item] += times * n
    surplus = {k: n for k, n in net.items() if n > 0 and k not in virtual}
    if not surplus or any(n < 0 for n in net.values()):
        raise ArithmeticError("Solver could not substantiate an exact material surplus")
    # Report usable numbers of operations instead of fractional runs of a machine.
    denominator = lcm(*(n.denominator for n, _ in steps))
    divisor = gcd(*(int(n * denominator) for n, _ in steps))
    scale = Fraction(denominator, divisor)
    return Finding([(n * scale, row) for n, row in steps], {k: n * scale for k, n in surplus.items()})


def _quantity(value: float) -> Fraction:
    return Fraction(float(value)).limit_denominator(10_000_000)


def solve(flows: Iterable[Flow], virtual: set[str]) -> Result:
    """Virtual balances represent internal ingredient choices. They cannot count as profit."""
    rows = [row for row in flows if any(n > 0 for n in row.change.values())]
    total = len(rows)
    rows = closed(rows)
    if not rows:
        return Result(total, 0, 0)

    try:
        import numpy as np
        from scipy.optimize import linprog, OptimizeWarning
        from scipy.sparse import coo_matrix, vstack
    except ImportError as error:
        raise RuntimeError("The optional mixed-material check needs SciPy with HiGHS.") from error

    def optimize(*args, **kwargs):
        # SciPy forwards the worker cap to HiGHS without interpreting it.
        with warnings.catch_warnings():
            warnings.filterwarnings("ignore", category=OptimizeWarning, message="Unrecognized options detected.*threads.*")
            return linprog(*args, **kwargs, method="highs-ds", options={"threads": 1, "time_limit": 120})

    names = sorted({k for row in rows for k in row.change})
    index = {k: n for n, k in enumerate(names)}
    sources, targets, amounts = [], [], []
    for i, row in enumerate(rows):
        for key, n in row.change.items():
            sources.append(i)
            targets.append(index[key])
            amounts.append(float(n))
    matrix = coo_matrix((amounts, (sources, targets)), shape=(len(rows), len(names))).tocsr()
    real = np.array([int(name not in virtual) for name in names])
    prices = optimize(np.ones(len(names)), A_ub=matrix, b_ub=np.zeros(len(rows)),
                      bounds=[(int(value), None) for value in real])
    if prices.success:
        verify_prices(rows, dict(zip(names, map(_quantity, prices.x))), virtual)
        return Result(total, len(rows), len(names))
    if prices.status != 2:  # A timeout or numerical failure is inconclusive.
        raise ArithmeticError(prices.message)

    # Pay all inputs including intermediate choices. Require at least one real unit of gain.
    constraints = vstack([-matrix.T, coo_matrix(-(matrix @ real)[None, :])])
    plan = optimize(np.ones(len(rows)), A_ub=constraints, b_ub=np.r_[np.zeros(len(names)), -1.0],
                    bounds=(0, None))
    if not plan.success:
        raise ArithmeticError(plan.message)
    steps = [(_quantity(n), row) for row, n in zip(rows, plan.x) if n > 1e-10]
    return Result(total, len(rows), len(names), verify_steps(steps, virtual))
