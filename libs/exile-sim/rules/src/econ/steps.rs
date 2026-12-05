//! Station steps as plain data (docs/crafting-stations.md § Steps a player or an NPC drives, #2155): the same JSON the
//! game reads from `data/<ns>/exile/station_steps/<family>/<process>.json`, read here so a townsperson far from any
//! player works through the very steps a loaded station shows. The file's meaning lives in its fields; this module only
//! applies a tier's changes, expands repeats and turns items into the economy's goods.

use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

/// The closed list of actions both sides know.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum Action {
    Load,
    Take,
    Strike,
    Pour,
    Turn,
    Stir,
    Fire,
    Wait,
    Cut,
    Knead,
    Grind,
    Quench,
    Weave,
    Inscribe,
}

impl Action {
    /// Hand work, paced by the worker's skill and mood; the rest take their ticks as written.
    pub fn by_hand(self) -> bool {
        !matches!(self, Action::Load | Action::Take | Action::Fire | Action::Wait)
    }
}

/// An item or a tag, with a count.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Stack {
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub item: Option<String>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub tag: Option<String>,
    #[serde(default = "one")]
    pub count: f64,
}

fn one() -> f64 {
    1.0
}

fn first_tier() -> i32 {
    1
}

fn once() -> i64 {
    1
}

/// One step of a process as the file gives it.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct StepDef {
    pub id: String,
    pub action: Action,
    #[serde(default)]
    pub part: String,
    pub ticks: i64,
    #[serde(default = "once")]
    pub repeat: i64,
    #[serde(default)]
    pub tool: Option<String>,
    #[serde(default)]
    pub inputs: Vec<Stack>,
    #[serde(default)]
    pub outputs: Vec<Stack>,
    /// A tier's added step goes after this one (first when absent).
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub after: Option<String>,
}

/// What a tier changes: steps' ticks, steps dropped, steps added.
#[derive(Clone, Debug, Default, PartialEq, Serialize, Deserialize)]
pub struct TierDelta {
    #[serde(default)]
    pub ticks: BTreeMap<String, i64>,
    #[serde(default)]
    pub drop: Vec<String>,
    #[serde(default)]
    pub add: Vec<StepDef>,
}

/// A station-step file.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Process {
    pub family: String,
    pub skill: String,
    pub station: String,
    /// The lowest tier of the family's ladder that runs the process.
    #[serde(default = "first_tier")]
    pub tier: i32,
    pub product: Stack,
    pub steps: Vec<StepDef>,
    #[serde(default)]
    pub tiers: BTreeMap<String, TierDelta>,
}

/// One act of work as the simulation runs it: a step with its repeats laid out and its stacks as goods.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Act {
    pub action: Action,
    /// Level-1 ticks for hand work; the exact ticks otherwise.
    pub ticks: i64,
    /// Goods used when the act begins.
    pub inputs: BTreeMap<String, f64>,
    /// Goods made when the act ends.
    pub outputs: BTreeMap<String, f64>,
}

impl Process {
    /// The steps at a station of `tier`: every tier up to it applied in order (tier 1 is the file's own steps).
    pub fn at_tier(&self, tier: i32) -> Vec<StepDef> {
        let mut steps = self.steps.clone();
        let mut tiers: Vec<(i32, &TierDelta)> =
            self.tiers.iter().filter_map(|(k, d)| Some((k.parse::<i32>().ok()?, d))).filter(|(t, _)| *t <= tier).collect();
        tiers.sort_by_key(|(t, _)| *t);
        for (_, d) in tiers {
            steps.retain(|s| !d.drop.contains(&s.id));
            for s in &mut steps {
                if let Some(&t) = d.ticks.get(&s.id) {
                    s.ticks = t;
                }
            }
            for a in &d.add {
                let at = a.after.as_ref().and_then(|id| steps.iter().position(|s| &s.id == id)).map_or(0, |i| i + 1);
                steps.insert(at, a.clone());
            }
        }
        steps
    }

    /// The acts at `tier`, repeats laid out, with each stack named by the good `goods` maps it to (an item or `#tag`);
    /// stacks with no good are left out. When no step makes anything, the last act makes the product.
    pub fn acts(&self, tier: i32, goods: &BTreeMap<String, String>) -> Vec<Act> {
        let good = |s: &Stack| -> Option<String> {
            let key = s.item.clone().or_else(|| s.tag.as_ref().map(|t| format!("#{}", t.trim_start_matches('#'))))?;
            goods.get(&key).cloned()
        };
        let stacks = |v: &[Stack]| -> BTreeMap<String, f64> {
            let mut m = BTreeMap::new();
            for s in v {
                if let Some(g) = good(s) {
                    *m.entry(g).or_insert(0.0) += s.count;
                }
            }
            m
        };
        let mut acts = Vec::new();
        for s in self.at_tier(tier) {
            for _ in 0..s.repeat.max(1) {
                acts.push(Act { action: s.action, ticks: s.ticks.max(1), inputs: BTreeMap::new(), outputs: BTreeMap::new() });
            }
            // a repeated step uses its inputs once, on its first act, and makes its outputs once, on its last
            let n = acts.len();
            let first = n - s.repeat.max(1) as usize;
            acts[first].inputs = stacks(&s.inputs);
            acts[n - 1].outputs = stacks(&s.outputs);
        }
        if acts.iter().all(|a| a.outputs.is_empty()) {
            if let (Some(last), Some(p)) = (acts.last_mut(), good(&self.product)) {
                last.outputs.insert(p, self.product.count);
            }
        }
        acts
    }
}

#[cfg(test)]
#[path = "steps_tests.rs"]
mod tests;
