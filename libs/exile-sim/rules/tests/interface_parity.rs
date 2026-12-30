use exile_sim_rules::factory::{Flow, Line, Stage, Store};

/// One step per tick because independent physical ports can contend for one final FE.
/// Compare to tools/multiblocks/InterfaceParity.java with the trace env var enabled.
#[test]
fn shared_receiver() {
    let mut trace = String::new();
    for a in [0, 3, 100] {
        for b in [0, 17, 100] {
            for room in [0, 1, 37, 100] {
                for left in [0, 7, 50] {
                    for right in [0, 13, 60] {
                        replay([a, b], room, [left, right], &mut trace);
                    }
                }
            }
        }
    }
    if let Ok(file) = std::env::var("EXILE_INTERFACE_JAVA_TRACE") {
        assert_eq!(trace, std::fs::read_to_string(file).unwrap());
    }
}

fn replay([a, b]: [i32; 2], room: i32, [left, right]: [i32; 2], trace: &mut String) {
    use std::fmt::Write;
    let mut line = Line {
        id: "two receivers".into(),
        time: 0,
        belts: vec![],
        stores: [a, b, 100 - room]
            .into_iter()
            .enumerate()
            .map(|(i, n)| Store {
                id: format!("s{i}"),
                good: "FE".into(),
                amount: n.into(),
                capacity: 100.,
                whole: false,
            })
            .collect(),
        stages: [left, right]
            .into_iter()
            .enumerate()
            .map(|(i, rate)| Stage {
                id: format!("port{i}"),
                kind: "power".into(),
                takes: vec![Flow {
                    store: i,
                    per_tick: rate.into(),
                }],
                gives: vec![Flow {
                    store: 2,
                    per_tick: rate.into(),
                }],
                stock: vec![],
                credit: vec![],
                running: 0.,
            })
            .collect(),
    };
    line.check().unwrap();
    let mut total = (a + b + 100 - room) as f64;
    let mut demand = false;
    for tick in 0..6 {
        if tick == 2 {
            let removed = line.stores[2].amount.min(13.);
            line.stores[2].amount -= removed;
            total -= removed;
            line = serde_json::from_str(&serde_json::to_string(&line).unwrap()).unwrap();
            line.check().unwrap();
        }
        line.step(1);
        let amounts = line.stores.iter().map(|s| s.amount).collect::<Vec<_>>();
        assert!((amounts.iter().sum::<f64>() - total).abs() < 1e-8);
        assert!(
            amounts
                .iter()
                .all(|&n| (-1e-8..=100.00000001).contains(&n) && (n - n.round()).abs() < 1e-8)
        );
        let n = |i: usize| amounts[i].round() as i32;
        if tick % 5 == 0 {
            demand = if demand { n(2) < 80 } else { n(2) <= 20 };
        }
        writeln!(
            trace,
            "{a},{b},{room},{left},{right},{tick},{},{},{},{}",
            i32::from(demand),
            n(0),
            n(1),
            n(2)
        )
        .unwrap();
    }
}

#[test]
fn frame_eligibility() {
    use exile_sim_rules::factory::frame::{Fitting, Pattern};
    use std::collections::{BTreeMap, BTreeSet};
    let path = std::env::var("EXILE_FRAME_PATTERNS").unwrap_or_else(|_| {
        "../../../mods/exile-core/src/main/resources/data/exile_core/exile/interface_frames.json".into()
    });
    let source = std::fs::read_to_string(path).unwrap();
    let plans: BTreeMap<String, Pattern> = serde_json::from_str(&source).unwrap();
    for rotation in 0..4 {
        let turn = |mut x: i32, mut z: i32| {
            for _ in 0..rotation {
                (x, z) = (-z, x);
            }
            [x, z]
        };
        let at = |x, z| {
            let [a, b] = turn(x, z);
            [a, 0, b]
        };
        let shop = &plans["exile_core:machine_shop"];
        let mut frames = BTreeSet::from([-2, -1, 1, 2].map(|x| at(x, 1)));
        let fitting = |x, role: &str| Fitting {
            offset: at(x, 1),
            role: role.into(),
            face: turn(0, 1),
        };
        let pair = [fitting(-2, "receiver"), fitting(-1, "receiver")];
        shop.validate(rotation, &frames, &pair).unwrap();
        // A corner can support two different working faces. It is still one physical frame.
        let side = Fitting {
            face: turn(-1, 0),
            ..fitting(-2, "output")
        };
        let faces = [pair[0].clone(), side.clone()];
        shop.validate(rotation, &frames, &faces).unwrap();
        let other_slot = Fitting {
            role: "input".into(),
            ..side.clone()
        };
        assert!(
            shop.validate(rotation, &frames, &[side, other_slot])
                .is_err()
        );
        let panels = [fitting(1, "panel"), fitting(2, "panel")];
        shop.validate(rotation, &frames, &panels).unwrap();
        for bad in [
            fitting(0, "panel"),
            fitting(3, "input"),
            fitting(1, "generator"),
            Fitting {
                face: turn(0, -1),
                ..fitting(1, "panel")
            },
        ] {
            assert!(shop.validate(rotation, &frames, &[bad]).is_err());
        }
        assert!(
            shop.validate(rotation, &frames, &[pair[0].clone(), pair[0].clone()])
                .is_err()
        );
        frames.remove(&at(1, 1));
        assert!(shop.validate(rotation, &frames, &pair).is_err());
        let reactor = &plans["exile_core:fusion_reactor"];
        let ring = BTreeSet::from([at(0, -4), at(-2, 0), at(2, 0)]);
        let reserved = Fitting {
            offset: at(0, -4),
            face: turn(0, -1),
            role: "panel".into(),
        };
        assert!(reactor.validate(rotation, &ring, &[reserved]).is_err());
        let generator = Fitting {
            offset: at(2, 0),
            face: turn(0, 1),
            role: "generator".into(),
        };
        reactor.validate(rotation, &ring, &[generator]).unwrap();
    }
}
