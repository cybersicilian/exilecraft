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
                craft: None, running: 0.,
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

#[test]
fn primitive_materials_and_clearance() {
    use exile_sim_rules::factory::frame::{Fitting, Material, Pattern};
    use std::collections::{BTreeMap, BTreeSet};
    let path = std::env::var("EXILE_FRAME_PATTERNS").unwrap_or_else(|_| {
        "../../../mods/exile-core/src/main/resources/data/exile_core/exile/interface_frames.json".into()
    });
    let plans: BTreeMap<String, Pattern> =
        serde_json::from_str(&std::fs::read_to_string(path).unwrap()).unwrap();
    let p = &plans["exile_core:gravel_riddle"];
    let make = |id: &str| Material {
        id: id.to_string(),
        tags: BTreeSet::new(),
    };
    for rotation in 0..4 {
        let turn = |mut x: i32, mut z: i32| {
            for _ in 0..rotation {
                (x, z) = (-z, x);
            }
            [x, z]
        };
        let cell = |x, y| [turn(x, 0)[0], y, turn(x, 0)[1]];
        let mut stock = BTreeMap::from([
            (cell(-1, -1), make("minecraft:cobblestone")),
            (cell(0, -1), make("minecraft:stripped_oak_log")),
            (cell(1, -1), make("minecraft:cobblestone")),
            (cell(0, 0), make("exile_core:riddle_mesh")),
            (cell(-1, 0), make("exile_core:primitive_machine_frame")),
            (cell(1, 0), make("exile_core:brass_machine_frame")),
        ]);
        let plate = |x, dx, dz, role: &str| Fitting {
            offset: cell(x, 0),
            face: turn(dx, dz),
            role: role.into(),
        };
        let faces = [
            plate(-1, -1, 0, "input"),
            plate(1, 1, 0, "output"),
            plate(1, 0, 1, "panel"),
            plate(-1, 0, -1, "relay"),
        ];
        let clear = BTreeSet::new();
        p.validate_build(rotation, &stock, &faces, &clear).unwrap();
        let mut log = make("minecraft:birch_log");
        log.tags.insert("minecraft:logs".into());
        stock.insert(cell(0, -1), log);
        p.validate_build(rotation, &stock, &faces, &clear).unwrap();
        let blocked = BTreeSet::from([(cell(1, 0), turn(1, 0))]);
        assert_eq!(
            p.validate_build(rotation, &stock, &faces, &blocked),
            Err("blocked connection")
        );
        stock.insert(cell(0, -1), make("minecraft:dirt"));
        assert_eq!(
            p.validate_build(rotation, &stock, &faces, &clear),
            Err("incompatible material")
        );
        stock.insert(cell(0, -1), make("minecraft:stripped_oak_log"));
        stock.insert(cell(-1, 0), make("minecraft:oak_log"));
        assert_eq!(
            p.validate_build(rotation, &stock, &faces, &clear),
            Err("wrong structural grade")
        );
    }
}

