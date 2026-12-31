//! Native recipes share the same factory line and atomic store settlement as the other fixtures.
//! Parameters here come from recipe data, controller class rules and installed addons.
use super::{Line, edge, n, stage, store};

use exile_sim_rules::factory::cycle::{Cycle, Demand, Motion, Timing};

pub(super) fn state(motion: Motion) -> &'static str {
    match motion {
        Motion::Rest => "REPOSO",
        Motion::Starting => "ARRANQUE",
        Motion::Running => "FUNCIONANDO",
        Motion::Stopping => "APAGADO",
    }
}

pub fn run(id: &str) {
    let mounted = id.ends_with("-ports");
    let id = id.trim_end_matches("-ports");
    let furnace = id == "furnace";
    // Oritech compares progress against a float, unlike its truncated display duration.
    // Stored long -= float floors the new balance. Both round up for this recipe.
    let (raw, made, energy, duration, cost, limit, save) = if furnace {
        (
            "raw_iron",
            "iron_ingot",
            10000,
            (200.0_f32 / 3.0).ceil() as i64,
            57.6_f32.ceil() as i64,
            400,
            12,
        )
    } else {
        ("cobblestone", "sand", 40000, 400, 30, 750, 170)
    };
    let mut line = Line {
        id: id.into(),
        time: 0,
        stages: vec![],
        belts: vec![],
        stores: vec![
            store("charge", "FE", energy, energy),
            store("input", &format!("minecraft:{raw}"), 1, 256),
            store("output", &format!("minecraft:{made}"), 0, 256),
            store("work", "FE", 0, energy),
        ],
    };
    if mounted {
        // Run the same stores, starting with an empty machine and the external
        // charge and stock. Never credit a second copy of an item to a panel.
        line.stores[0].amount = 0.;
        line.stores[1].amount = 0.;
        line.stores.extend([
            store("grid", "FE", energy, energy),
            store("crate", &format!("minecraft:{raw}"), 1, 256),
            store("delivered", &format!("minecraft:{made}"), 0, 256),
        ]);
        // T3 receiver on a 10k FE/t line, constrained by the native face.
        let maximum = (10_000 * 3 / 4).min(if furnace { 256 } else { 4_000 });
        for tick in 1..=80 {
            line.stages.clear();
            let accepted = maximum.min(n(&line, 4));
            if accepted > 0 {
                line.stages.push(stage(
                    "socket",
                    vec![edge(4, accepted)],
                    vec![edge(0, accepted)],
                ));
            }
            if tick == 80 {
                line.stages
                    .push(stage("supply", vec![edge(5, 1)], vec![edge(1, 1)]));
            }
            line.check().unwrap();
            line.step(1);
            let charge = n(&line, 0);
            assert_eq!(charge + n(&line, 4), energy);
            assert_eq!(n(&line, 1) + n(&line, 5), 1);
            if accepted > 0 {
                println!("charge,{tick},{accepted},{accepted},{charge}");
            }
        }
        assert_eq!(n(&line, 4) + n(&line, 5), 0);
    }
    let timing = Timing {
        start: 50,
        coast: 30,
        stop: 50,
        duration: duration as u32,
        units: 2,
        decay: if furnace { 0 } else { 1 },
    };
    let mut cycle = Cycle::default();
    for tick in 1..=limit {
        let demand = if n(&line, 1) == 0 {
            Demand::Empty
        } else if n(&line, 2) >= 256 {
            Demand::Full
        } else if n(&line, 0) < cost {
            Demand::OutOfPower
        } else {
            Demand::Paid
        };
        let powered = demand == Demand::Paid;
        let complete = cycle.tick(timing, demand);
        line.stages.clear();
        if powered {
            line.stages
                .push(stage("process", vec![edge(0, cost)], vec![edge(3, cost)]));
        }
        if complete {
            line.stages
                .push(stage("finish", vec![edge(1, 1)], vec![edge(2, 1)]));
        }
        line.check().unwrap();
        line.step(1);
        if tick == save {
            (line, cycle) =
                serde_json::from_slice(&serde_json::to_vec(&(line, cycle)).unwrap()).unwrap();
        }
        let [charge, input, output, spent] = [0, 1, 2, 3].map(|i| n(&line, i));
        assert_eq!(charge + spent, energy);
        assert_eq!(
            spent * 2,
            (output * duration * 2 + (cycle.work + cycle.lost) as i64) * cost
        );
        assert_eq!(input + output, 1);
        let (progress, state, pause) = if furnace {
            ((cycle.work / 2).to_string(), "", String::new())
        } else {
            (
                format!("{:?}", cycle.work as f32 / (2 * duration) as f32),
                state(cycle.motion),
                // Pause is determined at the beginning of processing.
                i32::from(!powered).to_string(),
            )
        };
        let formed = if furnace { "" } else { "true" };
        println!("{id},{tick},{charge},{input},{output},{progress},{state},{pause},{formed}");
    }
    if mounted {
        line.stages = vec![stage("collection", vec![edge(2, 1)], vec![edge(6, 1)])];
        line.check().unwrap();
        line.step(1);
        assert_eq!(n(&line, 1) + n(&line, 2), 0);
        assert_eq!(n(&line, 6), 1);
        println!("collection,{},{}", n(&line, 6), n(&line, 0));
    }
}
