//! A closed-loop mill. The only world inputs are the placement clock and packed
//! position. All transfers and processing use the actual factory replay engine.
use super::{Line, edge, n, stage, store};

pub fn trace(start: i64, pos: i64) {
    let mut line = Line {
        id: "signal".into(),
        time: start,
        stores: vec![
            store("source", "FE", 4800, 4800),
            store("mill", "FE", 0, 16000),
            store("logs", "minecraft:stripped_oak_log", 12, 256),
            store("deck", "minecraft:stripped_oak_log", 0, 256),
            store("tables", "minecraft:oak_planks", 0, 12 * 256),
            store("chest", "minecraft:oak_planks", 0, 256),
        ],
        stages: vec![],
        belts: vec![],
    };
    let mut next = start + 100;
    let mut stock: Option<i64> = None;
    let mut latch = false;
    let mut error = "STARTING";
    let mut hold = false;
    let mut connected = true;
    for t in 1..=550 {
        let now = start + t;
        line.stages.clear();
        let mut produced = 0;
        // Block entities tick before LevelTickEvent.Post, then GameTest performs the operator inputs.
        if super::due(now, next, pos, 10) {
            next = now + 100;
            if error == "NONE" && latch && !hold {
                let count = 4
                    .min(n(&line, 3))
                    .min(n(&line, 1) / 400)
                    .min((3072 - n(&line, 4)) / 6);
                if count > 0 {
                    produced = count * 6;
                    line.stages.push(stage(
                        "cut",
                        vec![edge(1, count * 400), edge(3, count)],
                        vec![edge(4, produced)],
                    ));
                }
            }
        }
        let mut observed = stock;
        if now.rem_euclid(5) == 0 {
            error = if !connected {
                "DISCONNECTED"
            } else if let Some(value) = stock {
                latch = if latch { value <= 14 } else { value < 4 };
                "NONE"
            } else {
                "STARTING"
            };
            stock = Some(n(&line, 4) + produced);
        }
        if t == 155 || t == 230 {
            connected = t == 230;
            if !connected {
                error = "DISCONNECTED";
            }
            observed = stock; // changing an arm invalidates this tick's wire view
        }
        if t == 255 || t == 335 {
            hold = t == 255;
        }
        if t <= 6 {
            line.stages
                .push(stage("charge", vec![edge(0, 800)], vec![edge(1, 800)]));
            line.stages
                .push(stage("feed", vec![edge(2, 2)], vec![edge(3, 2)]));
        }
        let take = (n(&line, 4) + produced - 1).clamp(0, 2);
        if t >= 140 && take > 0 {
            line.stages
                .push(stage("export", vec![edge(4, take)], vec![edge(5, take)]));
        }
        line.check().unwrap();
        line.step(1);
        let [left, fe, logs, deck, table, out] = [0, 1, 2, 3, 4, 5].map(|i| n(&line, i));
        let input = 12 - logs;
        assert_eq!(left + fe + 400 * (input - deck), 4800);
        assert_eq!(table + out, 6 * (input - deck));
        let (sources, valid, measurement) = if !connected {
            (0, "DISCONNECTED", 0)
        } else if let Some(stock) = observed {
            (1, "NONE", stock * 1000)
        } else {
            (1, "STARTING", 0)
        };
        let demand = error == "NONE" && latch;
        let run = demand && !hold;
        let state = if !run {
            "IDLE"
        } else if fe < 400 || deck == 0 {
            "STARVED"
        } else if 3072 - table < 6 {
            "BLOCKED"
        } else {
            "WORKING"
        };
        println!(
            "{t},{input},{deck},{table},{out},{fe},{sources},{valid},{measurement},{error},{},{},{state},{next}",
            1000 * (demand as i32),
            run as i32
        );
    }
}
