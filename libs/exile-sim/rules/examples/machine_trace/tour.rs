//! Two client recording scenarios. The only inputs are commissioning metadata,
//! registered stack sizes and operator actions. No server balance or measured
//! payment enters the model.
use super::{Line, due, edge, n, stage, store};
use exile_sim_rules::factory::batch::{Cycle, Quantity, Recipe, State};
use serde::Deserialize;

const BED: usize = 3;
const TANK: usize = 4;
const POWER: usize = 5;
const PRODUCT: usize = 6;
const WASTE: usize = 7;

#[derive(Deserialize)]
#[serde(deny_unknown_fields)]
pub(super) struct Setup {
    host: String,
    start: i64,
    position: i64,
    end: i64,
    hold: i64,
    resume: i64,
    stack: i64,
    dust: String,
    dust_stack: i64,
    #[serde(default)]
    panel_grade: Option<String>,
    #[serde(default)]
    lane_setting: i32,
    #[serde(default)]
    installed_jobs: Option<u32>,
}

/// Track the physical stack order independently. A new payment fills compatible
/// stacks before opening a new slot. A conveyor takes only from the first slot.
#[derive(Clone, Default)]
struct Table(Vec<(usize, i64)>);

impl Table {
    fn put(&mut self, good: usize, mut quantity: i64, max: i64, slots: usize) -> bool {
        for (item, count) in &mut self.0 {
            if *item == good {
                let added = quantity.min(max - *count);
                *count += added;
                quantity -= added;
            }
        }
        while quantity > 0 && self.0.len() < slots {
            let placed = quantity.min(max);
            self.0.push((good, placed));
            quantity -= placed;
        }
        quantity == 0
    }

    fn take(&mut self, limit: i64) -> Option<(usize, i64)> {
        let (good, count) = self.0.first_mut()?;
        let moved = (*good, limit.min(*count));
        *count -= moved.1;
        if *count == 0 {
            self.0.remove(0);
        }
        Some(moved)
    }

    fn total(&self, kind: usize) -> i64 {
        self.0.iter().filter(|e| e.0 == kind).map(|e| e.1).sum()
    }
}

impl Setup {
    fn place(&self, table: &Table) -> Option<Table> {
        let mut result = table.clone();
        let mill = self.host == "lumber_factory";
        let count = if mill { 6 } else { 2 };
        if !result.put(PRODUCT, count, self.stack, if mill { 12 } else { 6 }) {
            return None;
        }
        if self.dust_stack > 0 && !result.put(WASTE, 1, self.dust_stack, 12) {
            return None;
        }
        Some(result)
    }

    fn supply(&self) -> i64 {
        if self.host == "sintering_furnace" {
            return 4;
        }
        let mut table = Table::default();
        let mut full = 0;
        while let Some(packed) = self.place(&table) {
            table = packed;
            full += 1;
            assert!(full <= 512, "unsupported table capacity");
        }
        assert!(full > 0);
        12 + full + 4
    }
}

fn part(store: usize, units: i64) -> Quantity {
    Quantity {
        store,
        units: units.try_into().unwrap(),
    }
}

fn transfer(l: &mut Line, name: &str, from: usize, to: usize, limit: i64) {
    let amount = limit
        .min(n(l, from))
        .min(l.stores[to].capacity as i64 - n(l, to));
    if amount > 0 {
        l.stages.push(stage(
            name,
            vec![edge(from, amount)],
            vec![edge(to, amount)],
        ));
    }
}

