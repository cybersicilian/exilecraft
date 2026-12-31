//! Historical client and client-stock captures use the staggered V50 clock.
//! Preserve their original reference schedule when replaying saved observations.
use super::{Line, edge, n, stage, store};

pub fn trace(start: i64, pos: i64, delivery: i64) {
    let mut line = Line {
        id: "client_mill".into(),
        time: start,
        stages: vec![],
        belts: vec![],
        stores: vec![
            store("pile", "minecraft:stripped_oak_log", 12, 12),
            store("deck", "minecraft:stripped_oak_log", 0, 3072),
            store("cable", "FE", 4800, 4800),
            store("motor", "FE", 0, 16000),
            store("table", "minecraft:oak_planks", 0, 3072),
            store("delivery", "minecraft:oak_planks", 0, 256),
        ],
    };
    let mut due = start + 100;
    for tick in 1..=545 {
        let now = start + tick;
        line.stages.clear();
        if now >= due && now.wrapping_add(pos).rem_euclid(10) == 0 {
            due = now + 100;
            let count = 4.min(n(&line, 1)).min(n(&line, 3) / 400);
            if count > 0 {
                line.stages.push(stage(
                    "blade",
                    vec![edge(1, count), edge(3, 400 * count)],
                    vec![edge(4, 6 * count)],
                ));
            }
        }
        if tick >= delivery {
            line.stages
                .push(stage("output", vec![edge(4, 1)], vec![edge(5, 1)]));
        }
        if tick >= 145 {
            line.stages
                .push(stage("input", vec![edge(0, 1)], vec![edge(1, 1)]));
            line.stages
                .push(stage("electric", vec![edge(2, 200)], vec![edge(3, 200)]));
        }
        line.check().unwrap();
        line.step(1);
        let [pile, logs, cable, charge, table, delivered] = [0, 1, 2, 3, 4, 5].map(|i| n(&line, i));
        let feed = 12 - pile;
        let power = 4800 - cable;
        let state = if logs == 0 || charge < 400 {
            "STARVED"
        } else {
            "WORKING"
        };
        assert_eq!(power, charge + 400 * (feed - logs));
        assert_eq!(table + delivered, 6 * (feed - logs));
        println!("{tick},{feed},{power},{logs},{table},{delivered},{charge},{state},{due}");
    }
}
