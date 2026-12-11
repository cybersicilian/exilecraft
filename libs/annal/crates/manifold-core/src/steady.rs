//! F3, the steady state (decision 20): over a long span, how long each stage runs, found exactly in rationals by a
//! linear programme instead of stepping. Each stage runs some share `r` of the span, between none and all of it;
//! every store must stay between empty and full at the span's end, `amount + span * (gives - takes) . r` within
//! `[0, capacity]`; and the line runs as much as it can, the sum of the shares as large as it may be. The simplex
//! works in exact fractions of unbounded integers with Bland's rule, so it never cycles and gives the same answer on
//! any machine.
//!
//! Decision 20's rule: when a group is too big to solve within its budget the answer is [`SteadyError::TooBig`] and
//! the caller steps the line by events instead
//! ([`Line::advance_by_events`](crate::Line)). The shares only bound the span: they say how much each stage could
//! run, not the order the game's ticks would run it in, so F3 is for spans nobody watches.

use crate::line::{Line, LineError};
use num_bigint::BigInt;
use num_rational::BigRational;
use num_traits::{One, Signed, Zero};

/// An exact fraction.
pub type Q = BigRational;

fn q(n: i64, d: i64) -> Q {
    Q::new(BigInt::from(n), BigInt::from(d))
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Steady {
    /// Per stage, the share of the span it runs, from none to all.
    pub run: Vec<Q>,
    /// Per store, the units it gains (or, negative, loses) over the span.
    pub change: Vec<Q>,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum SteadyError {
    Line(LineError),
    /// Belts are stepped, not solved.
    Belts,
    /// More stages than the budget allows: step by events instead.
    TooBig,
}

/// The steady state of `line` over `span` ticks, for a line of at most `limit` stages.
pub fn steady(line: &Line, span: u64, limit: usize) -> Result<Steady, SteadyError> {
    line.check().map_err(SteadyError::Line)?;
    if !line.belts.is_empty() || !line.links.is_empty() {
        return Err(SteadyError::Belts);
    }
    let n = line.stages.len();
    if n > limit {
        return Err(SteadyError::TooBig);
    }
    // a[i][s]: units store i gains over the whole span when stage s runs all of it.
    let span = Q::from_integer(BigInt::from(span));
    let mut a = vec![vec![Q::zero(); n]; line.stores.len()];
    for (s, st) in line.stages.iter().enumerate() {
        if !st.adaptable(&line.stores) {
            continue; // F1 never runs it: neither does F3.
        }
        for (f, sign) in st.gives.iter().map(|f| (f, 1)).chain(st.takes.iter().map(|f| (f, -1))) {
            a[f.store as usize][s] += q(f.per_tick.raw() * sign, 1 << 32) * &span;
        }
    }
    // Rows: each store's floor (-a.r <= amount) and ceiling (a.r <= room), then each share's cap (r <= 1).
    let mut rows: Vec<(Vec<Q>, Q)> = Vec::new();
    for (i, st) in line.stores.iter().enumerate() {
        if a[i].iter().all(Zero::is_zero) {
            continue;
        }
        rows.push((a[i].iter().map(|x| -x).collect(), q(st.amount, 1)));
        rows.push((a[i].clone(), q(st.capacity - st.amount, 1)));
    }
    for s in 0..n {
        let mut row = vec![Q::zero(); n];
        row[s] = Q::one();
        rows.push((row, if line.stages[s].adaptable(&line.stores) { Q::one() } else { Q::zero() }));
    }
    let run = maximise(rows, n);
    let change = a.iter().map(|row| row.iter().zip(&run).map(|(x, r)| x * r).fold(Q::zero(), |acc, v| acc + v)).collect();
    Ok(Steady { run, change })
}

/// Maximises the sum of `n` variables, each at least zero, under `rows` (coefficients, bound) read as `row . x <=
/// bound`, every bound at least zero so that all zeros is a start. The tableau is dense; Bland's rule.
fn maximise(rows: Vec<(Vec<Q>, Q)>, n: usize) -> Vec<Q> {
    let m = rows.len();
    let width = n + m + 1;
    // Each row: the variables, the slacks, the bound. The last row is the objective, negated.
    let mut t: Vec<Vec<Q>> = rows
        .into_iter()
        .enumerate()
        .map(|(i, (mut r, b))| {
            r.extend((0..m).map(|j| if j == i { Q::one() } else { Q::zero() }));
            r.push(b);
            r
        })
        .collect();
    let mut obj = vec![Q::zero(); width];
    obj[..n].iter_mut().for_each(|x| *x = -Q::one());
    t.push(obj);
    let mut basis: Vec<usize> = (n..n + m).collect();
    while let Some(enter) = (0..width - 1).find(|&j| t[m][j].is_negative()) {
        let mut leave: Option<(usize, Q)> = None;
        for i in 0..m {
            if !t[i][enter].is_positive() {
                continue;
            }
            let ratio = &t[i][width - 1] / &t[i][enter];
            let better = match &leave {
                None => true,
                Some((l, best)) => ratio < *best || (ratio == *best && basis[i] < basis[*l]),
            };
            if better {
                leave = Some((i, ratio));
            }
        }
        // Every variable is capped, so the programme is bounded: a column with no positive entry cannot enter.
        let (l, _) = leave.expect("the shares are capped at one");
        let p = t[l][enter].clone();
        t[l].iter_mut().for_each(|x| *x /= &p);
        let pivot = t[l].clone();
        for (i, row) in t.iter_mut().enumerate() {
            let f = row[enter].clone();
            if i == l || f.is_zero() {
                continue;
            }
            for (x, y) in row.iter_mut().zip(&pivot) {
                if !y.is_zero() {
                    *x -= &f * y;
                }
            }
        }
        basis[l] = enter;
    }
    let mut x = vec![Q::zero(); n];
    for (i, &b) in basis.iter().enumerate() {
        if b < n {
            x[b] = t[i][width - 1].clone();
        }
    }
    x
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::line::{Flow, Stage, Store};
    use crate::sample;
    use annal_det::Fix;
    use num_traits::{One, Signed, Zero};

    fn store(good: u32, amount: i64, capacity: i64) -> Store {
        Store { good, amount, capacity, matter: true }
    }

    fn flow(store: u32, n: i64, d: i64) -> Flow {
        Flow { store, per_tick: Fix::ratio(n, d).unwrap() }
    }

    #[test]
    fn a_chain_runs_as_far_as_its_ore_and_room_allow() {
        // Ore 100 -> smelter (1 ore a tick to 1 ingot) -> ingots (room 60) -> press (2 ingots to 1 plate) -> plates.
        let line = Line {
            time: 0,
            stores: vec![store(1, 100, 1_000), store(2, 0, 60), store(3, 0, 1_000)],
            stages: vec![Stage::new(1, vec![flow(0, 1, 1)], vec![flow(1, 1, 1)]), Stage::new(2, vec![flow(1, 2, 1)], vec![flow(2, 1, 1)])],
            belts: vec![],
            links: vec![],
        };
        let s = steady(&line, 200, 64).unwrap();
        // Over 200 ticks the smelter can run 100 (its ore); the press 50 (two ingots each), so 50 plates.
        assert_eq!(&s.run[0] + &s.run[1], q(3, 4), "{s:?}");
        assert_eq!(s.change[0], q(-100, 1));
        assert_eq!(s.change[2], q(50, 1));
        assert!(s.change[1].is_zero());
    }

    #[test]
    fn every_sample_line_stays_in_bounds() {
        for seed in 0..60 {
            let line = sample::line(seed);
            let s = steady(&line, 24_000, 64).unwrap();
            for (st, c) in line.stores.iter().zip(&s.change) {
                let end = q(st.amount, 1) + c;
                assert!(!end.is_negative() && end <= q(st.capacity, 1), "seed {seed}: {st:?} {c:?}");
            }
            assert!(s.run.iter().all(|r| !r.is_negative() && *r <= Q::one()));
        }
    }

    #[test]
    fn too_big_is_said_not_solved() {
        assert_eq!(steady(&sample::line(1), 100, 0), Err(SteadyError::TooBig));
    }
}
