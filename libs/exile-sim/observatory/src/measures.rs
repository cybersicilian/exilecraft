use super::Request;
use exile_sim_rules::econ::{Kind, demand_share, life::*, policy::utility, price_multiplier};
use serde_json::{Value, json};

fn distribution(mut cash: Vec<i64>) -> (f64, Vec<f64>) {
    cash.sort_unstable();
    let n = cash.len() as f64;
    let total = cash.iter().map(|v| *v as f64).sum::<f64>();
    if total <= 0. {
        return (0., vec![]);
    }
    let g = cash
        .iter()
        .enumerate()
        .map(|(i, x)| (2. * (i + 1) as f64 - n - 1.) * *x as f64)
        .sum::<f64>()
        / (n * total);
    let mut points = vec![0.];
    let mut sum = 0.;
    for (i, x) in cash.iter().enumerate() {
        sum += *x as f64;
        if (i + 1) * 100 / cash.len() > i * 100 / cash.len() {
            points.push(sum / total);
        }
    }
    (g, points)
}

pub fn day(w: &World, r: &Request, ships: &[Caravan]) -> Value {
    let mut cash = vec![];
    let mut wages = 0;
    let mut treasury = 0;
    let mut taxes = 0;
    let mut relief = 0;
    let mut debt = 0;
    let mut spent = 0;
    let mut employed = 0;
    let mut adults = 0;
    let mut nominal = 0.;
    let mut real = 0.;
    let mut cost = 0.;
    let mut reference = 0.;
    let mut industries = std::collections::BTreeMap::new();
    for (p, base) in w.places.iter().zip(&r.snapshot.towns) {
        treasury += p.town.treasury;
        wages += p.wages;
        taxes += p.tally.taxes;
        relief += p.tally.transfers;
        debt += p.tally.arrears;
        spent += p.spent;
        for q in &p.people {
            cash.push(q.purse);
            if !q.child {
                adults += 1;
                if q.made > 0. {
                    employed += 1;
                }
            }
        }
        for (id, u) in &p.tally.output {
            if let Some(g) = w.good(id) {
                let value = *u * w.price(p, g) as f64;
                nominal += value;
                real += *u * g.base as f64;
                *industries.entry(id).or_insert(0.) += value;
            }
        }
        // Laspeyres index. Hold both quantities and reference prices at the starting frame.
        for m in &base.market {
            if let Some(g) = w.good(&m.good) {
                reference += m.per_day * m.price as f64;
                cost += m.per_day * household_price(w, p, g).0 as f64;
            }
        }
    }
    let money = treasury + cash.iter().sum::<i64>();
    let (gini, lorenz) = distribution(cash);
    let p = &w.places[r.town];
    let g = w.good(&r.good).unwrap();
    let (price, _) = household_price(w, p, g);
    let stock = p.town.stock(&r.good);
    let target = p.town.target(g);
    let mut exports = 0;
    let mut imports = 0;
    for ship in ships {
        if ship.from == p.town.id {
            exports += ship.paid - ship.toll;
        }
        if ship.to == p.town.id {
            imports += ship.paid;
        }
    }
    let people: Vec<_> = p
        .people
        .iter()
        .map(|q| {
            let recipe = w.today(&p.town, &q.trade);
            let (inputs, margin) = recipe
                .map(|(rc, _)| {
                    let inputs = rc
                        .inputs
                        .iter()
                        .filter_map(|(id, n)| Some(*n * w.price(p, w.good(id)?) as f64))
                        .sum::<f64>();
                    (
                        inputs,
                        w.good(&rc.product)
                            .map_or(0., |x| w.price(p, x) as f64)
                            - inputs,
                    )
                })
                .unwrap_or_default();
            json!([
                q.trade,
                q.purse,
                q.wage,
                q.made,
                q.needs_met,
                q.wants_met,
                inputs,
                margin,
                q.child
            ])
        })
        .collect();
    let markets: Vec<_> = w
        .places
        .iter()
        .map(|t| {
            let stock = t.town.stock(&g.id);
            let px = w.price(t, g);
            let spare = (stock - t.town.kept(g)).floor().max(0.);
            let bid = (t.town.target(g) - stock)
                .ceil()
                .max(0.)
                .min((t.town.treasury.max(0) / px) as f64);
            json!([px, spare, bid, t.town.treasury, t.wages, t.spent])
        })
        .collect();
    let curves: Vec<_> = (1..=64)
        .map(|i| {
            let ratio = i as f64 / 16.;
            let limit = g.base as f64 * w.local_level(p) * ratio;
            let mut bids = 0.;
            let mut asks = 0.;
            let mut personal = 0.;
            let mut benefit = 0.;
            for t in &w.places {
                let hand = t.town.stock(&g.id);
                let aim = t.town.target(g);
                // Invert the game's stock curve by binary search including its price floor and ceiling.
                let mut lo = 0.;
                let mut hi = aim * 12. + hand + 1.;
                for _ in 0..32 {
                    let mid = (lo + hi) / 2.;
                    if price_multiplier(mid, aim) * w.local_level(t) > ratio * w.local_level(p) {
                        lo = mid;
                    } else {
                        hi = mid;
                    }
                }
                asks += (hand - hi.max(t.town.kept(g))).max(0.);
                bids += (lo.min(aim) - hand)
                    .max(0.)
                    .min(t.town.treasury.max(0) as f64 / limit.max(1.));
            }
            for q in &p.people {
                if let Some(a) = q.appetite.get(&r.good).filter(|a| a.per_day > 0.) {
                    let mut amount = a.per_day * demand_share(a.kind, ratio);
                    if a.kind == Kind::Want {
                        amount = amount.min(q.purse as f64 / limit.max(1.));
                    }
                    personal += amount;
                    benefit += utility(a.kind, amount / a.per_day);
                }
            }
            json!([limit, asks, bids, personal, benefit])
        })
        .collect();
    json!({"price":price,"stock":stock,"target":target,"nominal":nominal,"real":real,
        "cpi":if reference>0.{Some(100.*cost/reference)}else{None},"level":w.price_level,
        "money":money,"velocity":if money>0{Some(spent as f64/money as f64)}else{None},
        "gini":gini,"lorenz":lorenz,"wages":wages,"spent":spent,"taxes":taxes,"relief":relief,
        "treasury":treasury,"arrears":debt,"employment":if adults>0 {Some(100.*employed as f64/adults as f64)}else{None},
        "imports":imports,"exports":exports,"balance":exports-imports,"utility":p.tally.utility,"people":people,
        "industries":industries,"markets":markets,"curves":curves})
}

#[test]
fn distribution_extremes() {
    assert_eq!(distribution(vec![1, 1, 1]).0, 0.);
    assert_eq!(distribution(vec![9, 0]).0, 0.5);
}
