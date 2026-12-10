//! The shared vectors: lines before and after a run, written as plain text so any implementation of the rules (this
//! crate, Manifold's Java) can be held to the same answers. `vectors/lines.txt` holds the standard fifty.
//!
//! ```text
//! vector <n> to <tick>
//! line <time>                              the line before
//! store <good> <amount> <capacity> <m|e>   m for matter, e for energy; stores number from 0 in order
//! stage <kind> <ran>
//! take <store> <per tick> <stock>
//! give <store> <per tick> <credit>
//! after
//! line ...                                 the line after running to <tick>, in the same form
//! end
//! ```
//!
//! Rates, fractions and `ran` are raw Q32.32: the number times 2^32, as an integer.

use crate::line::{Flow, Line, Stage, Store};
use crate::sample;
use annal_det::{Fix, Stream};
use std::fmt::Write;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Vector {
    pub before: Line,
    pub to: u64,
    pub after: Line,
}

fn line_text(line: &Line, out: &mut String) {
    writeln!(out, "line {}", line.time).unwrap();
    for s in &line.stores {
        writeln!(out, "store {} {} {} {}", s.good, s.amount, s.capacity, if s.matter { 'm' } else { 'e' }).unwrap();
    }
    for st in &line.stages {
        writeln!(out, "stage {} {}", st.kind, st.ran.raw()).unwrap();
        for (f, stock) in st.takes.iter().zip(&st.stock) {
            writeln!(out, "take {} {} {}", f.store, f.per_tick.raw(), stock.raw()).unwrap();
        }
        for (f, credit) in st.gives.iter().zip(&st.credit) {
            writeln!(out, "give {} {} {}", f.store, f.per_tick.raw(), credit.raw()).unwrap();
        }
    }
}

pub fn render(vectors: &[Vector]) -> String {
    let mut out = String::new();
    for (n, v) in vectors.iter().enumerate() {
        writeln!(out, "vector {n} to {}", v.to).unwrap();
        line_text(&v.before, &mut out);
        out.push_str("after\n");
        line_text(&v.after, &mut out);
        out.push_str("end\n");
    }
    out
}

pub fn parse(text: &str) -> Result<Vec<Vector>, String> {
    let mut vectors = Vec::new();
    let mut lines: Vec<Line> = Vec::new();
    let mut to = 0u64;
    for (at, row) in text.lines().enumerate() {
        let bad = || format!("line {}: {row}", at + 1);
        let words: Vec<&str> = row.split_whitespace().collect();
        let num = |i: usize| -> Result<i64, String> { words.get(i).and_then(|w| w.parse().ok()).ok_or_else(bad) };
        match words.first().copied().unwrap_or("") {
            "vector" => {
                to = num(3)? as u64;
                lines.clear();
            }
            "line" => lines.push(Line { time: num(1)? as u64, ..Line::default() }),
            "after" => {}
            "store" => {
                let line = lines.last_mut().ok_or_else(bad)?;
                let matter = words.get(4) == Some(&"m");
                line.stores.push(Store { good: num(1)? as u32, amount: num(2)?, capacity: num(3)?, matter });
            }
            "stage" => {
                let line = lines.last_mut().ok_or_else(bad)?;
                let mut stage = Stage::new(num(1)? as u32, vec![], vec![]);
                stage.ran = Fix::from_raw(num(2)?);
                line.stages.push(stage);
            }
            side @ ("take" | "give") => {
                let line = lines.last_mut().ok_or_else(bad)?;
                let flow = Flow { store: num(1)? as u32, per_tick: Fix::from_raw(num(2)?) };
                let carried = Fix::from_raw(num(3)?);
                let stage = line.stages.last_mut().ok_or_else(bad)?;
                if side == "take" {
                    stage.takes.push(flow);
                    stage.stock.push(carried);
                } else {
                    stage.gives.push(flow);
                    stage.credit.push(carried);
                }
            }
            "end" if lines.len() == 2 => {
                let after = lines.pop().expect("two lines");
                vectors.push(Vector { before: lines.pop().expect("two lines"), to, after });
            }
            _ => return Err(bad()),
        }
    }
    Ok(vectors)
}

/// The standard fifty: sample lines 0 to 49, each run for up to two game hours, most to a tick that is not a whole
/// step.
pub fn standard() -> Vec<Vector> {
    (0..50u64)
        .map(|seed| {
            let before = sample::line(seed);
            let to = before.time + 1 + Stream::new(0x5EC7, seed).below(0, 144_000);
            let mut after = before.clone();
            after.advance(to);
            Vector { before, to, after }
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::{parse, render, standard};

    /// The stored vectors are the standard fifty, and both ways of stepping reach each one's answer. Run with
    /// `ANNAL_BLESS=1` to write the file after a deliberate change of rules.
    #[test]
    fn the_shared_vectors_hold() {
        let path = concat!(env!("CARGO_MANIFEST_DIR"), "/vectors/lines.txt");
        if std::env::var_os("ANNAL_BLESS").is_some() {
            std::fs::write(path, render(&standard())).unwrap();
        }
        let text = std::fs::read_to_string(path).expect("vectors/lines.txt: run once with ANNAL_BLESS=1");
        let vectors = parse(&text).unwrap();
        assert_eq!(vectors.len(), 50);
        assert_eq!(render(&vectors), text, "the text form round-trips");
        assert_eq!(vectors, standard(), "the stored vectors are the standard ones");
        for (n, v) in vectors.iter().enumerate() {
            v.before.check().unwrap();
            let (mut measured, mut jumped) = (v.before.clone(), v.before.clone());
            measured.advance(v.to);
            jumped.advance_by_events(v.to);
            assert_eq!(measured, v.after, "vector {n}, measured steps");
            assert_eq!(jumped, v.after, "vector {n}, next-event steps");
        }
    }
}
