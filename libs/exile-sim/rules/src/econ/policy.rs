//! Market rules shared by the game clock and a detached replay. Monetary amounts are whole beads.
use super::life::Place;
use super::{Kind, demand_share};
use serde::{Deserialize, Serialize};

#[derive(Clone, Default, Debug, PartialEq, Serialize, Deserialize)]
#[serde(default, deny_unknown_fields)]
pub struct Policy {
    pub wage_tax: u8,
    pub dividend: u32,
    /// Household shop ceiling for one commodity. Zero means no intervention.
    pub ceiling: i64,
    pub good: String,
}

impl Policy {
    pub fn valid(&self) -> bool {
        self.wage_tax <= 100
            && self.dividend <= 10_000
            && (0..=1_000_000_000).contains(&self.ceiling)
            && (self.ceiling == 0 || !self.good.is_empty())
            && self.good.len() <= 128
    }
    pub fn price(&self, good: &str, price: i64) -> i64 {
        if self.ceiling > 0 && good == self.good {
            price.min(self.ceiling)
        } else {
            price
        }
    }
}

/// Promised relief the treasury cannot cover becomes a town liability, never invented coin.
/// Pay equal whole beads. A remainder waits for the next dawn, even after a policy change.
pub fn settle(p: &mut Place) {
    let n = p.people.len() as i64;
    if n == 0 {
        return;
    }
    let due = p
        .tally
        .arrears
        .saturating_add(n * i64::from(p.tally.policy.dividend));
    let each = due.min(p.town.treasury.max(0)) / n;
    let paid = each * n;
    p.tally.arrears = due - paid;
    p.tally.transfers = paid;
    p.town.treasury -= paid;
    if each > 0 {
        for q in &mut p.people {
            q.purse += each;
        }
    }
}

/// Concave benefit from a fraction of a personal portion. Essential goods take priority.
pub fn utility(kind: Kind, share: f64) -> f64 {
    let weight = if kind == Kind::Need { 2.0 } else { 1.0 };
    weight * libm::log1p(share.max(0.0)) / std::f64::consts::LN_2
}

/// Rank discretionary bundles by attainable utility per whole coin, with the same rounding
/// as settlement. A scarce purse can switch to a substitute as prices or stock change.
pub fn preference(portion: f64, ratio: f64, price: i64, stock: f64, purse: i64) -> f64 {
    let q = (portion * demand_share(Kind::Want, ratio))
        .min(stock)
        .min(purse as f64 / price as f64);
    if q <= 1e-9 {
        return 0.0;
    }
    utility(Kind::Want, q / portion) / (q * price as f64 - 1e-9).ceil().max(1.0)
}
