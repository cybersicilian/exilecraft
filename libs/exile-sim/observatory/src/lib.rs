//! One immutable snapshot, two independent worlds. No filesystem, network, random or clock imports.
mod load;
mod measures;

use exile_sim_rules::econ::{
    life::*, season::Way, snapshot::Snapshot, snapshot::road_kind, trade::Road,
};
use serde::Deserialize;
use serde_json::{Value, json};
use std::cell::RefCell;

#[derive(Default, Deserialize)]
#[serde(default, deny_unknown_fields)]
struct Change {
    stock: Option<u16>,
    money: Option<u16>,
    workforce_loss: u8,
    demand: Option<u16>,
    close: bool,
    destination: Option<usize>,
    road: Option<bool>,
    tax: Option<u8>,
    dividend: Option<u32>,
    ceiling: Option<i64>,
}

#[derive(Deserialize)]
struct Request {
    snapshot: Snapshot,
    town: usize,
    good: String,
    days: u8,
    change: Change,
}

fn apply(w: &mut World, r: &Request) -> Result<(), &'static str> {
    let c = &r.change;
    if c.workforce_loss > 100
        || [c.stock, c.money, c.demand]
            .into_iter()
            .flatten()
            .any(|p| p > 500)
    {
        return Err("Change outside the allowed range.");
    }
    let scale = |v: Option<u16>| f64::from(v.unwrap_or(100)) / 100.;
    for place in &mut w.places {
        if c.money.is_some() {
            let money = |v: i64| (v as f64 * scale(c.money)).round() as i64;
            place.town.treasury = money(place.town.treasury);
            for p in &mut place.people {
                p.purse = money(p.purse);
            }
        }
    }
    let p = &mut w.places[r.town];
    let policy = &mut p.tally.policy;
    if let Some(t) = c.tax {
        policy.wage_tax = t;
    }
    if let Some(d) = c.dividend {
        policy.dividend = d;
    }
    if let Some(limit) = c.ceiling {
        policy.ceiling = limit;
        policy.good = r.good.clone();
    }
    if !policy.valid() {
        return Err("Invalid fiscal policy.");
    }
    if let Some(n) = p.town.stock.get_mut(&r.good) {
        *n *= scale(c.stock);
    }
    if c.workforce_loss > 0 {
        // A mortality shock leaves estates with the town. Select evenly through the stable adult order.
        let mut fraction = 0;
        let count = p.people.len();
        let mut lost = std::collections::BTreeMap::new();
        p.people.retain(|q| {
            if q.child {
                return true;
            }
            fraction += u32::from(c.workforce_loss);
            if fraction < 100 {
                return true;
            }
            fraction -= 100;
            p.town.treasury += q.purse;
            for (id, a) in &q.appetite {
                *lost.entry(id.clone()).or_insert(0.) += a.per_day;
            }
            false
        });
        let dead = (count - p.people.len()) as i32;
        p.town.people = (p.town.people - dead).max(0);
        for (id, v) in &mut p.town.uses {
            if let Some(n) = lost.get(id) {
                *v = (*v - n).max(0.);
            } else if count > 0 {
                *v *= p.people.len() as f64 / count as f64;
            }
        }
    }
    if c.close {
        for q in &mut p.people {
            if w.recipes
                .get(&q.trade)
                .is_some_and(|rc| rc.product == r.good)
            {
                q.trade.clear();
                q.task = Task::default();
                q.made = 0.;
                q.wage = 0;
            }
        }
        p.room_verbs.make.retain(|m| m.good != r.good);
        p.town.makes.remove(&r.good);
    }
    if let Some(n) = p.town.uses.get_mut(&r.good) {
        *n *= scale(c.demand);
    }
    for q in &mut p.people {
        if let Some(portion) = q.appetite.get_mut(&r.good) {
            portion.per_day *= scale(c.demand);
        }
    }
    if let Some(open) = c.road {
        let to = c
            .destination
            .filter(|i| *i != r.town && *i < w.places.len())
            .ok_or("Pick a second town.")?;
        let (a, b) = (&r.snapshot.towns[r.town], &r.snapshot.towns[to]);
        if a.dimension != b.dimension {
            return Err("Roads need two towns in the same dimension.");
        }
        let (i, j) = (r.town as i32, to as i32);
        if let Some(route) = w
            .routes
            .iter_mut()
            .find(|l| (l.road.a, l.road.b) == (i, j) || (l.road.a, l.road.b) == (j, i))
        {
            route.road.open = open;
        } else if open {
            let (pace, loss) = road_kind("road");
            let length = (f64::from(a.x) - f64::from(b.x))
                .hypot(f64::from(a.z) - f64::from(b.z))
                .max(1.);
            w.routes.push(Route {
                road: Road {
                    a: i,
                    b: j,
                    cargo_per_day: 32.,
                    loss,
                    open,
                    toll_permille: 0,
                },
                length,
                pace,
                owed: [0; 2],
                terrain: 1.,
                way: Way::Road,
                pass: false,
            });
        } else {
            return Err("These towns have no road to close.");
        }
    }
    Ok(())
}

