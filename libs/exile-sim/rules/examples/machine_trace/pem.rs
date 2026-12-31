//! The installed PEM water recipe consumes 100 mB and produces 100 mB and
//! 50 mB on the twentieth paid tick. Drives and tank valves are separate
//! factory transfers. Blocked output must stop both reaction and power.
use super::native::state;
use super::{Line, edge, n, stage, store};
use exile_sim_rules::factory::cycle::{Cycle, Demand, Motion, Timing};

fn flow(line: &mut Line, id: &str, from: usize, to: usize, max: i64) -> i64 {
    let room = line.stores[to].capacity as i64 - n(line, to);
    let moved = room.min(n(line, from)).min(max);
    if moved > 0 {
        line.stages
            .push(stage(id, vec![edge(from, moved)], vec![edge(to, moved)]));
    }
    moved
}

pub fn run(budget: i64) {
    let mut line = Line {
        id: "water".into(),
        time: 0,
        stages: vec![],
        belts: vec![],
        stores: vec![
            store("charge", "FE", 0, 40_000),
            store("reagent", "minecraft:water", 0, 8000),
            store("first", "chemlib:hydrogen_fluid", 0, 8000),
            store("second", "chemlib:oxygen_fluid", 0, 8000),
            store("grid", "FE", budget, budget),
            store("supply", "minecraft:water", 9000, 9000),
            store("sent-h", "chemlib:hydrogen_fluid", 0, 9000),
            store("sent-o", "chemlib:oxygen_fluid", 0, 4500),
            store("work", "FE", 0, budget),
        ],
    };
    let timing = Timing {
        start: 40,
        coast: 30,
        stop: 40,
        duration: 20,
        units: 2,
        decay: 1,
    };
    let mut cycle = Cycle::default();
    for tick in 1..=2100 {
        // GameTest samples are made after the block tick, immediately after
        // the operator's actions. The new supply becomes available next tick.
        line.stages.clear();
        let pause = if n(&line, 1) < 100 {
            1
        } else if n(&line, 2) > 7900 || n(&line, 3) > 7950 {
            3
        } else if n(&line, 0) < 20 {
            2
        } else {
            0
        };
        let powered = pause == 0;
        let demand = match pause {
            1 => Demand::Empty,
            2 => Demand::OutOfPower,
            3 => Demand::Full,
            _ => Demand::Paid,
        };
        let complete = cycle.tick(timing, demand);
        if powered {
            line.stages
                .push(stage("use", vec![edge(0, 20)], vec![edge(8, 20)]));
        }
        if complete {
            line.stages.push(stage(
                "split",
                vec![edge(1, 100)],
                vec![edge(2, 100), edge(3, 50)],
            ));
        }
        line.check().unwrap();
        line.step(1);
        let mut tx = line.clone();
        tx.stages.clear();
        let fe = flow(
            &mut tx,
            "cable",
            4,
            0,
            match tick {
                1 => 200,
                2..=40 => 0,
                _ => 4000,
            },
        );
        let fill = flow(&mut tx, "inlet", 5, 1, 750);
        let mut out = "";
        let mut sent = 0;
        if matches!(tick, 1700 | 1701 | 1710 | 2000..=2019) {
            let tank = if n(&tx, 2) > 0 { 2 } else { 3 };
            sent = flow(&mut tx, "drain", tank, tank + 4, 750);
            if sent > 0 {
                out = if tank == 2 {
                    "chemlib:hydrogen_fluid"
                } else {
                    "chemlib:oxygen_fluid"
                };
            }
        }
        tx.check().unwrap();
        tx.step(1);
        line.stores = tx.stores;
        let [
            charge,
            water,
            first,
            second,
            grid,
            supply,
            delivered,
            other,
            spent,
        ] = [0, 1, 2, 3, 4, 5, 6, 7, 8].map(|i| n(&line, i));
        assert_eq!(grid + charge + spent, budget);
        assert_eq!(supply + water + first + delivered, 9000);
        assert_eq!(first + delivered, 2 * (second + other));
        assert_eq!(
            spent,
            4 * (first + delivered) + 10 * (cycle.work + cycle.lost) as i64
        );
        let progress = cycle.work as f32 / 40.;
        let state = state(cycle.motion);
        let advancing = powered && matches!(cycle.motion, Motion::Running | Motion::Starting);
        println!(
            "{tick},{fe},{fill},{out},{sent},{charge},{water},{first},{second},{progress:?},{state},{pause},{advancing},true"
        );
    }
    if budget >= 36_200 {
        assert_eq!(
            (n(&line, 6), n(&line, 7), n(&line, 8), cycle.lost),
            (9000, 4500, 36_200, 20)
        );
    }
}
