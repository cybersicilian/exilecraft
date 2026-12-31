//! Compare actual chamber tick order against a reference installation.
//! Inputs are a selected drawing, controller clock origin, location and fuel.
//! Do not consult measured heat, inventory, payment time or motor states.
use super::{Line, edge, n, stage, store};
use exile_sim_rules::factory::batch::{Cycle, Quantity, Recipe, State};
use exile_sim_rules::factory::heat::{Fire, Profile, Work};

const BLAST: Profile = Profile {
    ambient: 20,
    smoulder: 700,
    peak: 1500,
    rise: 2,
    cool: 1,
    blower_cost: 4,
    idle_period: 4,
    air_capacity: 240,
};

pub fn run(label: &str, start: i64, pos: i64, fuel: i64) {
    let (name, mode) = label.rsplit_once('-').unwrap();
    assert!(matches!(mode, "0" | "1" | "2"));
    let kiln = name.starts_with("kiln_");
    let speed = if kiln {
        1
    } else {
        name.strip_prefix("bloomery_")
            .unwrap()
            .parse::<u32>()
            .unwrap()
            / 2
    };
    let [source, output] = if kiln {
        ["minecraft:sand", "minecraft:glass"]
    } else {
        ["minecraft:raw_iron", "minecraft:iron_ingot"]
    };
    let mut line = Line {
        id: label.to_owned(),
        time: start,
        stages: vec![],
        belts: vec![],
        stores: vec![
            store("load", source, 1, 64),
            store("product", output, 0, 64),
            store("delivery", output, 0, 64),
            store("fire", "heat_units", fuel, 51200),
        ],
    };
    let mut clock = Cycle::default();
    let recipe = Recipe {
        consumes: vec![Quantity { store: 0, units: 1 }],
        makes: vec![Quantity { store: 1, units: 1 }],
        duration: 1,
    };
    let mut heat = Fire {
        degrees: BLAST.ambient,
        air: 0,
    };
    let mut work = Work::default();
    let mut held = false;
    let mut done = None;
    let threshold = if kiln { 4000 } else { 200 };
    if kiln {
        assert_eq!(fuel, 4000);
    }
    for t in 1..=if kiln { 4150 } else { 1450 } {
        let now = start + t;
        let mut pump = 0;
        let charged = n(&line, 0) > 0;
        let rate = if kiln {
            // Controller samples the lever on its staggered twenty-tick survey.
            // Player actions are applied after this tick's block entities.
            if now.wrapping_add(pos).rem_euclid(20) == 0 {
                held = (71..=130).contains(&t);
            }
            if !held && charged {
                line.stores[3].amount -= 1.;
                1
            } else {
                0
            }
        } else {
            let draw = heat.tick(&BLAST, now, n(&line, 3).try_into().unwrap(), true);
            line.stores[3].amount -= f64::from(draw);
            if t % 50 == 1 && !(280..=435).contains(&t) && t < 1350 {
                pump = heat.pump(&BLAST, 60);
            }
            if heat.degrees >= 1400 { speed } else { 0 }
        };
        if work.advance(charged, rate, threshold) {
            assert_eq!(
                clock.apply(&mut line, &recipe, true).unwrap(),
                State::Committed
            );
            assert!(work.settle(threshold));
            assert!(done.replace(t).is_none());
            eprintln!("{label},{t},{now},32");
        }
        line.stages.clear();
        if done.is_some_and(|time| t > time + 40) {
            line.stages
                .push(stage("deliver", vec![edge(1, 1)], vec![edge(2, 1)]));
        }
        line.check().unwrap();
        line.step(1);
        if t == 96 || t == 367 || t == 780 {
            (line, heat, work, clock) =
                serde_json::from_slice(&serde_json::to_vec(&(&line, heat, work, clock)).unwrap())
                    .unwrap();
        }
        let [bed, table, sent, left] = [0, 1, 2, 3].map(|i| n(&line, i));
        assert_eq!(bed + table + sent, 1);
        let (a, b, c) = if kiln {
            (left, bed, i64::from(held))
        } else {
            (i64::from(heat.degrees), i64::from(heat.air), left)
        };
        println!("{t},{pump},{bed},{table},{sent},{a},{b},{c}");
    }
    assert_eq!(n(&line, 2), 1);
}
