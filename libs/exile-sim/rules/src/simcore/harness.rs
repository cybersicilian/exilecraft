//! The determinism every system in the core owes (docs/spacetime.md § The sim core). The database runs a system in
//! many short calls, writes its state to rows between them, and may be asked to run it again after a lost answer; the
//! web view folds the same rules in Wasm. All of that is only safe if a system's end does not depend on how time was
//! cut up or on a trip through its rows. These checks say so for any [`Stepper`], natively, under `cargo test`.

use serde::Serialize;
use serde::de::DeserializeOwned;
use serde_json::Value;

/// A system that runs forward in game time from a state it can be written to and read back from.
pub trait Stepper: Clone + Serialize + DeserializeOwned {
    /// The game time it has been run to.
    fn time(&self) -> i64;
    /// Runs it to `to`.
    fn run_to(&mut self, to: i64);
}

/// The state as JSON values, which compare exactly (numbers by their bits once read back).
pub fn snapshot<S: Serialize>(s: &S) -> Value {
    serde_json::to_value(s).expect("a state is JSON")
}

/// Written to text and read back, as a row holds it.
pub fn through_rows<S: Serialize + DeserializeOwned>(s: &S) -> S {
    let text = serde_json::to_string(s).expect("a state is JSON");
    serde_json::from_str(&text).expect("a state reads back")
}

/// Run to `to` in one call, or in one call per cut: the same end. For systems that are exact over any cut.
pub fn splits_agree<S: Stepper>(start: &S, cuts: &[i64], to: i64) -> Result<(), String> {
    let mut whole = start.clone();
    whole.run_to(to);
    let mut cut = start.clone();
    for &t in cuts.iter().chain([&to]) {
        cut.run_to(t);
    }
    same("one call", &snapshot(&whole), "cut up", &snapshot(&cut))
}

/// Run through the same cuts in memory, or written to rows and read back at every cut as the database does: the same
/// end. Every system must pass this one.
pub fn rows_agree<S: Stepper>(start: &S, cuts: &[i64], to: i64) -> Result<(), String> {
    let (mut kept, mut stored) = (start.clone(), through_rows(start));
    for &t in cuts.iter().chain([&to]) {
        kept.run_to(t);
        stored.run_to(t);
        stored = through_rows(&stored);
    }
    same("in memory", &snapshot(&kept), "through rows", &snapshot(&stored))
}

/// The same start run twice ends the same: no hidden state (a global, a clock, a hash map's order).
pub fn repeatable<S: Stepper>(start: &S, to: i64) -> Result<(), String> {
    let (mut a, mut b) = (start.clone(), start.clone());
    a.run_to(to);
    b.run_to(to);
    same("first run", &snapshot(&a), "second run", &snapshot(&b))
}

fn same(a_name: &str, a: &Value, b_name: &str, b: &Value) -> Result<(), String> {
    match first_difference(a, b, "$") {
        None => Ok(()),
        Some(d) => Err(format!("{a_name} and {b_name} differ at {d}")),
    }
}

/// The first place two values differ, as a JSON path with both sides.
pub fn first_difference(a: &Value, b: &Value, at: &str) -> Option<String> {
    match (a, b) {
        (Value::Object(x), Value::Object(y)) => {
            for (k, v) in x {
                let here = format!("{at}.{k}");
                match y.get(k) {
                    Some(w) => {
                        if let Some(d) = first_difference(v, w, &here) {
                            return Some(d);
                        }
                    }
                    None => return Some(format!("{here}: only on the left")),
                }
            }
            y.keys().find(|k| !x.contains_key(*k)).map(|k| format!("{at}.{k}: only on the right"))
        }
        (Value::Array(x), Value::Array(y)) => {
            for (i, (v, w)) in x.iter().zip(y).enumerate() {
                if let Some(d) = first_difference(v, w, &format!("{at}[{i}]")) {
                    return Some(d);
                }
            }
            (x.len() != y.len()).then(|| format!("{at}: {} items against {}", x.len(), y.len()))
        }
        _ => (a != b).then(|| format!("{at}: {a} against {b}")),
    }
}

/// Source text of the rules that must not appear: calls whose bits differ between the host's maths library and
/// Wasm's. Exponentials, logarithms, powers and trigonometry go through `libm`, which gives the same bits everywhere;
/// `sqrt` and `powi(2)` are exact and allowed.
pub const UNPORTABLE: &[&str] = &[
    ".powf(", ".exp(", ".exp2(", ".exp_m1(", ".ln(", ".ln_1p(", ".log(", ".log2(", ".log10(", ".sin(", ".cos(", ".tan(",
    ".asin(", ".acos(", ".atan(", ".atan2(", ".sinh(", ".cosh(", ".tanh(", ".hypot(", ".cbrt(", ".sin_cos(",
    "HashMap", "HashSet", "SystemTime", "Instant::now", "thread_rng",
];

/// Lines of `source` that use something in [`UNPORTABLE`], ignoring comments.
pub fn unportable(source: &str) -> Vec<String> {
    source
        .lines()
        .enumerate()
        .filter_map(|(i, line)| {
            let code = line.split("//").next().unwrap_or("");
            UNPORTABLE.iter().find(|u| code.contains(**u)).map(|u| format!("line {}: {u}", i + 1))
        })
        .collect()
}
