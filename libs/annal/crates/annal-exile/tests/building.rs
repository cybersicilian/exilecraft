//! Town growth away through the packaged process (#3353): the pack's events reach the save's log, and a restart
//! resumes the book from the checkpoint the game saved.
use serde_json::{Value, json};
use std::{
    io::{Read, Write},
    path::Path,
    process::{Child, Command, Stdio},
};

fn start(root: &Path) -> Child {
    Command::new(env!("CARGO_BIN_EXE_annal-exile")).arg(root).stdin(Stdio::piped()).stdout(Stdio::piped()).spawn().unwrap()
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
    reply["rows"][0].clone()
}

fn round(child: &mut Child, checkpoint: u64, report: Value) -> Value {
    ask(child, "building", json!([checkpoint, "minecraft:overworld", report.to_string()]))
}

const TOWN: &str = "6f1c2d3e-0000-4000-8000-00000000abcd";

#[test]
fn a_town_out_of_sight_builds_across_a_restart_and_the_time_off_counts() {
    let root = std::env::temp_dir().join(format!("annal-exile-building-{}", std::process::id()));
    let folder = root.join("log");
    let mut child = start(&folder);
    let seen = json!({"time": 24_000, "wall": 1_000_000, "towns": [{"id": TOWN, "seen": true, "rate": 960, "most": 1,
        "stores": {"minecraft:cobblestone": 40},
        "works": [{"key": "s0", "plan": "hall|stone|1", "cursor": 0, "steps": vec!["minecraft:cobblestone"; 30]}]}]});
    let first = round(&mut child, 0, seen);
    let at = first["checkpoint"].as_u64().unwrap();
    // A minute out of sight: 48 steps paid, 30 taken by the hall, which is raised.
    let away = json!({"time": 25_200, "wall": 1_060_000, "towns": [{"id": TOWN, "seen": false}]});
    let second = round(&mut child, at, away);
    let works = &second["towns"][0]["works"];
    assert_eq!((works[0]["key"].as_str(), works[0]["due"].as_u64()), (Some("s0"), Some(30)), "{second}");
    assert_eq!(second["towns"][0]["raised"], 1);
    let saved = second["checkpoint"].as_u64().unwrap();
    drop(child.stdin.take());
    assert!(child.wait().unwrap().success());

    // Reopened an hour of wall clock later with a candidate: the book resumes and plans the shed the stores cover.
    let mut child = start(&folder);
    let later = json!({"time": 25_220, "wall": 4_660_000, "towns": [{"id": TOWN, "seen": false,
        "candidates": [{"key": "+", "plan": "shed|stone|0", "want": 2, "steps": vec!["minecraft:cobblestone"; 10]}]}]});
    let third = round(&mut child, saved, later);
    let works = third["towns"][0]["works"].as_array().unwrap();
    assert!(works.iter().any(|w| w["key"] == "+"), "{third}");
    assert_eq!(works.iter().find(|w| w["key"] == "s0").unwrap()["due"], 30, "the hall's steps are still owed to the world");
    // The hour off pays for the shed as soon as it is planned, and the rest of the stores stay put: the key "+" is
    // taken once while the town is away, so a second shed waits for the game to site the first.
    let shed = works.iter().find(|w| w["key"] == "+").unwrap();
    assert_eq!((shed["due"].as_u64(), shed["open"].as_bool()), (Some(10), Some(false)), "{third}");
    let fourth = round(&mut child, third["checkpoint"].as_u64().unwrap(), json!({"time": 25_240, "wall": 4_661_000, "towns": [{"id": TOWN, "seen": false,
        "candidates": [{"key": "+", "plan": "shed|stone|0", "want": 2, "steps": vec!["minecraft:cobblestone"; 10]}]}]}));
    assert_eq!(fourth["towns"][0]["works"].as_array().unwrap().len(), 2, "{fourth}");
    drop(child.stdin.take());
    assert!(child.wait().unwrap().success());
    std::fs::remove_dir_all(&root).unwrap();
}
