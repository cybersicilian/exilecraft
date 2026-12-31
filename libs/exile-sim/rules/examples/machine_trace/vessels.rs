//! Two coupled storage tests. Only commissioned capacities, location, start
//! clock and ambient temperature are inputs. Original and alternate ports
//! receive the same real supplies and the same external transport schedule.
use super::{Line, edge, n, stage, store};
use exile_sim_rules::factory::batch::{Cycle, Quantity, Recipe, State};
use std::collections::BTreeMap;

fn recipe(take: &[(usize, u32)], give: &[(usize, u32)]) -> Recipe {
    let bill = |entries: &[(usize, u32)]| {
        entries
            .iter()
            .map(|&(store, units)| Quantity { store, units })
            .collect()
    };
    Recipe {
        consumes: bill(take),
        makes: bill(give),
        duration: 1,
    }
}

pub fn run(label: &str, start: i64, pos: i64, capacity: i64, air: &str) {
    let (key, variant) = label.rsplit_once('-').unwrap();
    assert!(matches!(variant, "1" | "2"));
    assert!(capacity >= 1000);
    let mut line = Line {
        id: label.to_owned(),
        time: start,
        stages: vec![],
        belts: vec![],
        stores: vec![],
    };
    match key {
        "latex_works" => latex(&mut line, pos, capacity),
        "biogas_digester" => digester(&mut line, pos, capacity, air),
        _ => panic!("unknown process {key}"),
    }
}

fn latex(l: &mut Line, pos: i64, capacity: i64) {
    l.stores = vec![
        store("line", "latex", 0, 8),
        store("bath", "water", 0, capacity),
        store("returns", "bowl", 0, 256),
        store("rack", "sheets", 0, 2),
        store("press", "FE", 0, 16000),
        store("tray", "plastic", 0, 0),
        store("bowls", "bowl", 0, 8),
        store("sheets", "plastic", 0, 2),
        store("tap", "latex", 8, 8),
        store("valve", "water", 500, 500),
        store("cable", "FE", 2000, 2000),
    ];
    let hang = recipe(&[(0, 8), (1, 500)], &[(2, 8), (3, 2)]);
    let press = recipe(&[(3, 1), (4, 1000)], &[(5, 1)]);
    let mut clock = Cycle::default();
    let mut ready = 0;
    let mut next = l.time + 100;
    let mut short = false;
    let mut full = false;
    let mut held = false;
    for t in 1..=1900 {
        let now = l.time + 1;
        let mut active = n(l, 3) > 0;
        if (active && now == ready) || super::due(now, next, pos, 20) {
            next = now + 100;
            if (1631..=1750).contains(&t) {
                held = active && n(l, 4) > 0;
            } else if active && now >= ready {
                if l.stores[5].capacity == 0. {
                    full = true;
                } else {
                    match clock.apply(l, &press, true).unwrap() {
                        State::Committed => {
                            eprintln!("{},{t},48,out:oritech:plastic_sheet:1", l.id)
                        }
                        State::Starved => short = true,
                        _ => panic!("unexpected press state"),
                    }
                }
            } else if !active && clock.apply(l, &hang, true).unwrap() == State::Committed {
                ready = now + 1200;
                eprintln!(
                    "{},{t},60,in:exile_wilderness:latex:8,out:minecraft:bowl:8,water:500",
                    l.id
                );
            }
        }
        if t == 1450 {
            l.stores[5].capacity = 256.;
        }
        l.stages.clear();
        let delivery = match t {
            1..=8 => Some((8, 0, 1)),
            150 | 151 => Some((9, 1, 250)),
            1550 | 1630 => Some((10, 4, 1000)),
            1850..=1857 => Some((2, 6, 1)),
            1860 | 1861 => Some((5, 7, 1)),
            _ => None,
        };
        if let Some((source, target, units)) = delivery {
            l.stages.push(stage(
                "transport",
                vec![edge(source, units)],
                vec![edge(target, units)],
            ));
        }
        l.check().unwrap();
        l.step(1);
        let [sap, mb, bowls, rack, fe, sheets, returns, sent] =
            [0, 1, 2, 3, 4, 5, 6, 7].map(|i| n(l, i));
        active = rack > 0;
        let dry = if active { (ready - now).max(0) } else { 0 };
        let clear = i64::from(t >= 1450);
        assert_eq!(sap + 4 * (rack + sheets + sent) + n(l, 8), 8);
        assert_eq!(mb + n(l, 9) + 250 * (rack + sheets + sent), 500);
        assert_eq!(bowls + returns, 4 * (rack + sheets + sent));
        assert_eq!(fe + 1000 * (sheets + sent) + n(l, 10), 2000);
        println!("{t},{sap},{mb},{bowls},{rack},{dry},{fe},{sheets},{returns},{sent},{clear}");
    }
    assert!(full && short && held && n(l, 7) == 2 && n(l, 6) == 8);
}

