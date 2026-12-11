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
//! belt <kind> <length> <speed> <gap> <f|r> <drops after> <dark> <dropped>      f runs head to tail, r reversed
//! draw <store> <per tick> <charge>         at most one, for the belt above
//! lane <from> <to> <stack>
//! parcel <count> <at>                      nearest the tail first
//! link <f|p> <per step|-> <store>...      f fluid, p power; - for no limit; stores in remainder order
//! after
//! line ...                                 the line after running to <tick>, in the same form
//! end
//! ```
//!
//! Rates, speeds, positions, fractions and `ran` are raw Q32.32: the number times 2^32, as an integer.
//! `vectors/belts.txt` holds twenty lines with belts, and `vectors/links.txt` twenty with fluid segments and power
//! networks, in the same form.

use crate::belt::{Belt, Draw, Lane, Parcel};
use crate::line::{Flow, Line, Stage, Store};
use crate::link::{Link, Medium};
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
    for b in &line.belts {
        let way = if b.reversed { 'r' } else { 'f' };
        writeln!(out, "belt {} {} {} {} {way} {} {} {}", b.kind, b.length, b.speed.raw(), b.gap.raw(), b.drops_after, b.dark, b.dropped).unwrap();
        if let Some(d) = &b.draw {
            writeln!(out, "draw {} {} {}", d.store, d.per_tick.raw(), d.charge.raw()).unwrap();
        }
        for lane in &b.lanes {
            writeln!(out, "lane {} {} {}", lane.from, lane.to, lane.stack).unwrap();
            for p in &lane.carried {
                writeln!(out, "parcel {} {}", p.count, p.at.raw()).unwrap();
            }
        }
    }
    for l in &line.links {
        let medium = if l.medium == Medium::Fluid { 'f' } else { 'p' };
        let cap = l.per_step.map_or("-".to_string(), |c| c.to_string());
        let stores: Vec<String> = l.stores.iter().map(u32::to_string).collect();
        writeln!(out, "link {medium} {cap} {}", stores.join(" ")).unwrap();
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
            "belt" => {
                let line = lines.last_mut().ok_or_else(bad)?;
                let (speed, gap, reversed) = (Fix::from_raw(num(3)?), Fix::from_raw(num(4)?), words.get(5) == Some(&"r"));
                let (drops_after, dark, dropped) = (num(6)? as u32, num(7)? as u32, num(8)? as u64);
                line.belts.push(Belt { kind: num(1)? as u32, length: num(2)? as u32, speed, gap, reversed, draw: None, drops_after, dark, dropped, lanes: vec![] });
            }
            "draw" => {
                let belt = lines.last_mut().and_then(|l| l.belts.last_mut()).ok_or_else(bad)?;
                belt.draw = Some(Draw { store: num(1)? as u32, per_tick: Fix::from_raw(num(2)?), charge: Fix::from_raw(num(3)?) });
            }
            "lane" => {
                let belt = lines.last_mut().and_then(|l| l.belts.last_mut()).ok_or_else(bad)?;
                belt.lanes.push(Lane::new(num(1)? as u32, num(2)? as u32, num(3)? as u32));
            }
            "parcel" => {
                let lane = lines.last_mut().and_then(|l| l.belts.last_mut()).and_then(|b| b.lanes.last_mut()).ok_or_else(bad)?;
                lane.carried.push(Parcel { count: num(1)? as u32, at: Fix::from_raw(num(2)?) });
            }
            "link" => {
                let line = lines.last_mut().ok_or_else(bad)?;
                let medium = match words.get(1) { Some(&"f") => Medium::Fluid, Some(&"p") => Medium::Power, _ => return Err(bad()) };
                let per_step = if words.get(2) == Some(&"-") { None } else { Some(num(2)?) };
                let stores = (3..words.len()).map(|k| num(k).map(|n| n as u32)).collect::<Result<Vec<_>, _>>()?;
                line.links.push(Link::new(medium, stores, per_step));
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

/// The belt twenty: belt lines 0 to 19, each run for up to a game day.
pub fn standard_belts() -> Vec<Vector> {
    (0..20u64)
        .map(|seed| {
            let before = sample::belt_line(seed);
            let to = before.time + 1 + Stream::new(0xBE17, seed).below(0, 24_000);
            let mut after = before.clone();
            after.advance(to);
            Vector { before, to, after }
        })
        .collect()
}

/// The link twenty: link lines 0 to 19, each run for up to a game day.
pub fn standard_links() -> Vec<Vector> {
    (0..20u64)
        .map(|seed| {
            let before = sample::link_line(seed);
            let to = before.time + 1 + Stream::new(0x11AC, seed).below(0, 24_000);
            let mut after = before.clone();
            after.advance(to);
            Vector { before, to, after }
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::{parse, render, standard, standard_belts, standard_links, Vector};

    /// The stored vectors are the standard ones, and both ways of stepping reach each one's answer. Run with
    /// `ANNAL_BLESS=1` to write the files after a deliberate change of rules.
    fn hold(file: &str, standard: Vec<Vector>) {
        let path = format!("{}/vectors/{file}", env!("CARGO_MANIFEST_DIR"));
        if std::env::var_os("ANNAL_BLESS").is_some() {
            std::fs::write(&path, render(&standard)).unwrap();
        }
        let text = std::fs::read_to_string(&path).expect("no vectors file: run once with ANNAL_BLESS=1");
        let vectors = parse(&text).unwrap();
        assert_eq!(render(&vectors), text, "the text form round-trips");
        assert_eq!(vectors, standard, "the stored vectors are the standard ones");
        for (n, v) in vectors.iter().enumerate() {
            v.before.check().unwrap();
            let (mut measured, mut jumped) = (v.before.clone(), v.before.clone());
            measured.advance(v.to);
            jumped.advance_by_events(v.to);
            assert_eq!(measured, v.after, "{file} vector {n}, measured steps");
            assert_eq!(jumped, v.after, "{file} vector {n}, next-event steps");
        }
    }

    #[test]
    fn the_shared_vectors_hold() {
        let fifty = standard();
        assert_eq!(fifty.len(), 50);
        hold("lines.txt", fifty);
    }

    #[test]
    fn the_belt_vectors_hold() {
        let twenty = standard_belts();
        assert!(twenty.iter().filter(|v| v.after.belts.iter().any(|b| b.load() > 0)).count() >= 5, "cargo in transit in several");
        assert!(twenty.iter().any(|v| v.after.belts.iter().any(|b| b.dropped > 0)), "and some dropped");
        hold("belts.txt", twenty);
    }

    #[test]
    fn the_link_vectors_hold() {
        let twenty = standard_links();
        assert!(twenty.iter().any(|v| v.after.links.iter().any(|l| l.medium == crate::link::Medium::Power)));
        assert!(twenty.iter().any(|v| v.after.links.iter().any(|l| l.medium == crate::link::Medium::Fluid)));
        hold("links.txt", twenty);
    }
}
