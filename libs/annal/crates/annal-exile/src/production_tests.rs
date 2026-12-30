use super::*;

const TOWN: &str = "00000000-0000-0000-0000-000000000012";

fn town(time: i64, mood: f64, real: bool) -> snap::Snapshot {
    serde_json::from_value(json!({
        "version":1, "time":time, "priceLevel":1.0,
        "goods":[{"id":"grain","base":2,"food":true}],
        "recipes":[{"trade":"farmer","product":"grain","output":8.0,"strokeTicks":20}],
        "towns":[{"id":TOWN,"population":1,"treasury":50,
            "realWork":if real { vec!["farmer"] } else { vec![] },
            "market":[{"good":"grain","stock":10.}],
            "people":[{"id":"00000000-0000-0000-0000-000000000112","trade":"farmer","mood":mood}]}]
    })).unwrap()
}

#[test]
fn measure_only_complete_days_and_keep_a_receipt_across_checkpoints() {
    let read = |t: &Towns| t.rows(8)[0]["production"].clone();
    let start = step(None, town(0, 60., false)).unwrap();
    let part = step(Some(start), town(7_500, 60., false)).unwrap();
    assert_eq!(read(&part), json!([]));
    let parent = serde_json::to_vec(&part).unwrap();
    let branch = || step(Some(serde_json::from_slice(&parent).unwrap()), town(DAY_TICKS, 60., false)).unwrap();
    let end = branch();
    let made = read(&end);
    assert_eq!(made[0]["day"], 0);
    assert_eq!(made[0]["town"], TOWN);
    assert!(made[0]["made"]["grain"].as_f64().unwrap() >= 6.);
    assert_eq!(read(&branch()), made);
    let later = step(Some(end), town(DAY_TICKS + 300, 0., false)).unwrap();
    assert_eq!(read(&later), made);
    let strike = step(Some(later), town(DAY_TICKS * 2, 0., false)).unwrap();
    let empty = read(&strike);
    assert_eq!(empty, json!([{"town":TOWN,"day":1,"made":{"grain":0.0}}]));
    // Pipe this line to ProductionRowsCheck to exercise the real Commons wire decoder.
    println!("ANNAL_RECEIPTS {}", json!([branch().rows(5)[0], strike.rows(8)[0]]));
    let live = step(Some(strike), town(DAY_TICKS * 3, 75., true)).unwrap();
    assert_eq!(read(&live), json!([]));
}

#[test]
fn old_accounts_and_new_towns_do_not_report_partial_days() {
    let mut initial = serde_json::to_value(step(None, town(1000, 60., false)).unwrap()).unwrap();
    initial["world"]["places"][0]["tally"].as_object_mut().unwrap().remove("production");
    let resume = step(Some(serde_json::from_value(initial).unwrap()), town(DAY_TICKS, 60., false)).unwrap();
    assert_eq!(resume.rows(11)[0]["production"], json!([]));
    let later = step(Some(resume), town(5 * DAY_TICKS + 600, 60., false)).unwrap();
    assert_eq!(later.rows(17)[0]["production"][0]["day"], 4);
}

#[test]
fn a_district_switch_cannot_turn_half_a_shift_into_a_crop_failure() {
    let start = step(None, town(0, 60., false)).unwrap();
    let early = step(Some(start), town(5_000, 60., false)).unwrap();
    let late = step(Some(early), town(6_500, 60., true)).unwrap();
    let end = step(Some(late), town(DAY_TICKS, 60., false)).unwrap();
    assert_eq!(end.rows(8)[0]["production"], json!([]));
    let ready = step(Some(end), town(DAY_TICKS * 2, 60., false)).unwrap();
    assert_eq!(ready.rows(9)[0]["production"][0]["day"], 1);
}
