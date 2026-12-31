//! A paused saw with three admitted logs. Only the two launch clocks and controller
//! position cross from the test world. No serialized game state enters the prediction.
use super::{Line, edge, n, stage, store};

pub fn trace(start: i64, again: i64, position: i64) {
    let mut line = Line {
        id: "restart".into(),
        stages: vec![],
        belts: vec![],
        time: start,
        stores: vec![
            store("in", "minecraft:stripped_oak_log", 3, 64),
            store("motor", "FE", 1200, 16000),
            store("out", "minecraft:oak_planks", 0, 3072),
        ],
    };
    let mut next = start + 100;
    let mut enabled = false;
    for (phase, clock, end) in [("save", start, 12), ("resume", again, 250)] {
        if phase == "resume" {
            let saved = serde_json::to_vec(&(line, next, enabled)).unwrap();
            (line, next, enabled) = serde_json::from_slice(&saved).unwrap();
            line.time = clock;
        }
        for tick in 0..=end {
            let now = clock + tick;
            if tick > 0 {
                line.stages.clear();
                if super::due(now, next, position, 10) {
                    next = now + 100;
                    let batch = 4.min(n(&line, 0)).min(n(&line, 1) / 400);
                    if enabled && batch > 0 {
                        line.stages.push(stage(
                            "saw",
                            vec![edge(0, batch), edge(1, 400 * batch)],
                            vec![edge(2, 6 * batch)],
                        ));
                    }
                }
                line.check().unwrap();
                line.step(1);
            }
            if phase == "resume" && tick == 15 {
                enabled = true;
            }
            let (stock, charge, planks) = (n(&line, 0), n(&line, 1), n(&line, 2));
            assert_eq!(stock * 6 + planks, 18);
            assert_eq!(stock * 400, charge);
            let state = if !enabled {
                "IDLE"
            } else if stock == 0 {
                "STARVED"
            } else {
                "WORKING"
            };
            println!(
                "{phase},{tick},{now},{position},{charge},{stock},{planks},{state},{},{next}",
                enabled as i32
            );
        }
    }
    assert_eq!(n(&line, 2), 18);
}
