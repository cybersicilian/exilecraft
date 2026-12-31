//! Discrete recipes on the same stores as a connected factory. Measured
//! continuous transfers may be fractional. A recipe must settle all of its
//! costs and products at once, including shared stores and returned tooling.
use super::Line;
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct Quantity {
    pub store: usize,
    pub units: u32,
}
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct Recipe {
    pub consumes: Vec<Quantity>,
    pub makes: Vec<Quantity>,
    pub duration: u32,
}
#[derive(Debug, Clone, Copy, Serialize, Deserialize, PartialEq, Eq, Default)]
pub struct Cycle {
    pub ready_at: i64,
}
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum State {
    Stopped,
    Recovering,
    Starved,
    Blocked,
    Committed,
}

/// A loaded controller can wake between coarse surveys on its scheduled tick.
/// First discovery and missed deadlines wait for the next staggered survey.
/// Returning one opportunity prevents catch-up payments after a reload.
pub fn due(now: i64, next: i64, position: i64, poll: i64) -> bool {
    assert!(poll > 0);
    now >= next && ((next > 0 && now == next) || now.wrapping_add(position).rem_euclid(poll) == 0)
}

#[test]
fn deadlines_and_overdue_work_have_separate_clocks() {
    for pos in -20..20 {
        assert!(!due(99, 100, pos, 10));
        assert!(due(101, 101, pos, 10));
        assert_eq!(due(101, 0, pos, 10), (101 + pos).rem_euclid(10) == 0);
        assert_eq!(due(101, 100, pos, 10), (101 + pos).rem_euclid(10) == 0);
    }
    assert!(due(1, 0, i64::MAX, 8));
}

impl Cycle {
    /// One paid operation at the current line time. No mutation on refusal.
    /// Outputs cannot pay for their own inputs. Returned goods may use space
    /// opened by this transaction in the same store.
    pub fn apply(
        &mut self,
        line: &mut Line,
        recipe: &Recipe,
        enabled: bool,
    ) -> Result<State, &'static str> {
        if !enabled {
            return Ok(State::Stopped);
        }
        if self.ready_at > line.time {
            return Ok(State::Recovering);
        }
        if recipe.duration == 0 || recipe.consumes.is_empty() || recipe.makes.is_empty() {
            return Err("invalid recipe");
        }
        let next = line
            .time
            .checked_add(recipe.duration as i64)
            .ok_or("clock overflow")?;
        let mut bill: BTreeMap<usize, [u64; 2]> = BTreeMap::new();
        for (slot, group) in [&recipe.consumes, &recipe.makes].into_iter().enumerate() {
            for item in group {
                if item.units == 0 || item.store >= line.stores.len() {
                    return Err("invalid flow");
                }
                let sum = &mut bill.entry(item.store).or_default()[slot];
                *sum = sum.checked_add(item.units as u64).ok_or("batch overflow")?;
                if *sum > (1_u64 << 53) {
                    return Err("lossy count");
                }
            }
        }
        let mut settled = Vec::with_capacity(bill.len());
        for (i, [paid, made]) in bill {
            let store = &line.stores[i];
            if !store.amount.is_finite()
                || !store.capacity.is_finite()
                || store.amount < 0.0
                || store.amount > store.capacity
                || store.capacity > (1_u64 << 53) as f64
                || (store.whole && store.amount.fract() != 0.0)
            {
                return Err("invalid store");
            }
            if store.amount < paid as f64 {
                return Ok(State::Starved);
            }
            let left = store.amount - paid as f64;
            if store.capacity - left < made as f64 {
                return Ok(State::Blocked);
            }
            settled.push((i, left + made as f64));
        }
        for (i, count) in settled {
            line.stores[i].amount = count;
        }
        self.ready_at = next;
        Ok(State::Committed)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::factory::Store;
    fn q(store: usize, units: u32) -> Quantity {
        Quantity { store, units }
    }
    fn fixture() -> (Line, Recipe) {
        let line = Line {
            id: "mill".into(),
            time: 20,
            belts: vec![],
            stages: vec![],
            stores: [(2., 2.), (6., 6.), (400., 400.)]
                .into_iter()
                .enumerate()
                .map(|(i, (amount, capacity))| Store {
                    id: i.to_string(),
                    good: i.to_string(),
                    amount,
                    capacity,
                    whole: i != 2,
                })
                .collect(),
        };
        (
            line,
            Recipe {
                consumes: vec![q(0, 1), q(2, 400)],
                makes: vec![q(1, 6)],
                duration: 10,
            },
        )
    }
    #[test]
    fn no_partial_payment_on_refusal_or_resume() {
        let (mut line, recipe) = fixture();
        let mut clock = Cycle::default();
        let saved = line.clone();
        assert_eq!(clock.apply(&mut line, &recipe, false), Ok(State::Stopped));
        assert_eq!(clock.apply(&mut line, &recipe, true), Ok(State::Blocked));
        assert_eq!(line, saved);
        line.stores[1].amount = 0.;
        assert_eq!(clock.apply(&mut line, &recipe, true), Ok(State::Committed));
        assert_eq!(line.stores[1].amount, 6.);
        assert_eq!(line.stores[2].amount, 0.);
        let mut restored: Cycle =
            serde_json::from_str(&serde_json::to_string(&clock).unwrap()).unwrap();
        line.advance(29);
        assert_eq!(
            restored.apply(&mut line, &recipe, true),
            Ok(State::Recovering)
        );
        line.advance(30);
        line.stores[1].amount = 0.;
        assert_eq!(restored.apply(&mut line, &recipe, true), Ok(State::Starved));
        assert_eq!(line.stores[0].amount, 1.);
    }
    #[test]
    fn returns_do_not_finance_their_own_job() {
        let (mut line, mut recipe) = fixture();
        let mut clock = Cycle::default();
        recipe.consumes = vec![q(0, 1), q(0, 2)];
        recipe.makes = vec![q(0, 1)];
        assert_eq!(clock.apply(&mut line, &recipe, true), Ok(State::Starved));
        recipe.consumes = vec![q(0, 1), q(0, 1)];
        assert_eq!(clock.apply(&mut line, &recipe, true), Ok(State::Committed));
        assert_eq!(line.stores[0].amount, 1.);
    }
    #[test]
    fn malformed_bills_do_not_partially_debit() {
        let (mut line, mut recipe) = fixture();
        let original = line.clone();
        recipe.makes = vec![q(0, 1), q(24, 1)];
        let mut clock = Cycle::default();
        assert!(clock.apply(&mut line, &recipe, true).is_err());
        assert_eq!(line, original);
        assert_eq!(clock, Cycle::default());
    }
}
