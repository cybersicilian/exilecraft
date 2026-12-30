//! Run the packaged process twice, just as an integrated server would.
use serde_json::{Value, json};
use std::{
    io::{BufRead, BufReader, Read, Write},
    path::Path,
    process::{Child, Command, Stdio},
};

fn start(root: &Path) -> Child {
    Command::new(env!("CARGO_BIN_EXE_annal-exile"))
        .arg(root)
        .stdin(Stdio::piped())
        .stdout(Stdio::piped())
        .spawn()
        .unwrap()
}
fn ask(child: &mut Child, cmd: &str, args: Value) -> Value {
    let data = serde_json::to_vec(&(cmd, args)).unwrap();
    let input = child.stdin.as_mut().unwrap();
    input.write_all(&(data.len() as u32).to_be_bytes()).unwrap();
    input.write_all(&data).unwrap();
    let output = child.stdout.as_mut().unwrap();
    let mut len = [0; 4];
    output.read_exact(&mut len).unwrap();
    let mut body = vec![0; u32::from_be_bytes(len) as usize];
    output.read_exact(&mut body).unwrap();
    let reply: Value = serde_json::from_slice(&body).unwrap();
    assert!(reply["error"].is_null(), "{cmd}: {}", reply["error"]);
    reply["rows"].clone()
}
fn stop(mut child: Child) {
    drop(child.stdin.take());
    assert!(child.wait().unwrap().success());
}

#[test]
fn seasons_and_partial_shift_survive_restart() {
    let root = std::env::temp_dir().join(format!("annal-exile-check-{}", std::process::id()));
    std::fs::create_dir(&root).unwrap();
    let folder = root.join("log");
    let spec = spec();
    let mut p = start(&folder);
    ask(&mut p, "speak", json!([3]));
    ask(&mut p, "create_world", json!(["world", spec.to_string()]));
    ask(&mut p, "look", json!([1, 1, 12]));
    let seasons = ask(&mut p, "my_seasons", json!([]));
    assert_eq!(seasons.as_array().unwrap().len(), 12);
    assert!(seasons.as_array().unwrap().iter().any(|s| s["events"] != "[]"));
    let ledger = ask(&mut p, "my_ledgers", json!([]));
    let step = |p: &mut Child, seq: &Value, t: i64, stock: &Value| {
        let doc = json!({"version":1,"time":t,"priceLevel":1.0,"goods":[{"id":"wood","base":10}],
            "recipes":[{"trade":"logger","product":"wood","output":8,"strokeTicks":100}],
            "towns":[{"id":"village","population":1,"treasury":1000,"market":[{"good":"wood","stock":stock}],
            "people":[{"id":"worker","trade":"logger","mood":60,"level":1}]}]});
        ask(p, "towns", json!([seq, doc.to_string()]))[0].clone()
    };
    let a = step(&mut p, &json!(0), 0, &json!(0));
    let b = step(&mut p, &a["checkpoint"], 4500, &json!(0));
    let stock = &b["markets"][0]["stock"];
    assert!(stock.as_f64().unwrap() > 0.);
    let live = step(&mut p, &b["checkpoint"], 10000, stock);
    stop(p);
    let mut p = start(&folder);
    ask(&mut p, "open", json!([1, 12]));
    assert_eq!(ask(&mut p, "my_ledgers", json!([])), ledger);
    ask(&mut p, "look", json!([1, 1, 12]));
    assert_eq!(ask(&mut p, "my_seasons", json!([])), seasons);
    let resumed = step(&mut p, &b["checkpoint"], 10000, stock);
    for key in ["markets", "people", "towns", "time"] {
        assert_eq!(live[key], resumed[key]);
    }
    assert!(resumed["markets"][0]["stock"].as_f64().unwrap() > stock.as_f64().unwrap());
    assert!(resumed["people"][0]["purse"].as_i64().unwrap() > 0);
    ask(&mut p, "turn", json!([1, 13, ""]));
    assert_eq!(ask(&mut p, "my_worlds", json!([]))[0]["turn"], 13);
    stop(p);
    std::fs::remove_dir_all(root).unwrap();
}

fn spec() -> Value {
    let f = include_bytes!("../../../../exile-sim/rules/tests/fixtures/featured_40.jsonl.gz");
    let first = BufReader::new(flate2::read::GzDecoder::new(&f[..]))
        .lines()
        .next()
        .unwrap()
        .unwrap();
    let mut spec: Value = serde_json::from_str(&first).unwrap();
    spec["config"]["seed"] = json!(27);
    spec["lands"] = spec["world"]["lands"].clone();
    spec["turns"] = json!(12);
    spec["gap"] = json!(1);
    spec
}

#[test]
fn a_house_can_be_seated_before_any_economy_snapshot() {
    let root = std::env::temp_dir().join(format!("annal-exile-roster-{}", std::process::id()));
    std::fs::create_dir(&root).unwrap();
    let folder = root.join("log");
    let mut p = start(&folder);
    ask(&mut p, "speak", json!([3]));
    ask(&mut p, "create_world", json!(["world", spec().to_string()]));
    assert_eq!(ask(&mut p, "my_worlds", json!([]))[0]["standalone_companies"], true);
    let before = ask(&mut p, "my_ledgers", json!([]));
    let old_view: Value = serde_json::from_str(before[0]["view"].as_str().unwrap()).unwrap();
    let report = json!({"economy":"world","lands":{},"near":[],"companies":[
        {"company":"c:first","seat":null,"members":[{"character":"first","leader":true,"sex":"FEMALE"}]}
    ]});
    ask(&mut p, "turn", json!([1, 13, report.to_string()]));
    let ledger = ask(&mut p, "my_ledgers", json!([]));
    let state: Value = serde_json::from_str(ledger[0]["state"].as_str().unwrap()).unwrap();
    let view: Value = serde_json::from_str(ledger[0]["view"].as_str().unwrap()).unwrap();
    assert_eq!(state["seats"][0]["character"], "first");
    assert_eq!(state["companies"][0]["company"], "c:first");
    // A replacement report with empty towns would silently wipe this economy.
    assert!(!old_view["towns"].as_array().unwrap().is_empty());
    for t in old_view["towns"].as_array().unwrap() {
        assert!(view["towns"].as_array().unwrap().iter().any(|v| v["id"] == t["id"]));
    }
    stop(p);
    let mut p = start(&folder);
    ask(&mut p, "open", json!([1, 13]));
    assert_eq!(ask(&mut p, "my_ledgers", json!([])), ledger);
    stop(p);
    std::fs::remove_dir_all(root).unwrap();
}
