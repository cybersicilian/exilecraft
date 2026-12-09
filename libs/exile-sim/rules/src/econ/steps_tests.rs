use super::*;

const FILE: &str = r##"{"family":"smithy","skill":"exile_core:smithing","station":"#exile_core:workroom/smithy",
 "product":{"item":"exile_commons:horseshoe","count":4},
 "steps":[
  {"id":"heat","action":"fire","part":"forge","ticks":100,"inputs":[{"item":"minecraft:iron_ingot","count":1}]},
  {"id":"draw","action":"strike","part":"anvil","ticks":12,"repeat":8,"tool":"#c:tools/hammer"},
  {"id":"take","action":"take","part":"anvil","ticks":20,"outputs":[{"item":"exile_commons:horseshoe","count":4}]}],
 "tiers":{"2":{"ticks":{"heat":60},"add":[{"id":"quench","action":"quench","ticks":20,"after":"draw"}]},
          "3":{"drop":["quench"]}}}"##;

fn goods() -> BTreeMap<String, String> {
    [("minecraft:iron_ingot", "iron"), ("exile_commons:horseshoe", "horseshoes")]
        .into_iter().map(|(a, b)| (a.to_string(), b.to_string())).collect()
}

#[test]
fn a_step_file_reads_and_lays_out_its_repeats() {
    let p: Process = serde_json::from_str(FILE).unwrap();
    let acts = p.acts(1, &goods());
    assert_eq!(acts.len(), 1 + 8 + 1);
    assert_eq!(acts[0].action, Action::Fire);
    assert_eq!(acts[0].inputs.get("iron"), Some(&1.0), "the forge takes the ingot as it begins");
    assert!(acts[1..9].iter().all(|a| a.action == Action::Strike && a.inputs.is_empty()));
    assert_eq!(acts[9].outputs.get("horseshoes"), Some(&4.0));
}

#[test]
fn tiers_apply_in_order() {
    let p: Process = serde_json::from_str(FILE).unwrap();
    let two: Vec<String> = p.at_tier(2).iter().map(|s| s.id.clone()).collect();
    assert_eq!(two, ["heat", "draw", "quench", "take"]);
    assert_eq!(p.at_tier(2)[0].ticks, 60);
    let three: Vec<String> = p.at_tier(3).iter().map(|s| s.id.clone()).collect();
    assert_eq!(three, ["heat", "draw", "take"], "tier 3 drops the quench tier 2 added; the shorter heat stays");
    assert_eq!(p.at_tier(3)[0].ticks, 60);
}

#[test]
fn with_no_outputs_named_the_last_act_makes_the_product() {
    let mut p: Process = serde_json::from_str(FILE).unwrap();
    p.steps[2].outputs.clear();
    let acts = p.acts(1, &goods());
    assert_eq!(acts.last().unwrap().outputs.get("horseshoes"), Some(&4.0));
}

#[test]
fn the_agreed_example_reads() {
    let p: Process = serde_json::from_str(r##"{ "family": "smithy", "skill": "exile_core:smithing", "station": "#exile_core:workroom/smithy", "tier": 1,
  "product": { "item": "exile_commons:horseshoe", "count": 4 },
  "steps": [
    { "id": "heat", "action": "fire", "part": "forge", "ticks": 100, "inputs": [ { "item": "minecraft:iron_ingot", "count": 1 } ] },
    { "id": "draw", "action": "strike", "part": "anvil", "ticks": 12, "repeat": 8, "tool": "#c:tools/hammer",
      "cue": { "sound": "minecraft:block.anvil.use", "particle": "minecraft:crit" } },
    { "id": "take", "action": "take", "part": "anvil", "ticks": 20, "outputs": [ { "item": "exile_commons:horseshoe", "count": 4 } ] } ],
  "tiers": { "3": { "ticks": { "heat": 60 }, "drop": [], "add": [ { "id": "true", "action": "grind", "part": "grindstone", "ticks": 30, "after": "draw" } ] } } }"##).unwrap();
    assert_eq!(p.tier, 1);
    let acts = p.acts(3, &goods());
    assert_eq!(acts.len(), 1 + 8 + 1 + 1);
    assert!(acts[9].action.by_hand(), "grinding is hand work");
    assert!(!acts[0].action.by_hand(), "the forge heats on its own");
}
