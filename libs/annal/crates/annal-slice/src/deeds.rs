//! The deeds phase of a year (U12): each deed due this year is recorded in its place's lane and, where people live
//! there, witnessed and told to them as a tale of the year it was done; the tale then spreads with the rest. A
//! deed in an empty place is recorded and told to nobody. An actor's fame is the places that have heard of its deeds.

use crate::{ent, Heard, Tale, World, DEEDS, DONE_IN, YEAR_DAYS};
use annal_det::Value;
use annal_model::ModelError;
use annal_sim::proposal::Lane;
use annal_std_deeds::{record, Deed};
use annal_std_faith_tales as tales;
use std::collections::BTreeMap;

impl World {
    /// Takes a deed for its year; `false` for a repeat of an id taken before.
    pub fn take_deed(&mut self, d: Deed) -> bool {
        d.place < self.cfg.regions && self.outbox.take(d)
    }

    pub(crate) fn deeds(&mut self, year: u32) -> Result<(), ModelError> {
        let due = self.outbox.due(year);
        if due.is_empty() {
            return Ok(());
        }
        let time = year * YEAR_DAYS + YEAR_DAYS - 1;
        let mut lanes: Vec<Lane> = (0..self.cfg.regions).map(|r| Lane::new(u64::from(r))).collect();
        let mut told = Vec::new();
        for d in due {
            let named = ent(DEEDS, d.id);
            let r = &self.regions[d.place as usize];
            let lane = &mut lanes[d.place as usize];
            let done = record(&self.schema, lane, time, &d, r.place, named, r.people.as_ref().map(|p| p.last).into_iter().collect())?;
            self.deed_of.insert(named, d.actor);
            if let (true, Some(people)) = (r.living(), r.people.as_ref()) {
                let said = tales::witness(&self.schema, lane, time, named, DONE_IN, Value::Int(i64::from(year)), done)?;
                let claim = tales::tell(&self.schema, lane, time, named, people.cohort, DONE_IN, Value::Int(i64::from(year)), said)?;
                told.push((d.place, named, claim));
            }
        }
        for (place, named, claim) in told {
            self.regions[place as usize].tales.insert(named, Heard { claim, value: i64::from(year), hops: 0, property: DONE_IN });
            self.tales.push(Tale { named, origin: place, year, places: vec![place] });
        }
        self.write(lanes)?;
        Ok(())
    }

    /// Each actor's fame: how many places have heard of its deeds.
    pub fn fame(&self) -> BTreeMap<u64, usize> {
        annal_std_deeds::fame(self.tales.iter().filter_map(|t| self.deed_of.get(&t.named).map(|&a| (a, t.places.as_slice()))))
    }

    /// What a place's people believe: each tale they hold, as (what it is about, what it says), and the actor when it
    /// is a deed.
    pub fn beliefs(&self, place: u32) -> Vec<(u64, u32, i64, Option<u64>)> {
        self.regions.get(place as usize).map_or_else(Vec::new, |r| r.tales.iter().map(|(&named, h)| (named, h.property, h.value, self.deed_of.get(&named).copied())).collect())
    }
}
