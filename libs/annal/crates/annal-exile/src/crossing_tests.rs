use super::*;

#[test]
fn show_only_loaded_crossings_and_resume_them_from_the_same_checkpoint() {
    const A: &str = "00000000-0000-0000-0000-000000000001";
    const B: &str = "00000000-0000-0000-0000-000000000002";
    let snapshot = |time: i64| -> snap::Snapshot {
        serde_json::from_value(json!({
            "version":1, "time":time, "priceLevel":1.0,
            "goods":[{"id":"ore","base":10}],
            "towns":[
                {"id":B,"population":8,"treasury":5000,"market":[{"good":"ore","stock":0.0,"perDay":4.0}]},
                {"id":A,"population":8,"treasury":5000,"market":[{"good":"ore","stock":100.0,"perDay":1.0}]}
            ],
            "links":[{"a":A,"b":B,"kind":"river","length":400.0,"sea":true,"carries":true,"cargoPerDay":5.0}]
        })).unwrap()
    };
    let start = step(None, snapshot(0)).unwrap();
    assert_eq!(start.rows(1)[0]["crossings"], json!([]));
    let sailing = step(Some(start), snapshot(100)).unwrap();
    let seen = sailing.rows(2)[0]["crossings"].clone();
    assert_eq!(seen, json!([{"from":A,"to":B,"left":0,"arrives":2000}]));
    let saved = serde_json::to_vec(&sailing).unwrap();
    let resumed = step(Some(serde_json::from_slice(&saved).unwrap()), snapshot(600)).unwrap();
    assert_eq!(resumed.rows(3)[0]["crossings"], seen);
    let arrived = step(Some(resumed), snapshot(2000)).unwrap();
    assert_eq!(arrived.rows(4)[0]["crossings"], json!([]));
}
