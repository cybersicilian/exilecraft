//! Independent process model with an underfilled reagent tank and an interruption.
//! Parameters are the reference recipe, selected fittings and commissioning time.
//! Observed inventories, panel readings and work receipts are never inputs.
use super::{edge, n, stage, store, Line};
use exile_sim_rules::factory::batch::{Cycle, Quantity, Recipe, State};

fn formula(name: &str) -> (&'static str, &'static str, &'static str, [i64; 7]) {
    match name {
        "gas_wash_plant" => (
            "minecraft:raw_iron",
            "chemlib:oxygen_fluid",
            "minecraft:iron_ingot",
            [1, 250, 2000, 3, 3, 100, 2],
        ),
        "dissolving_plant" => (
            "superbwarfare:scheelite",
            "chemlib:hydrochloric_acid_fluid",
            "chemlib:tungsten_dust",
            [1, 250, 4000, 1, 3, 100, 2],
        ),
        "sintering_furnace" => (
            "superbwarfare:raw_cemented_carbide_powder",
            "chemlib:argon_fluid",
            "superbwarfare:cemented_carbide_ingot",
            [2, 100, 48000, 2, 2, 600, 1],
        ),
        _ => panic!("unknown process"),
    }
}
fn q(store: usize, count: i64) -> Quantity {
    Quantity {
        store,
        units: count.try_into().unwrap(),
    }
}
pub fn run(label: &str, start: i64, pos: i64) {
    let (name, version) = label.rsplit_once('_').unwrap();
    let grade = version.parse::<i64>().unwrap();
    assert!((1..=2).contains(&grade));
    let (ore, gas, product, [cost, mb, fe, yield_per, jobs, period, parallel]) = formula(name);
    let mut line = Line {
        id: label.into(),
        time: start,
        stages: vec![],
        belts: vec![],
        stores: vec![
            store("raw", ore, cost * jobs, 128),
            store("supply", gas, mb * jobs, 8000),
            store("grid", "FE", fe * jobs, fe * 16),
            store("bed", ore, 0, 128),
            store("tank", gas, 0, 8000),
            store("power", "FE", 0, 8 * fe),
            store("made", product, 0, 256),
            store("downstream", product, 0, 256),
        ],
    };
    let recipe = Recipe {
        consumes: vec![q(3, cost), q(4, mb), q(5, fe)],
        makes: vec![q(6, yield_per)],
        duration: period as u32,
    };
    let mut workers = vec![Cycle::default(); parallel as usize];
    let mut enabled = true;
    let mut ready = start + period;
    let mut committed = 0;
    let end = if period == 600 { 1235 } else { 335 };
    for t in 1..=end {
        let now = start + t;
        if super::due(now, ready, pos, 10) {
            ready = now + period;
            let mut paid = 0;
            for worker in &mut workers {
                match worker.apply(&mut line, &recipe, enabled).unwrap() {
                    State::Committed => paid += 1,
                    State::Starved | State::Stopped | State::Blocked => break,
                    State::Recovering => panic!("worker clock drift"),
                }
            }
            if paid > 0 {
                eprintln!(
                    "{label},{t},{},{},{}",
                    cost * paid,
                    mb * paid,
                    yield_per * paid
                );
                committed += paid;
            }
        }
        if t == 185 || t == 231 {
            enabled = t == 231;
        }
        line.stages.clear();
        let add = if t < period + 40 {
            mb - (jobs * mb - n(&line, 1))
        } else {
            n(&line, 1)
        };
        // The two fixture layouts buy Brass and Bronze fittings, respectively.
        let items = 2 * grade;
        let charge = (2500 * grade).min(fe * parallel);
        for (i, j, rate) in [
            (0, 3, items),
            (1, 4, (250 * grade).min(add)),
            (2, 5, charge),
            (6, 7, if t >= period + 24 { items } else { 0 }),
        ] {
            if rate > 0 {
                line.stages.push(stage(
                    &format!("transfer_{i}"),
                    vec![edge(i, rate)],
                    vec![edge(j, rate)],
                ));
            }
        }
        line.check().unwrap();
        line.step(1);
        if t == 125 || t == 217 || t == 624 {
            (line, workers) =
                serde_json::from_slice(&serde_json::to_vec(&(&line, &workers)).unwrap()).unwrap();
        }
        let [raw, supply, grid, bed, tank, power, made, downstream] =
            [0, 1, 2, 3, 4, 5, 6, 7].map(|i| n(&line, i));
        assert_eq!(raw + bed + committed * cost, cost * jobs);
        assert_eq!(supply + tank + committed * mb, mb * jobs);
        assert_eq!(grid + power + committed * fe, fe * jobs);
        assert_eq!(made + downstream, committed * yield_per);
        let state = if !enabled {
            "IDLE"
        } else if bed < cost || tank < mb || power < fe {
            "STARVED"
        } else {
            "WORKING"
        };
        println!("{label},{t},{},{},{},{bed},{tank},{power},{made},{downstream},{committed},{state},{ready}",
            jobs*cost-raw,jobs*mb-supply,fe*jobs-grid);
    }
    assert_eq!(committed, jobs);
    assert_eq!(n(&line, 7), yield_per * jobs);
}