/// Reconstruct every rotated design from its parameters including the retained parts.
/// Every simultaneous installation includes the operator station and an expansion.
#[test]
fn all_layouts() {
    use exile_sim_rules::factory::frame::{Fitting, Material, Pattern};
    use serde::Deserialize;
    use std::collections::{BTreeMap, BTreeSet};
    #[derive(Deserialize)]
    struct Blueprint {
        controller: char,
        frame: char,
        layers: Vec<Vec<String>>,
        grades: Vec<String>,
        choices: BTreeMap<char, Vec<String>>,
        ports: BTreeMap<String, String>,
        arrangements: Vec<Vec<Fitting>>,
    }
    let path = std::env::var("EXILE_FRAME_PATTERNS").unwrap_or_else(|_| {
        "../../../mods/exile-core/src/main/resources/data/exile_core/exile/interface_frames.json".into()
    });
    let source = std::fs::read_to_string(path).unwrap();
    let plans: BTreeMap<String, Pattern> = serde_json::from_str(&source).unwrap();
    let blueprints: BTreeMap<String, Blueprint> = serde_json::from_str(&source).unwrap();
    assert_eq!(plans.len(), 90);
    for (name, pattern) in plans {
        let bp = &blueprints[&name];
        assert!(bp.arrangements.len() >= 2);
        let (cx, cy, cz) = bp
            .layers
            .iter()
            .enumerate()
            .find_map(|(y, l)| {
                l.iter().enumerate().find_map(|(z, row)| {
                    row.find(bp.controller)
                        .map(|x| (x as i32, y as i32, z as i32))
                })
            })
            .unwrap();
        for rot in 0..4 {
            let turn = |[mut x, mut z]: [i32; 2]| {
                for _ in 0..rot {
                    (x, z) = (-z, x);
                }
                [x, z]
            };
            let transform = |[x, y, z]: [i32; 3]| {
                let [x, z] = turn([x, z]);
                [x, y, z]
            };
            let mut materials = BTreeMap::new();
            for (y, layer) in bp.layers.iter().enumerate() {
                for (z, row) in layer.iter().enumerate() {
                    for (x, key) in row.chars().enumerate() {
                        if key == ' ' {
                            continue;
                        }
                        let mut block = Material::default();
                        if key == bp.frame {
                            block.id = format!("exile_core:{}_machine_frame", bp.grades[0]);
                        } else {
                            match bp.choices[&key][0].as_str() {
                                "air" | "any" => block.id = "minecraft:air".into(),
                                s if s.starts_with('#') => {
                                    block.id = "test:resolved".into();
                                    block.tags.insert(s[1..].to_string());
                                }
                                exact => block.id = exact.to_string(),
                            }
                        }
                        let p = transform([x as i32 - cx, y as i32 - cy, z as i32 - cz]);
                        materials.insert(p, block);
                    }
                }
            }
            for arrangement in &bp.arrangements {
                let fits: Vec<_> = arrangement
                    .iter()
                    .cloned()
                    .map(|mut face| {
                        face.offset = transform(face.offset);
                        face.face = turn(face.face);
                        face
                    })
                    .collect();
                assert!(
                    bp.ports
                        .keys()
                        .all(|role| fits.iter().any(|f| &f.role == role))
                );
                assert!(fits.iter().any(|f| f.role == "panel"));
                if name == "exile_core:gravel_riddle" {
                    assert!(fits.len() >= bp.ports.len() + 2);
                    assert!(bp.arrangements.iter().any(|a| a.iter().any(|f| f.role == "signal")));
                    assert!(bp.arrangements.iter().any(|a| a.iter().filter(|f| f.role == "input").count() == 2));
                } else {
                    let powered = bp.ports.contains_key("receiver") || bp.ports.contains_key("generator");
                    let extras = if powered { 2 } else { 3 };
                    assert!(fits.len() >= bp.ports.len() + extras);
                    if powered {
                        assert_eq!(fits.iter().filter(|f| f.role == "panel").count(), 1);
                    }
                }
                assert!(fits.iter().all(|f| !matches!(f.role.as_str(), "meter" | "relay")));
                let mut clear = BTreeSet::new();
                for f in &fits {
                    let [x, y, z] = f.offset;
                    let [dx, dz] = f.face;
                    let (foot, head) = if f.role == "panel" || f.role == "crank" {
                        assert!(y + cy as i32 <= 2);
                        (-(cy as i32), y.max(1 - cy as i32))
                    } else {
                        (y, y)
                    };
                    for d in 1..=2 {
                        for height in foot..=head {
                            assert!(
                                clear.insert([x + d * dx, height, z + d * dz]),
                                "{name} aisle blocked"
                            );
                        }
                    }
                }
                pattern
                    .validate_build(rot, &materials, &fits, &BTreeSet::new())
                    .unwrap_or_else(|e| panic!("{name} orientation {rot}: {e}"));
                let blocked = BTreeSet::from([(fits[0].offset, fits[0].face)]);
                assert_eq!(
                    pattern.validate_build(rot, &materials, &fits, &blocked),
                    Err("blocked connection")
                );
            }
        }
    }
}
