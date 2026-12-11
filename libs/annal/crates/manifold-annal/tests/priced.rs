//! U9's first check (#3174): factory goods are priced in towns. A tool works in five regions of a 30-region world
//! sends its line's yearly output to the town's market; every tools price set in a supplied year cites the supply,
//! and the supply names the line; tools are cheaper where the works stand.

use annal_det::{Fix, Value};
use annal_model::Read;
use annal_slice::{ent, Config, World, TOOLS, YEAR_DAYS};
use annal_std_economy::{PRICED, SUPPLIED, GOOD, MARKET, SOURCE};
use manifold_annal::{hook, output, Works};
use manifold_core::{Flow, Line, Stage, Store};
use std::collections::BTreeMap;

/// Ore -> smelter (1 ore a tick, 1 ingot) -> smithy (4 ingots, 1 tool) -> tools, with `ore` delivered a year.
fn tool_line(ore: i64) -> Line {
    let rate = |n, d| Fix::ratio(n, d).unwrap();
    Line {
        time: 0,
        stores: vec![
            Store { good: 50, amount: ore, capacity: 1_000_000, matter: true },
            Store { good: 51, amount: 0, capacity: 640, matter: true },
            Store { good: TOOLS, amount: 0, capacity: 1_000_000, matter: true },
        ],
        stages: vec![
            Stage::new(1, vec![Flow { store: 0, per_tick: rate(1, 20) }], vec![Flow { store: 1, per_tick: rate(1, 20) }]),
            Stage::new(2, vec![Flow { store: 1, per_tick: rate(4, 40) }], vec![Flow { store: 2, per_tick: rate(1, 40) }]),
        ],
        belts: vec![],
        links: vec![],
    }
}

#[test]
fn factory_goods_are_priced_in_towns() {
    let year_ticks = u64::from(YEAR_DAYS) * 24_000;
    let (made, exact) = output(&tool_line(400), TOOLS, year_ticks);
    assert!(exact, "a two-stage line is solved by F3");
    // 1/20 a tick is not exact in Q32.32: the rates fall a hair short, so 400 ore make 99 whole tools, not 100.
    assert!((99..=100).contains(&made), "400 ore make about 100 tools: {made}");

    let works: Vec<Works> = (0..5).map(|r| Works { region: r * 6, entity: ent(12, u64::from(r)), good: TOOLS, line: tool_line(400) }).collect();
    let lines: BTreeMap<u64, u32> = works.iter().map(|w| (w.entity, w.region)).collect();
    let cfg = Config { seal_every: 25, ..Config::new(2_027, 30, 150, 4) };
    let mut w = World::new(cfg).unwrap();
    w.supply = Some(hook(works, year_ticks));
    for year in 0..cfg.years {
        w.year(year).unwrap();
    }
    w.log.seal().unwrap();
    let rows = w.log.rows().unwrap();
    let by_seq: BTreeMap<u64, &annal_store::Row> = rows.iter().map(|r| (r.seq, r)).collect();
    let role = |r: &annal_store::Row, k: u32| r.roles.iter().find(|(id, _)| *id == k).map(|(_, e)| *e);
    let (mut cited, mut near, mut far) = (0, Vec::new(), Vec::new());
    for r in rows.iter().filter(|r| r.kind == PRICED && role(r, GOOD) == Some(u64::from(TOOLS))) {
        let price = match w.schema.read(r).unwrap() {
            Read::Event { body: Value::List(v), .. } => match v[0] { Value::Int(p) => p, _ => unreachable!() },
            _ => unreachable!(),
        };
        let market = role(r, MARKET).unwrap();
        let supplies: Vec<_> = r.causes.iter().filter_map(|c| by_seq.get(c)).filter(|c| c.kind == SUPPLIED).collect();
        for s in &supplies {
            let line = role(s, SOURCE).unwrap();
            assert_eq!(ent(1, u64::from(lines[&line])), market, "the supply came from the market's own works");
            cited += 1;
        }
        if lines.values().any(|&reg| ent(1, u64::from(reg)) == market) { near.push(price) } else { far.push(price) }
    }
    let mean = |v: &[i64]| v.iter().sum::<i64>() / v.len().max(1) as i64;
    println!("tools prices: {cited} cite a factory supply; mean {} copper where the works stand ({} prices), {} elsewhere ({})", mean(&near), near.len(), mean(&far), far.len());
    assert!(cited > 100, "factory goods are priced in towns");
    assert!(mean(&near) < mean(&far), "tools are cheaper where they are made");
}
