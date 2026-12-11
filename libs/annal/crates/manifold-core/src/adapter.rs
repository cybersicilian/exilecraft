//! The adapter record: what a game fills in to hand a line over, in its own names, and how the engine's answer is
//! read back. A game names its inventories, tanks and batteries (**holds**), its machines (**parts**, each with the
//! flows it was measured at), its conveyors and its pipe and cable groups. [`Record::line`] turns that into a
//! [`Line`], summing a machine's flows on one hold into one, and keeps the map from the game's names to store numbers
//! so [`Record::read`] can give the amounts back by name.
//!
//! The record knows nothing of any one game: a Minecraft adapter fills it from block entities, another game from its
//! own components.

use crate::belt::{Belt, Lane};
use crate::line::{Flow, Line, LineError, Stage, Store};
use crate::link::{Link, Medium};
use annal_det::Fix;
use std::collections::BTreeMap;

/// One inventory, tank or battery the game has, by its own id.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Hold {
    pub id: String,
    pub good: u32,
    pub amount: i64,
    pub capacity: i64,
    pub matter: bool,
}

/// One machine as it was measured: per tick out of holds and into holds, by hold id.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Part {
    pub kind: u32,
    pub takes: Vec<(String, Fix)>,
    pub gives: Vec<(String, Fix)>,
}

/// One conveyor: from hold, to hold, its stack, length in blocks and speed in blocks a tick.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Conveyor {
    pub kind: u32,
    pub from: String,
    pub to: String,
    pub stack: u32,
    pub length: u32,
    pub speed: Fix,
}

/// One pipe or cable group: the holds it joins and its throughput a step.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Group {
    pub medium: Medium,
    pub holds: Vec<String>,
    pub per_step: Option<i64>,
}

#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct Record {
    pub time: u64,
    pub holds: Vec<Hold>,
    pub parts: Vec<Part>,
    pub conveyors: Vec<Conveyor>,
    pub groups: Vec<Group>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum AdaptError {
    /// A part, conveyor or group names a hold the record does not have.
    NoSuchHold(String),
    /// Two holds share an id.
    RepeatedHold(String),
    /// The line built does not pass [`Line::check`].
    Line(LineError),
}

impl Record {
    fn index(&self) -> Result<BTreeMap<&str, u32>, AdaptError> {
        let mut at = BTreeMap::new();
        for (i, h) in self.holds.iter().enumerate() {
            if at.insert(h.id.as_str(), i as u32).is_some() {
                return Err(AdaptError::RepeatedHold(h.id.clone()));
            }
        }
        Ok(at)
    }

    /// The line the record describes, checked.
    pub fn line(&self) -> Result<Line, AdaptError> {
        let at = self.index()?;
        let find = |id: &String| at.get(id.as_str()).copied().ok_or_else(|| AdaptError::NoSuchHold(id.clone()));
        // A machine's flows on one hold are one flow: their rates summed, in first-named order.
        let flows = |named: &[(String, Fix)]| -> Result<Vec<Flow>, AdaptError> {
            let mut out: Vec<Flow> = Vec::new();
            for (id, rate) in named {
                let store = find(id)?;
                match out.iter_mut().find(|f| f.store == store) {
                    Some(f) => f.per_tick = Fix::from_raw(f.per_tick.raw() + rate.raw()),
                    None => out.push(Flow { store, per_tick: *rate }),
                }
            }
            Ok(out)
        };
        let mut line = Line { time: self.time, ..Line::default() };
        line.stores = self.holds.iter().map(|h| Store { good: h.good, amount: h.amount, capacity: h.capacity, matter: h.matter }).collect();
        for p in &self.parts {
            line.stages.push(Stage::new(p.kind, flows(&p.takes)?, flows(&p.gives)?));
        }
        for c in &self.conveyors {
            line.belts.push(Belt::new(c.kind, c.length, c.speed, Lane::new(find(&c.from)?, find(&c.to)?, c.stack)));
        }
        for g in &self.groups {
            line.links.push(Link::new(g.medium, g.holds.iter().map(&find).collect::<Result<_, _>>()?, g.per_step));
        }
        line.check().map_err(AdaptError::Line)?;
        Ok(line)
    }

    /// The amounts of a line built from this record, by hold id, for the game to put back.
    pub fn read(&self, line: &Line) -> BTreeMap<String, i64> {
        self.holds.iter().zip(&line.stores).map(|(h, s)| (h.id.clone(), s.amount)).collect()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn hold(id: &str, good: u32, amount: i64, capacity: i64) -> Hold {
        Hold { id: id.into(), good, amount, capacity, matter: good != 9 }
    }

    #[test]
    fn a_record_builds_a_line_and_reads_it_back_by_name() {
        let rate = |n, d| Fix::ratio(n, d).unwrap();
        let record = Record {
            time: 0,
            holds: vec![hold("ore_chest", 1, 500, 10_000), hold("furnace_in", 1, 0, 64), hold("ingots", 2, 0, 10_000), hold("cell_a", 9, 5_000, 10_000), hold("cell_b", 9, 0, 10_000)],
            // The furnace was measured as two flows of ore (two slots): one flow of their sum.
            parts: vec![Part { kind: 7, takes: vec![("furnace_in".into(), rate(1, 40)), ("furnace_in".into(), rate(1, 40)), ("cell_b".into(), rate(5, 1))], gives: vec![("ingots".into(), rate(1, 20))] }],
            conveyors: vec![Conveyor { kind: 1, from: "ore_chest".into(), to: "furnace_in".into(), stack: 4, length: 8, speed: rate(1, 4) }],
            groups: vec![Group { medium: Medium::Power, holds: vec!["cell_a".into(), "cell_b".into()], per_step: None }],
        };
        let mut line = record.line().unwrap();
        assert_eq!(line.stages[0].takes.len(), 2);
        assert_eq!(line.stages[0].takes[0].per_tick, rate(1, 20));
        line.advance(20 * 300);
        let back = record.read(&line);
        assert!(back["ingots"] > 0, "ore rode the belt, power came over the cable, ingots were made");
        // One ore to one ingot: what is not yet an ingot is ore somewhere, or the one unit pulled into the furnace's
        // stock and not yet smelted through.
        let ore = back["ore_chest"] + back["furnace_in"] + back["ingots"] + line.belts[0].load() as i64;
        assert!((499..=500).contains(&ore), "no ore made or lost: {ore}");
        let mut wrong = record.clone();
        wrong.groups[0].holds.push("nowhere".into());
        assert_eq!(wrong.line(), Err(AdaptError::NoSuchHold("nowhere".into())));
        wrong = record.clone();
        wrong.holds.push(hold("ingots", 2, 0, 1));
        assert_eq!(wrong.line(), Err(AdaptError::RepeatedHold("ingots".into())));
    }
}