pub fn run() {
    let cfg: Setup = serde_json::from_reader(std::io::stdin().lock()).unwrap();
    let mill = cfg.host == "lumber_factory";
    assert!(mill || cfg.host == "sintering_furnace");
    assert!((1..=256).contains(&cfg.stack) && (0..=256).contains(&cfg.dust_stack));
    assert_eq!(cfg.dust_stack == 0, cfg.dust == "-");
    assert!(mill || cfg.dust_stack == 0);
    let end = if mill { 16000 } else { 2300 };
    let event = if mill { 300 } else { 600 };
    assert!(cfg.start >= 0 && cfg.end <= end && cfg.end >= cfg.resume);
    assert!(cfg.hold > 0 && cfg.hold < event && event < cfg.resume);
    let (input, product, period, batch, cost, amount) = if mill {
        (
            "minecraft:stripped_oak_log",
            "minecraft:oak_planks",
            100,
            1,
            400,
            6,
        )
    } else {
        (
            "superbwarfare:raw_cemented_carbide_powder",
            "superbwarfare:cemented_carbide_ingot",
            600,
            2,
            48000,
            2,
        )
    };
    let stock = cfg.supply();
    let waste = i64::from(cfg.dust_stack > 0);
    let energy = stock / batch * cost;
    let argon = if mill { 0 } else { 200 };
    let gas = "chemlib:argon_fluid";
    let mut l = Line {
        id: cfg.host.clone(),
        time: cfg.start,
        stages: vec![],
        belts: vec![],
        stores: vec![
            store("supply", input, stock, stock),
            store("cylinder", gas, argon, 200),
            store("grid", "FE", energy, energy),
            store("bed", input, 0, 256),
            store("tank", gas, 0, 8000),
            store("controller", "FE", 0, if mill { 16000 } else { 384000 }),
            store("output", product, 0, 12 * cfg.stack),
            store("waste", &cfg.dust, 0, 12 * cfg.dust_stack),
            store("shipped", product, 0, amount * stock),
            store("shipped_waste", &cfg.dust, 0, stock),
        ],
    };
    let mut recipe = Recipe {
        consumes: vec![part(BED, batch), part(POWER, cost)],
        makes: vec![part(PRODUCT, amount)],
        duration: period as u32,
    };
    if !mill {
        recipe.consumes.push(part(TANK, 100));
    }
    if waste > 0 {
        recipe.makes.push(part(WASTE, 1));
    }
    let grade =
        exile_sim_rules::factory::control::lead(cfg.panel_grade.as_deref()).expect("control panel");
    let lanes = exile_sim_rules::factory::control::jobs(
        grade.is_some(),
        grade,
        8,
        cfg.installed_jobs.unwrap_or(1),
        cfg.lane_setting,
    )
    .expect("lanes");
    assert!((1..=8).contains(&lanes));
    let mut workers = vec![Cycle::default(); lanes as usize * if mill { 4 } else { 1 }];
    let mut table = Table::default();
    let mut next = cfg.start + period;
    let mut paid = 0;
    let host = &cfg.host;
    for t in 1..=cfg.end {
        let now = cfg.start + t;
        let enabled = !(cfg.hold..cfg.resume).contains(&t);
        if due(now, next, cfg.position, 10) {
            next = now + period;
            let mut jobs = 0;
            for worker in &mut workers {
                let Some(proposal) = cfg.place(&table) else {
                    break;
                };
                match worker.apply(&mut l, &recipe, enabled).unwrap() {
                    State::Committed => {
                        jobs += 1;
                        table = proposal;
                    }
                    State::Stopped | State::Starved | State::Blocked => break,
                    State::Recovering => panic!("unexpected worker clock"),
                }
            }
            if jobs > 0 {
                let dust = if waste > 0 {
                    format!("+{}={jobs}", cfg.dust)
                } else {
                    String::new()
                };
                eprintln!(
                    "{host},{t},{period},{input}={},{product}={}{dust},{}",
                    batch * jobs,
                    amount * jobs,
                    if mill { 0 } else { 100 * jobs }
                );
                paid += jobs;
            }
        }
        // External capabilities run after the controller tick. Both receivers
        // draw from one finite grid offer even when installed on separate faces.
        l.stages.clear();
        if t >= if mill { 145 } else { 225 } {
            let available = if mill && t < 610 { 12 } else { stock };
            let power = if mill && t < 840 { 4800 } else { energy };
            let intake = available - (stock - n(&l, 0));
            let budget = power - (energy - n(&l, 2));
            transfer(&mut l, "feed", 0, BED, 1.min(intake));
            transfer(
                &mut l,
                "charge",
                2,
                POWER,
                budget.min(if mill { 200 } else { 2500 }),
            );
            if !mill {
                let limit = if t < 650 { 100 } else { 200 };
                let supply = limit - (argon - n(&l, 1));
                transfer(&mut l, "argon", 1, TANK, supply.min(5));
            }
            let open = if mill {
                (345..610).contains(&t) || t >= 13830
            } else {
                t >= 625
            };
            if open {
                if let Some((kind, units)) = table.take(if mill && t >= 13830 { 2 } else { 1 }) {
                    transfer(&mut l, "collect", kind, kind + 2, units);
                }
            }
        }
        l.check().unwrap();
        l.step(1);
        let [fed, gas_in, supply] = [stock - n(&l, 0), argon - n(&l, 1), energy - n(&l, 2)];
        let [bed, tank, fe, made, sawdust, sent, spent] = [3, 4, 5, 6, 7, 8, 9].map(|i| n(&l, i));
        assert_eq!(bed + paid * batch, fed);
        assert_eq!(tank + if mill { 0 } else { 100 * paid }, gas_in);
        assert_eq!(fe + paid * cost, supply);
        assert_eq!(made + sent, amount * paid);
        assert_eq!(sawdust + spent, waste * paid);
        assert_eq!(made, table.total(PRODUCT));
        assert_eq!(sawdust, table.total(WASTE));
        let status = if !enabled {
            "IDLE"
        } else if bed < batch || fe < cost || (!mill && tank < 100) {
            "STARVED"
        } else if cfg.place(&table).is_none() {
            "BLOCKED"
        } else {
            "WORKING"
        };
        println!(
            "{host},{t},{fed},{gas_in},{supply},{bed},{tank},{fe},{},{},{status},{next},{enabled},{now},{spent},{sawdust}",
            made + sawdust,
            sent + spent
        );
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn shared_slots_limit_both_products() {
        let mut table = Table::default();
        assert!(table.put(PRODUCT, 62, 64, 2));
        assert!(table.put(WASTE, 6, 64, 2));
        let mut trial = table.clone();
        assert!(!trial.put(PRODUCT, 6, 64, 2));
        assert_eq!(table.take(2), Some((PRODUCT, 2)));
        assert_eq!(table.take(64), Some((PRODUCT, 60)));
        assert_eq!(table.take(64), Some((WASTE, 6)));
        assert!(table.0.is_empty());
    }
}
