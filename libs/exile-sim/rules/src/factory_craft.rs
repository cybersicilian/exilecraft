//! Clock and paid work for a scheduled recipe. A positive remainder owns one
//! debited input batch. Zero owns all its products until every output fits.
//! A negative one is idle. Stock movement is integral even during a short step.
use super::{
    Stage, Store,
    batch::{Quantity, Recipe},
};
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Craft {
    pub recipe: String,
    pub bill: Recipe,
    pub remaining: i64,
    pub powered: bool,
}

impl Craft {
    pub fn check(&self, stage: &Stage, stores: &[Store]) -> Result<(), String> {
        let bill = &self.bill;
        if self.recipe.is_empty()
            || bill.duration == 0
            || self.remaining < -1
            || self.remaining > i32::MAX as i64
            || bill.makes.is_empty()
            || bill.makes.len() != stage.gives.len()
            || !(bill.consumes.len()..=bill.consumes.len() + 1).contains(&stage.takes.len())
            || stage.stock.iter().chain(&stage.credit).any(|v| *v != 0.0)
        {
            return Err(format!("invalid craft on {}", stage.id));
        }
        if let Some(watts) = stage.takes.get(bill.consumes.len()) {
            if watts.per_tick <= 0.0 || stores[watts.store].whole {
                return Err(format!("invalid power supply on {}", stage.id));
            }
        } else if bill.consumes.is_empty() {
            return Err(format!("unpaid craft on {}", stage.id));
        }
        // Every slot must agree with its measured edge. A repeated store is a
        // shared buffer. Check the combined debit or deposit before touching it.
        for (items, flows) in [(&bill.consumes, &stage.takes), (&bill.makes, &stage.gives)] {
            for (q, f) in items.iter().zip(flows) {
                let s = &stores[f.store];
                if q.store != f.store
                    || q.units == 0
                    || q.units > i32::MAX as u32
                    || !s.whole
                    || s.amount.fract() != 0.0
                    || s.capacity.fract() != 0.0
                    || s.amount < 0.0
                    || s.amount > s.capacity
                    || s.capacity > i32::MAX as f64
                    || (f.per_tick * bill.duration as f64 - q.units as f64).abs() > 1.0e-6
                {
                    return Err(format!("invalid whole recipe slot on {}", stage.id));
                }
            }
        }
        Ok(())
    }

    pub(super) fn tick(&mut self, power: Option<&super::Flow>, stores: &mut [Store]) -> bool {
        if self.remaining == 0 {
            self.deliver(stores);
            if self.can_run(power, stores) {
                self.start(stores);
            }
            return false;
        }
        if !self.can_run(power, stores) {
            return false;
        }
        self.start(stores);
        if self.remaining < 0 {
            return false;
        }
        if let Some(f) = power {
            stores[f.store].amount -= f.per_tick;
        }
        self.remaining -= 1;
        if self.remaining == 0 {
            self.deliver(stores);
            self.start(stores);
        }
        true
    }

    fn can_run(&self, power: Option<&super::Flow>, stores: &[Store]) -> bool {
        power.map_or(self.powered, |f| stores[f.store].amount >= f.per_tick)
    }

    fn start(&mut self, stores: &mut [Store]) {
        if self.remaining == -1 && transfer(&self.bill.consumes, stores, -1.0) {
            self.remaining = self.bill.duration.into();
        }
    }

    fn deliver(&mut self, stores: &mut [Store]) {
        if transfer(&self.bill.makes, stores, 1.0) {
            self.remaining = -1;
        }
    }
}

fn transfer(items: &[Quantity], stores: &mut [Store], sign: f64) -> bool {
    let mut amounts = BTreeMap::<usize, f64>::new();
    for q in items {
        *amounts.entry(q.store).or_default() += q.units as f64;
    }
    for (&slot, &units) in &amounts {
        let s = &stores[slot];
        let new = s.amount + sign * units;
        if !(0.0..=s.capacity).contains(&new) {
            return false;
        }
    }
    for (slot, units) in amounts {
        stores[slot].amount += sign * units;
    }
    true
}

#[cfg(test)]
#[path = "factory_craft_tests.rs"]
mod tests;
