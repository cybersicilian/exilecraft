//! Native recipes share the same factory line and atomic store settlement as the other fixtures.
//! Parameters here come from recipe data, controller class rules and installed addons.
use super::{Line, edge, n, stage, store};

#[derive(Default, serde::Serialize, serde::Deserialize)]
struct Cycle {
    work: i64,
    active: i64,
    quiet: i64,
}
impl Cycle {
    fn update(&mut self, powered: bool, duration: i64) -> bool {
        if powered {
            self.work += 1;
            self.active += 1;
            self.quiet = 0;
        } else if self.active > 0 {
            self.quiet += 1;
            if self.quiet >= 30 + 50 {
                self.active = 0;
            }
        }
        if self.work >= duration {
            self.work = 0;
            true
        } else {
            false
        }
    }
    fn state(&self) -> &'static str {
        match (self.active, self.quiet) {
            (0, _) => "REPOSO",
            (_, 30..) => "APAGADO",
            (1..=50, _) => "ARRANQUE",
            _ => "FUNCIONANDO",
        }
    }
}

pub fn run(id: &str) {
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
    let mut cycle = Cycle::default();
    for tick in 1..=limit {
        let powered = n(&line, 0) >= cost && n(&line, 1) > 0 && n(&line, 2) < 256;
        let complete = cycle.update(powered, duration);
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
        assert_eq!(spent, (output * duration + cycle.work) * cost);
        assert_eq!(input + output, 1);
        let (progress, state, pause) = if furnace {
            (cycle.work.to_string(), "", String::new())
        } else {
            (
                format!("{:?}", cycle.work as f32 / duration as f32),
                cycle.state(),
                // Pause is determined at the beginning of processing.
                i32::from(!powered).to_string(),
            )
        };
        let formed = if furnace { "" } else { "true" };
        println!("{id},{tick},{charge},{input},{output},{progress},{state},{pause},{formed}");
    }
}
