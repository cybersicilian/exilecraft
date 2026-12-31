//! A survival operator turns the loaded riddle. The work store is cumulative paid stamina
//! at the instant of each turn. Passive regeneration between turns stays outside this meter.
use super::{Line, edge, n, stage, store};

pub fn trace() {
    let mut line = Line {
        id: "hand".into(),
        time: 0,
        stores: vec![
            store("supply", "minecraft:gravel", 12, 12),
            store("sieve", "minecraft:gravel", 0, 64),
            store("bed", "minecraft:flint", 0, 64),
            store("chest", "minecraft:flint", 0, 64),
            store("operator", "stamina", 100, 100),
        ],
        stages: vec![],
        belts: vec![],
    };
    let mut ready = 0;
    let mut next_in = 0;
    let mut next_out = 0;
    for t in 1..=196 {
        line.stages.clear();
        let held = (25..30).contains(&t);
        let crank = !(99..118).contains(&t);
        let reachable = t != 24;
        let skill = if t < 118 { 0 } else { 50 };
        let feed = i64::from(t >= next_in && n(&line, 0) > 0);
        if feed > 0 {
            line.stages
                .push(stage("inlet", vec![edge(0, 1)], vec![edge(1, 1)]));
            next_in = t + 8;
        }
        let effort = n(&line, 4);
        let requested = matches!(t, 2 | 24 | 25 | 30 | 31 | 70 | 106 | 118 | 154 | 186);
        let paid = i64::from(
            requested
                && reachable
                && crank
                && !held
                && t >= ready
                && n(&line, 1) + feed >= 3
                && n(&line, 2) < 64
                && effort >= 4,
        );
        if paid > 0 {
            line.stages.push(stage(
                "sift",
                vec![edge(1, 3), edge(4, 4)],
                vec![edge(2, 1)],
            ));
            let rhythm = if ready > 0 && t - ready <= 4 { 10 } else { 0 };
            ready = t + (40 * (100 - rhythm - skill / 5) + 99) / 100;
        }
        if t >= 120 && t >= next_out && n(&line, 2) + paid > 0 {
            line.stages
                .push(stage("outlet", vec![edge(2, 1)], vec![edge(3, 1)]));
            next_out = t + 8;
        }
        line.check().unwrap();
        line.step(1);
        let wait = (ready - t).max(0);
        let stock = n(&line, 1);
        let state = if held {
            "IDLE"
        } else if wait > 0 {
            "WORKING"
        } else if (1..3).contains(&stock) {
            "STARVED"
        } else {
            "IDLE"
        };
        assert_eq!(12 - n(&line, 0), stock + 3 * (n(&line, 2) + n(&line, 3)));
        println!(
            "{t},{},{stock},{},{},{},{wait},{},{},{state}",
            12 - n(&line, 0),
            n(&line, 2),
            n(&line, 3),
            (effort - n(&line, 4)) * 1000,
            i64::from(crank),
            i64::from(!held)
        );
    }
    assert_eq!((n(&line, 3), n(&line, 4)), (4, 84));
}
