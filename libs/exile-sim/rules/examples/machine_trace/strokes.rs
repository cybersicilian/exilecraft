//! Generate expected hand and rotary results from the recipe drawings alone.
//! Each layout gets a separate simulated line. No live resource values are read.
use super::{Line, n, store};
use exile_sim_rules::factory::batch::{Cycle, Quantity, Recipe, State};
use serde::Deserialize;
use std::{collections::BTreeMap, fs::File, path::Path};

#[derive(Deserialize)]
struct Blueprint {
    form: Option<Form>,
}
#[derive(Deserialize)]
struct Form {
    process: Option<Job>,
}
#[derive(Deserialize)]
struct Job {
    input: String,
    cost: u32,
    recovery: u32,
    output: Option<String>,
    count: Option<u32>,
    effect: Option<String>,
}
#[derive(Deserialize)]
struct Mounts {
    ports: BTreeMap<String, String>,
}

pub fn run(root: &str) {
    let base = Path::new(root);
    let plans: BTreeMap<String, Mounts> =
        serde_json::from_reader(File::open(base.join("interface_frames.json")).unwrap()).unwrap();
    let mut count = 0;
    for (id, plan) in plans {
        let Some(name) = id.strip_prefix("exile_core:") else {
            continue;
        };
        let drawing: Blueprint = serde_json::from_reader(
            File::open(base.join("multiblocks").join(format!("{name}.json"))).unwrap(),
        )
        .unwrap();
        let Some(job) = drawing.form.and_then(|f| f.process) else {
            continue;
        };
        assert!(job.effect.is_some() != job.output.is_some());
        let effect = job.effect.is_some();
        let outcome = job.output.as_deref().or(job.effect.as_deref()).unwrap();
        let produced = if effect { 1 } else { job.count.unwrap() };
        let recipe = Recipe {
            consumes: vec![Quantity {
                store: 0,
                units: job.cost,
            }],
            makes: vec![Quantity {
                store: 1,
                units: produced,
            }],
            duration: job.recovery,
        };
        for variant in 0..3 {
            let rotary = variant > 0 && plan.ports.contains_key("crank");
            let mut line = Line {
                id: id.clone(),
                time: 0,
                stages: vec![],
                belts: vec![],
                stores: vec![
                    store("in", &job.input, i64::from(job.cost), 256),
                    store(if effect { "recipient" } else { "out" }, outcome, 0, 256),
                ],
            };
            line.check().unwrap();
            let mut clock = Cycle::default();
            assert_eq!(clock.apply(&mut line, &recipe, false), Ok(State::Stopped));
            assert_eq!(n(&line, 1), 0);
            assert_eq!(clock.apply(&mut line, &recipe, true), Ok(State::Committed));
            assert_eq!(clock.apply(&mut line, &recipe, true), Ok(State::Recovering));
            assert_eq!(n(&line, 0), 0);
            let destination = if effect {
                "EFFECT"
            } else if rotary {
                "TABLE"
            } else {
                "PLAYER"
            };
            let result = if effect { "-" } else { outcome };
            let amount = if effect { 0 } else { n(&line, 1) };
            println!(
                "{id},{variant},{},{},{result},{amount},{},{destination}",
                job.input, job.cost, clock.ready_at
            );
            line.advance(clock.ready_at);
            assert_eq!(clock.apply(&mut line, &recipe, true), Ok(State::Starved));
            assert_eq!(n(&line, 1), i64::from(produced));
            count += 1;
        }
    }
    assert!(count > 0);
}
