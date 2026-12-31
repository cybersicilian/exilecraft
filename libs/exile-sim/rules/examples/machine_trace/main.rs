//! Reconstruct the independent tick schedule from the placement timestamp and packed controller location.
//! Consumes configuration and inputs only. No measured state is fed into a simulation step.
use exile_sim_rules::factory::batch::due;
use exile_sim_rules::factory::{Flow, Line, Stage, Store};
fn store(id: &str, good: &str, n: i64, max: i64) -> Store {
    Store {
        id: id.to_owned(),
        good: good.to_owned(),
        amount: n as f64,
        capacity: max as f64,
        whole: good != "FE",
    }
}
fn edge(i: usize, n: i64) -> Flow {
    Flow {
        store: i,
        per_tick: n as f64,
    }
}
fn stage(id: &str, takes: Vec<Flow>, gives: Vec<Flow>) -> Stage {
    Stage {
        id: id.to_owned(),
        kind: "machine".into(),
        takes,
        gives,
        stock: vec![],
        credit: vec![],
        craft: None, running: 0.,
    }
}
fn n(l: &Line, i: usize) -> i64 {
    let v = l.stores[i].amount;
    assert!((v - v.round()).abs() < 1e-8, "fractional amount in {i}");
    v.round() as i64
}
fn run(name: &str, start: i64, pos: i64) {
    let mill = name.starts_with("lumber_factory");
    let full = name.ends_with("_full");
    let source = if mill { 1600 } else { 20000 };
    let cap = if mill { 16000 } else { 24000 };
    // Exilecraft StackSizes::defaultSize(64) is 256. The sorting table holds 12 stacks.
    let table = 12 * 256;
    let initial = if full { table } else { 0 };
    let mut line = Line {
        id: name.to_owned(),
        time: start,
        stages: vec![],
        belts: vec![],
        stores: vec![
            store("a", "FE", source, 20000),
            store("b", "FE", source, 20000),
            store("machine", "FE", 0, cap),
            store(
                "stack",
                "minecraft:stripped_oak_log",
                if mill { 8 } else { 0 },
                64,
            ),
            store("deck", "minecraft:stripped_oak_log", 0, 64),
            store("table", "minecraft:oak_planks", initial, table),
            store("chest", "minecraft:oak_planks", 0, 512),
        ],
    };
    let mut next = start + 100;
    let mut enabled = true;
    let end = if mill { 325 } else { 15 };
    for t in 1..=end {
        let now = start + t;
        let left = n(&line, 0);
        let right = n(&line, 1);
        line.stages.clear();
        // NeoForge ticks the loaded block entity before the test's input events.
        if due(now, next, pos, 10) {
            next = now + 100;
            let count = 4
                .min(n(&line, 4))
                .min(n(&line, 2) / 400)
                .min((table - n(&line, 5)) / 6);
            if mill && enabled && count > 0 {
                line.stages.push(stage(
                    "saw",
                    vec![edge(4, count), edge(2, 400 * count)],
                    vec![edge(5, 6 * count)],
                ));
            }
        }
        if mill && !full && (t == 85 || t == 132) {
            enabled = t == 132;
        }
        let per_call = if mill { 800 } else { 1200 };
        for (i, rate) in [(0, 2500), (1, 16_384)] {
            if i == 1 && (3..7).contains(&t) {
                continue;
            }
            let asked = rate.min(5 * per_call);
            line.stages.push(stage(
                if i == 0 { "left" } else { "right" },
                vec![edge(i, asked)],
                vec![edge(2, asked)],
            ));
        }
        if mill {
            line.stages
                .push(stage("feed", vec![edge(3, 1)], vec![edge(4, 1)]));
            if t >= 140 {
                line.stages
                    .push(stage("extract", vec![edge(5, 1)], vec![edge(6, 1)]));
            }
        }
        line.check().unwrap();
        line.step(1);
        if t == 4 || t == 155 {
            line = serde_json::from_slice(&serde_json::to_vec(&line).unwrap()).unwrap();
        }
        let [a, b, fe, logs, stock, made, exported] = [0, 1, 2, 3, 4, 5, 6].map(|i| n(&line, i));
        let input = if mill { 8 - logs } else { 0 };
        assert_eq!(a + b + fe + (input - stock) * 400, source * 2);
        assert_eq!(made + exported, initial + 6 * (input - stock));
        let status = if !enabled {
            "IDLE"
        } else if stock == 0 || fe < 400 {
            "STARVED"
        } else if table - made < 6 {
            "BLOCKED"
        } else {
            "WORKING"
        };
        println!(
            "{name},{t},{},{},{a},{b},{fe},{input},{stock},{made},{exported},{status},{},{next}",
            left - a,
            right - b,
            enabled as i32
        );
    }
}
mod atlas;
mod client;
mod hand;
mod hearth;
mod native;
mod pem;
mod restart;
mod rotor;
mod signal;
mod strokes;
mod controls;
mod tour;
mod vessels;
mod wet;
fn main() {
    let args = std::env::args().collect::<Vec<_>>();
    if args[1] == "controls" {
        return controls::run();
    }
    if args[1] == "tour" {
        return tour::run();
    }
    if args[1] == "vessels" {
        return vessels::run(
            &args[2],
            args[3].parse().unwrap(),
            args[4].parse().unwrap(),
            args[5].parse().unwrap(),
            &args[6],
        );
    }
    if args[1] == "hearth" {
        return hearth::run(
            &args[2],
            args[3].parse().unwrap(),
            args[4].parse().unwrap(),
            args[5].parse().unwrap(),
        );
    }
    if args[1] == "wet" {
        return wet::run(&args[2], args[3].parse().unwrap(), args[4].parse().unwrap());
    }
    if args[1] == "strokes" {
        return strokes::run(&args[2]);
    }
    if args[1] == "atlas" {
        return atlas::run(&args[2], &args[3]);
    }
    if args[1] == "client" || args[1] == "client-stock" {
        let delivery = if args[1] == "client-stock" { 345 } else { 145 };
        return client::trace(args[2].parse().unwrap(), args[3].parse().unwrap(), delivery);
    }
    if args[1] == "rotor" {
        return rotor::direct();
    }
    if args[1] == "dynamo" {
        return rotor::electric();
    }
    if args[1] == "hand" {
        return hand::trace();
    }
    if args[1] == "signal" {
        return signal::trace(args[2].parse().unwrap(), args[3].parse().unwrap());
    }
    if args[1] == "pem" { return pem::run(args.get(2).map_or(38_000,|s|s.parse().unwrap())); }
    if args[1] == "restart" {
        return restart::trace(
            args[2].parse().unwrap(),
            args[3].parse().unwrap(),
            args[4].parse().unwrap(),
        );
    }
    if matches!(args[1].as_str(), "furnace" | "pulverizer" | "furnace-ports" | "pulverizer-ports") {
        return native::run(&args[1]);
    }
    assert!(matches!(
        &args[1][..],
        "machine_shop" | "lumber_factory" | "lumber_factory_full"
    ));
    run(&args[1], args[2].parse().unwrap(), args[3].parse().unwrap());
}