fn digester(l: &mut Line, pos: i64, capacity: i64, air: &str) {
    // Substrate in tenths. Reserve only whole input items. Account for
    // sludge separately from the hold-up inside the gas dome.
    l.stores = vec![
        store("feed", "rich", 0, 256),
        store("small", "seeds", 0, 256),
        store("mix", "load", 0, 640),
        store("dome", "methane", capacity, capacity),
        store("customer", "methane", 0, 1000),
        store("residue", "sludge", 0, 8),
        store("meal", "meal", 0, 64),
        store("field", "meal", 0, 64),
        store("scraps", "rich", 63, 64),
        store("sacks", "seeds", 4, 4),
    ];
    let weather: BTreeMap<i64, f64> = std::fs::read_to_string(air)
        .unwrap()
        .lines()
        .map(|line| {
            let (stamp, temp) = line.split_once(',').unwrap();
            (stamp.parse().unwrap(), temp.parse().unwrap())
        })
        .collect();
    let start = l.time;
    let mut next = start + 400;
    let mut period = 400i64;
    let feed_rich = recipe(&[(0, 1)], &[(2, 10)]);
    let feed_seed = recipe(&[(1, 1)], &[(2, 3)]);
    let gas = recipe(&[(2, 10)], &[(3, 250), (5, 1)]);
    let meal = recipe(&[(5, 4)], &[(6, 1)]);
    let mut stalled = false;
    for t in 1..=20800 {
        let now = start + t;
        if super::due(now, next, pos, 20) {
            let temp = weather[&t];
            let speed = ((temp - 5.) / 25.).clamp(0.1, 1.) as f32;
            period = (400f32 / speed).round() as i64;
            next = now + period;
            let mut effects = String::new();
            for (job, id) in [(&feed_rich, "rotten_flesh"), (&feed_seed, "wheat_seeds")] {
                let mut count = 0;
                while Cycle::default().apply(l, job, true).unwrap() == State::Committed {
                    count += 1;
                }
                if count > 0 {
                    effects.push_str(&format!(",in:minecraft:{id}:{count}"));
                }
            }
            match Cycle::default().apply(l, &gas, true).unwrap() {
                State::Committed => {
                    if Cycle::default().apply(l, &meal, true).unwrap() == State::Committed {
                        effects.push_str(",out:minecraft:bone_meal:1");
                    }
                    effects.push_str(",gas:250");
                }
                State::Blocked => stalled = true,
                other => panic!("unexpected digester {other:?}"),
            }
            if !effects.is_empty() {
                eprintln!("{},{t},100{effects}", l.id);
            }
        }
        l.stages.clear();
        let delivery = match t {
            1..=63 => Some((8, 0, 1)),
            64..=67 => Some((9, 1, 1)),
            501..=504 => Some((3, 4, 250)),
            20700 => Some((6, 7, 1)),
            _ => None,
        };
        if let Some((source, target, units)) = delivery {
            l.stages.push(stage(
                "external",
                vec![edge(source, units)],
                vec![edge(target, units)],
            ));
        }
        l.check().unwrap();
        l.step(1);
        let [rich, seeds, mix, dome, sent, residue, meal_out, field] =
            [0, 1, 2, 3, 4, 5, 6, 7].map(|i| n(l, i));
        let used = residue + 4 * (meal_out + field);
        assert_eq!(
            10 * (rich + n(l, 8)) + 3 * (seeds + n(l, 9)) + mix + 10 * used,
            642
        );
        assert_eq!(dome + sent, capacity + 250 * used);
        if t == 430 {
            assert_eq!((mix, seeds), (639, 1));
        }
        println!(
            "{t},{rich},{seeds},{mix},{dome},{sent},{residue},{meal_out},{field},{period},{}",
            next - start
        );
    }
    assert!(stalled && n(l, 7) == 1 && n(l, 3) == capacity && n(l, 2) == 602);
}
