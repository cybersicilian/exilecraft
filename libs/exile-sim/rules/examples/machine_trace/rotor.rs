//! Independent replay of two separate game rigs. Whole FE are rounded down at
//! generation. The direct rig tracks shaft angle, with excess rotation lost to slip.
use super::{Line, edge, n, stage, store};

pub fn direct() {
    let mut line = Line {
        id: "direct".into(),
        time: 0,
        stores: vec![
            store("supply", "minecraft:gravel", 6, 6),
            store("sieve", "minecraft:gravel", 0, 64),
            store("revolution", "rpm_ticks", 0, 1200),
            store("bed", "minecraft:flint", 0, 64),
            store("motor", "rpm_ticks", 64 * 242, 64 * 242),
        ],
        stages: vec![],
        belts: vec![],
    };
    let mut ready = 0;
    for t in 1..=242 {
        line.stages.clear();
        let held = (49..=96).contains(&t);
        let connected = t > 16 && !(114..=123).contains(&t);
        let blocked = (27..=38).contains(&t);
        let load = if connected && !held && ready <= t && n(&line, 1) >= 3 {
            2
        } else {
            0
        };
        let rpm = if load > 0 && !blocked { 64 } else { 0 };
        let received = rpm.min(1200 - n(&line, 2));
        if rpm > 0 {
            line.stages
                .push(stage("shaft", vec![edge(4, rpm)], vec![edge(2, received)]));
            if n(&line, 2) + received == 1200 {
                line.stages.push(stage(
                    "stroke",
                    vec![edge(1, 3), edge(2, 1200)],
                    vec![edge(3, 1)],
                ));
                ready = t + 40;
            }
        }
        if t <= 2 {
            line.stages
                .push(stage("feed", vec![edge(0, 3)], vec![edge(1, 3)]));
        }
        line.check().unwrap();
        line.step(1);
        let wait = (ready - t).max(0);
        let torque = load + if blocked { 1_000_000 } else { 0 };
        let state = if wait > 0 && !(48..96).contains(&t) {
            "WORKING"
        } else {
            "IDLE"
        };
        assert_eq!(6, n(&line, 0) + n(&line, 1) + 3 * n(&line, 3));
        println!(
            "{t},{},{},{},{rpm},{},{received},{torque},{},{wait},{},{state}",
            6 - n(&line, 0),
            n(&line, 1),
            n(&line, 3),
            rpm * load * 10,
            n(&line, 2),
            i64::from(!(48..96).contains(&t))
        );
    }
}

pub fn electric() {
    let mut line = Line {
        id: "alternators".into(),
        time: 0,
        stores: vec![
            store("mill", "FE", 0, 16000),
            store("slow", "J", 512 * 242, 512 * 242),
            store("fast", "J", 8192 * 242, 8192 * 242),
            store("loss", "J", 0, 8704 * 242),
        ],
        stages: vec![],
        belts: vec![],
    };
    for t in 1..=242 {
        line.stages.clear();
        let mut space = 16000 - n(&line, 0);
        let mut handles = vec![];
        // Both shafts see the same start-of-tick capacity. The lower X cell settles first.
        let loaded = space > 0 && !(41..=60).contains(&t);
        for (motor, nominal) in [(1, 16), (2, 256)] {
            let rpm = if loaded { nominal } else { 0 };
            let stress = if loaded { 64 } else { 0 };
            let watts = rpm * stress * 10;
            let fe = (rpm * 72 / 256).min(space);
            space -= fe;
            if watts > 0 {
                line.stages.push(stage(
                    "alternator",
                    vec![edge(motor, watts / 20)],
                    vec![edge(0, fe), edge(3, watts / 20 - fe * 100)],
                ));
            }
            handles.push((format!("{rpm},{watts},{fe}"), stress));
        }
        line.check().unwrap();
        line.step(1);
        assert_eq!(
            8704 * 242,
            n(&line, 0) * 100 + n(&line, 1) + n(&line, 2) + n(&line, 3)
        );
        println!(
            "{t},{},{},{},{},{}",
            handles[1].0,
            handles[0].0,
            n(&line, 0),
            handles[1].1,
            handles[0].1
        );
    }
}
