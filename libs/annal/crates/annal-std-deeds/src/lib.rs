//! Deeds, a tier-4 standard pack with no setting (U12, #3177). A deed is something an adapter says happened: a
//! player's act in the game, or an event a game master records from a session. It comes with an id the adapter
//! chooses; the [`Outbox`] takes each id once, so a deed sent twice (a retry, a replay) is recorded once. A recorded
//! deed names its actor and its place; the runtime turns it into a tale told where it happened, and the tale spreads
//! like any other. An actor's **fame** is how many places have heard of its deeds.
//!
//! Laws (draft, T4): deed ingest is idempotent; fame never falls while every tale is remembered.
#![forbid(unsafe_code)]

use annal_det::{Hash, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};
use std::collections::{BTreeMap, BTreeSet};

pub const DONE: u32 = 2500;
pub const ACTOR: u32 = 1;
pub const PLACE: u32 = 2;
pub const TALE: u32 = 3;

pub fn kinds() -> Vec<Kind> {
    vec![Kind::new(DONE, "deeds.done", &[(ACTOR, "actor"), (PLACE, "place"), (TALE, "tale")])]
}

/// A deed as an adapter sends it. `act` is the adapter's own code for what was done (its words live in its handles).
#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub struct Deed {
    pub id: u64,
    pub actor: u64,
    pub place: u32,
    pub act: u32,
    pub year: u32,
}

/// Deeds waiting for their year, each id taken once.
#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct Outbox {
    seen: BTreeSet<u64>,
    waiting: Vec<Deed>,
}

impl Outbox {
    /// Takes a deed; `false` when its id was taken before (the deed is dropped).
    pub fn take(&mut self, d: Deed) -> bool {
        if !self.seen.insert(d.id) {
            return false;
        }
        self.waiting.push(d);
        true
    }

    /// The deeds due by `year`, in id order, removed from the box.
    pub fn due(&mut self, year: u32) -> Vec<Deed> {
        let (mut due, later): (Vec<Deed>, Vec<Deed>) = self.waiting.drain(..).partition(|d| d.year <= year);
        self.waiting = later;
        due.sort();
        due
    }

    pub fn waiting(&self) -> usize {
        self.waiting.len()
    }
}

/// Records a deed: its actor, its place's entity and the tale entity it becomes.
pub fn record(schema: &Schema, lane: &mut Lane, time: u32, d: &Deed, place: u64, tale: u64, causes: Vec<Cause>) -> Result<Cause, SchemaError> {
    let mut roles = vec![(ACTOR, d.actor), (PLACE, place), (TALE, tale)];
    roles.sort();
    Ok(lane.propose(Proposal::new(DONE, time, roles, causes, schema.write(DONE, Value::List(vec![Value::Int(d.id as i64), Value::Int(i64::from(d.act))]))?)))
}

/// Fame: for each actor, the places that have heard of any of its deeds. `heard` gives, for each deed tale, its
/// actor and the places that heard it.
pub fn fame<'a>(heard: impl IntoIterator<Item = (u64, &'a [u32])>) -> BTreeMap<u64, usize> {
    let mut places: BTreeMap<u64, BTreeSet<u32>> = BTreeMap::new();
    for (actor, at) in heard {
        places.entry(actor).or_default().extend(at.iter().copied());
    }
    places.into_iter().map(|(a, p)| (a, p.len())).collect()
}

/// The pack's vectors: a seeded stream of deeds with repeats through an outbox, a line for each year's due deeds.
pub fn vectors() -> String {
    let s = annal_det::Stream::new(0xDEED, 0);
    let mut outbox = Outbox::default();
    let mut out = String::new();
    for n in 0..400u64 {
        let id = s.below(n * 5, 300);
        let d = Deed { id, actor: 1 + s.below(n * 5 + 1, 5), place: s.below(n * 5 + 2, 20) as u32, act: s.below(n * 5 + 3, 4) as u32, year: s.below(n * 5 + 4, 40) as u32 };
        outbox.take(d);
        if n % 10 == 9 {
            let due: Vec<String> = outbox.due((n / 10) as u32).iter().map(|d| format!("{}:{}@{}", d.id, d.actor, d.place)).collect();
            out.push_str(&format!("{} {} {}\n", n / 10, outbox.waiting(), due.join(" ")));
        }
    }
    out
}

pub fn vectors_digest() -> Hash {
    Hash::of(vectors().as_bytes())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_deed_sent_twice_is_taken_once() {
        let mut o = Outbox::default();
        let d = Deed { id: 7, actor: 1, place: 2, act: 0, year: 3 };
        assert!(o.take(d));
        assert!(!o.take(Deed { act: 9, ..d }), "the same id again is a repeat, whatever it says");
        assert!(o.due(2).is_empty());
        assert_eq!(o.due(3), vec![d]);
        assert!(!o.take(d), "taken ids stay taken after they are due");
    }

    #[test]
    fn fame_counts_places_once() {
        let f = fame([(1, &[1u32, 2][..]), (1, &[2, 3][..]), (2, &[5][..])]);
        assert_eq!(f[&1], 3);
        assert_eq!(f[&2], 1);
    }

    #[test]
    fn the_vectors_hold() {
        let path = concat!(env!("CARGO_MANIFEST_DIR"), "/vectors.txt");
        let now = vectors();
        if std::env::var_os("ANNAL_BLESS").is_some() {
            std::fs::write(path, &now).unwrap();
        }
        assert_eq!(std::fs::read_to_string(path).expect("vectors.txt (bless with ANNAL_BLESS=1)"), now);
    }
}
