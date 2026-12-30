//! Optional gross receipts for the clock's actual production sites. These
//! measurements never change an inventory, wages, market demand or net output.
use super::DAY_TICKS;
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
pub struct Production {
    open: Option<Day>,
    last: Option<Day>,
}

#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
struct Day {
    day: i64,
    quantities: BTreeMap<String, f64>,
}

impl Production {
    /// Physical and simulated work traded places part way through a day.
    /// Keep yesterday's measurement. A partial shift is never a full day.
    pub fn interrupt(&mut self) {
        self.open = None;
    }

    pub(super) fn start(&mut self, ticks: i64) {
        self.open = Some(Day {
            day: ticks.div_euclid(DAY_TICKS),
            quantities: BTreeMap::new(),
        });
    }

    pub(super) fn record(&mut self, good: &str, units: f64) {
        if let Some(open) = &mut self.open
            && units >= 0.0
            && units.is_finite()
        {
            *open.quantities.entry(good.to_owned()).or_default() += units;
        }
    }

    pub(super) fn close(&mut self, ticks: i64) {
        self.last = self.open.take().filter(|d| d.day == ticks.div_euclid(DAY_TICKS) - 1);
    }

    /// The last full day, while it is still current. Re-reading the same
    /// checkpoint gives the same dated measurement, never a new delta.
    pub fn latest(&self, ticks: i64) -> Option<(i64, &BTreeMap<String, f64>)> {
        let d = self.last.as_ref()?;
        (d.day == ticks.div_euclid(DAY_TICKS) - 1 && !d.quantities.is_empty()).then_some((d.day, &d.quantities))
    }
}