fn run(mut w: World, r: &Request) -> Vec<Value> {
    let mut rows = Vec::new();
    let mut shipments = vec![];
    for _ in 0..r.days {
        let end = (w.time.div_euclid(DAY_TICKS) + 1) * DAY_TICKS;
        while w.time < end {
            let next = w.time + SLICE;
            let report = advance(&mut w, next);
            shipments.extend(report.sent);
            if !report.dawns.is_empty() {
                if let Some(params) = &r.snapshot.inflation {
                    let towns = w.places.iter().zip(&r.snapshot.towns).map(|(p, t)| {
                        (
                            t.tier.as_str(),
                            p.town.people,
                            p.town.treasury + p.people.iter().map(|q| q.purse).sum::<i64>(),
                        )
                    });
                    let (m, d) = params.census(towns);
                    w.price_level = params.day(w.price_level, m, d).level;
                }
            }
            // Clock rows persist stock to hundredths at each normal tick.
            for p in &mut w.places {
                for n in p.town.stock.values_mut() {
                    *n = (*n * 100.).round() / 100.;
                }
            }
        }
        rows.push(measures::day(&w, r, &shipments));
        shipments.clear();
    }
    rows
}

pub fn compare(bytes: &[u8]) -> Result<Value, &'static str> {
    let r: Request =
        serde_json::from_slice(bytes).map_err(|_| "Unreadable economy snapshot or scenario.")?;
    let w = load::world(&r.snapshot)?;
    if !(1..=60).contains(&r.days) || r.town >= w.places.len() || w.good(&r.good).is_none() {
        return Err("Pick a market, a good and 1–60 days.");
    }
    // Compare the loaded economy to the game's quotes before advancing either branch.
    let mut quotes = 0;
    let mut mismatches = 0;
    for (place, town) in w.places.iter().zip(&r.snapshot.towns) {
        for q in &town.market {
            quotes += 1;
            if w.good(&q.good).map(|g| w.price(place, g)) != Some(q.price) {
                mismatches += 1;
            }
        }
    }
    let mut changed = w.clone();
    apply(&mut changed, &r)?;
    Ok(json!({"opening":{"quotes":quotes,"mismatches":mismatches},"baseline":run(w,&r),"scenario":run(changed,&r)}))
}

// One worker owns one instance. Expose a single bounded buffer without raw-pointer dereferences.
thread_local! { static BUFFER:RefCell<Vec<u8>>=const {RefCell::new(Vec::new())}; }
#[unsafe(no_mangle)]
pub extern "C" fn reserve(n: usize) -> *mut u8 {
    if n > 32 * 1024 * 1024 {
        return std::ptr::null_mut();
    }
    BUFFER.with_borrow_mut(|v| {
        v.resize(n, 0);
        v.as_mut_ptr()
    })
}
#[unsafe(no_mangle)]
pub extern "C" fn simulate() -> usize {
    BUFFER.with_borrow_mut(|v| {
        let out = compare(v).unwrap_or_else(|e| json!({"error":e}));
        *v = serde_json::to_vec(&out).unwrap();
        v.len()
    })
}
#[unsafe(no_mangle)]
pub extern "C" fn result() -> *const u8 {
    BUFFER.with_borrow(|v| v.as_ptr())
}

#[unsafe(no_mangle)]
pub extern "C" fn price_ratio(stock: f64, target: f64) -> f64 {
    exile_sim_rules::econ::price_multiplier(stock, target)
}
#[unsafe(no_mangle)]
pub extern "C" fn demand(need: bool, ratio: f64) -> f64 {
    use exile_sim_rules::econ::{Kind, demand_share};
    demand_share(if need { Kind::Need } else { Kind::Want }, ratio)
}
