use super::{Craft, Quantity, Recipe};
use crate::factory::{Belt, Body, Drive, Flow, Lane, Line, Stage, Store};

fn machine(units: f64, power: f64) -> Line {
    let store = |name: &str, amount, capacity, whole| Store {
        id: name.into(),
        good: name.into(),
        amount,
        capacity,
        whole,
    };
    let q = |store, units| Quantity { store, units };
    let f = |store, per_tick| Flow { store, per_tick };
    let bill = Recipe {
        consumes: vec![q(0, 2), q(0, 1)],
        makes: vec![q(1, 4), q(2, 1), q(1, 2)],
        duration: 10,
    };
    let mut line = Line {
        id: "press".into(),
        time: 0,
        belts: vec![],
        stores: vec![
            store("blanks", units, 60.0, true),
            store("plates", 0., 24., true),
            store("tool", 0., 4., true),
            store("power", power, 200., false),
        ],
        stages: vec![Stage {
            id: "craft:1".into(),
            kind: "die".into(),
            takes: vec![f(0, 0.2), f(0, 0.1), f(3, 2.)],
            gives: vec![f(1, 0.4), f(2, 0.1), f(1, 0.2)],
            stock: vec![],
            credit: vec![],
            running: 0.,
            craft: Some(Craft {
                recipe: "plate".into(),
                bill,
                remaining: -1,
                powered: true,
            }),
        }],
    };
    line.check().unwrap();
    line
}

fn clock(l: &Line) -> i64 {
    l.stages[0].craft.as_ref().unwrap().remaining
}
fn stock(l: &Line) -> Vec<f64> {
    l.stores.iter().map(|s| s.amount).collect()
}
fn saved(l: &Line) -> Line {
    let mut back: Line = serde_json::from_slice(&serde_json::to_vec(l).unwrap()).unwrap();
    back.check().unwrap();
    assert_eq!(&back, l);
    back
}

#[test]
fn all_inputs_paid_before_any_work_and_no_products_until_the_deadline() {
    let mut l = machine(2., 20.);
    l.advance(100);
    assert_eq!(stock(&l), [2., 0., 0., 20.]);
    assert_eq!(clock(&l), -1);
    l.stores[0].amount += 1.;
    l.step(1);
    assert_eq!(stock(&l), [0., 0., 0., 18.]);
    assert_eq!(clock(&l), 9);
    l.advance(109);
    assert_eq!(stock(&l), [0., 0., 0., 2.]);
    l.step(1);
    assert_eq!(stock(&l), [0., 6., 1., 0.]);
    assert_eq!(clock(&l), -1);
}

#[test]
fn interruption_stalled_outputs_and_persistent_returns() {
    let mut line = machine(3., 6.);
    line.stores[1].amount = 19.;
    line.advance(5);
    assert_eq!(clock(&line), 7);
    assert_eq!(stock(&line), [0., 19., 0., 0.]);
    let mut line = saved(&line);
    line.advance(50);
    assert_eq!(clock(&line), 7);
    line.stores[3].amount = 20.;
    line.advance(75);
    assert_eq!(clock(&line), 0);
    assert_eq!(stock(&line), [0., 19., 0., 6.]);
    let mut line = saved(&line);
    line.stores[1].amount -= 1.;
    line.advance(90);
    assert_eq!(clock(&line), -1);
    assert_eq!(stock(&line), [0., 24., 1., 6.]);
}

#[test]
fn all_splits_of_a_live_belt_preserve_the_same_payments_and_receipts() {
    let mut line = machine(0., 200.);
    line.stores.push(Store {
        id: "hopper".into(),
        good: "blanks".into(),
        amount: 12.,
        capacity: 64.,
        whole: true,
    });
    line.belts.push(Belt {
        id: "feed".into(),
        length: 4,
        body: Some(Body::SteelMesh),
        drive: Drive::Shaft { rpm: 128. },
        lanes: vec![Lane {
            from: 4,
            to: 0,
            stack: 1,
            carried: vec![],
        }],
        dark: 0,
    });
    line.check().unwrap();
    let mut plain = line.clone();
    plain.advance(500);
    assert_eq!(stock(&plain), [0., 24., 4., 120., 0.]);
    for cut in [1, 4, 7, 15, 21, 47, 109, 200, 366, 499] {
        let mut split = line.clone();
        split.advance(cut);
        let mut after = saved(&split);
        after.advance(500);
        assert_eq!(after, plain, "split after {cut}");
    }
}

#[test]
fn invalid_schedules_never_reinterpret_rate_stock_as_a_paid_batch() {
    for i in 0..7 {
        let mut line = machine(3., 100.);
        let s = &mut line.stages[0];
        let c = s.craft.as_mut().unwrap();
        match i {
            0 => c.remaining = -2,
            1 => c.bill.consumes[1].units = 2,
            2 => c.bill.makes[1].store = 500,
            3 => s.credit[0] = 0.5,
            4 => line.stores[0].amount = 0.5,
            5 => s.takes[2].store = 1,
            _ => c.bill.duration = 0,
        }
        assert!(line.check().is_err(), "case {i}");
    }
}
