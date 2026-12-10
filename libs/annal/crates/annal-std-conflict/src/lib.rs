//! Conflict, a tier-4 standard pack with no setting: campaigns on the crossing graph. A war's attacker musters an
//! army from its people; each season of campaigning the army either marches one crossing toward the nearest place
//! the enemy holds or, standing next to it, fights for it against its garrison. Away from its own places an army's
//! supply runs down, and short of supply it tires faster; a tired or broken army goes home and the campaign ends.
//! Every march, battle and ending is an event caused by the one before, back to the muster and the war.
//!
//! Laws (draft, T4): an army's strength never grows on campaign; supply and exhaustion stay within 0 and 1,000;
//! a campaign ends exactly once.
#![forbid(unsafe_code)]

use annal_det::{Hash, Stream, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};
use std::collections::{BTreeMap, VecDeque};

pub const MUSTERED: u32 = 2200;
pub const MARCHED: u32 = 2201;
pub const BATTLE: u32 = 2202;
pub const ENDED: u32 = 2203;

pub const ARMY: u32 = 1;
pub const POLITY: u32 = 2;
pub const PLACE: u32 = 3;

pub const FULL: u32 = 1_000;
/// Why a campaign ended.
pub const TIRED: i64 = 1;
pub const BROKEN: i64 = 2;
pub const NOWHERE: i64 = 3;
pub const RECALLED: i64 = 4;

pub fn kinds() -> Vec<Kind> {
    vec![
        Kind::new(MUSTERED, "conflict.mustered", &[(ARMY, "army"), (POLITY, "polity")]),
        Kind::new(MARCHED, "conflict.marched", &[(ARMY, "army"), (PLACE, "place")]),
        Kind::new(BATTLE, "conflict.battle", &[(ARMY, "army"), (PLACE, "place")]),
        Kind::new(ENDED, "conflict.ended", &[(ARMY, "army")]),
    ]
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Campaign {
    pub army: u64,
    pub polity: u64,
    pub enemy: u64,
    pub at: u32,
    pub strength: u64,
    pub supply: u32,
    pub exhaustion: u32,
    /// The campaign's latest event.
    pub last: Cause,
}

/// What a season of campaigning did.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Season {
    Marched(u32),
    /// A battle at a place: won (the place is the attacker's to take) or lost.
    Fought { place: u32, won: bool },
    Ended(i64),
}

fn int(n: i64) -> Value {
    Value::Int(n)
}

/// The first step from `from` toward the nearest place `target` holds, and how far that place is.
pub fn toward(next: &[Vec<u32>], from: u32, target: impl Fn(u32) -> bool) -> Option<(u32, u32)> {
    let mut back: BTreeMap<u32, u32> = BTreeMap::from([(from, from)]);
    let mut queue = VecDeque::from([(from, 0u32)]);
    while let Some((p, d)) = queue.pop_front() {
        if p != from && target(p) {
            let mut step = p;
            while back[&step] != from {
                step = back[&step];
            }
            return Some((step, d));
        }
        for &n in &next[p as usize] {
            if let std::collections::btree_map::Entry::Vacant(e) = back.entry(n) {
                e.insert(p);
                queue.push_back((n, d + 1));
            }
        }
    }
    None
}

impl Campaign {
    /// Musters an army of `strength` at `home` for the war `war`.
    pub fn muster(schema: &Schema, lane: &mut Lane, time: u32, army: u64, polity: u64, enemy: u64, home: u32, strength: u64, war: Cause) -> Result<Campaign, SchemaError> {
        let last = lane.propose(Proposal::new(MUSTERED, time, vec![(ARMY, army), (POLITY, polity)], vec![war], schema.write(MUSTERED, Value::List(vec![int(strength as i64), int(i64::from(home))]))?));
        Ok(Campaign { army, polity, enemy, at: home, strength, supply: FULL, exhaustion: 0, last })
    }

    /// One season. `holder` says who holds a place; `garrison` how strong a place's defence is; `entity` a place's
    /// entity for the record.
    #[allow(clippy::too_many_arguments)]
    pub fn season(&mut self, schema: &Schema, lane: &mut Lane, time: u32, next: &[Vec<u32>], holder: impl Fn(u32) -> Option<u64>, garrison: impl Fn(u32) -> u64, entity: impl Fn(u32) -> u64, s: Stream, counter: u64) -> Result<Season, SchemaError> {
        let home = holder(self.at) == Some(self.polity);
        self.supply = if home { FULL } else { self.supply.saturating_sub(150) };
        self.exhaustion = (self.exhaustion + 60 + if self.supply < 300 { 160 } else { 0 }).min(FULL);
        let end = |c: &mut Campaign, lane: &mut Lane, why: i64| -> Result<Season, SchemaError> {
            c.last = lane.propose(Proposal::new(ENDED, time, vec![(ARMY, c.army)], vec![c.last], schema.write(ENDED, Value::List(vec![int(why), int(c.strength as i64)]))?));
            Ok(Season::Ended(why))
        };
        if self.exhaustion >= FULL {
            return end(self, lane, TIRED);
        }
        if self.strength < 10 {
            return end(self, lane, BROKEN);
        }
        let enemy = self.enemy;
        let Some((step, far)) = toward(next, self.at, |p| holder(p) == Some(enemy)) else { return end(self, lane, NOWHERE) };
        if far > 1 {
            self.at = step;
            self.last = lane.propose(Proposal::new(MARCHED, time, vec![(ARMY, self.army), (PLACE, entity(step))], vec![self.last], schema.write(MARCHED, Value::List(vec![int(i64::from(self.supply)), int(i64::from(self.exhaustion))]))?));
            return Ok(Season::Marched(step));
        }
        // Next to an enemy place: fight for it. Power is strength, worn by exhaustion, times a draw of a half to
        // one and a half; the defence is the garrison times its own draw.
        let power = self.strength * u64::from(FULL - self.exhaustion) / u64::from(FULL) * (500 + s.below(counter, 1_001)) / 1_000;
        let defence = garrison(step) * (500 + s.child(1).below(counter, 1_001)) / 1_000;
        let won = power > defence;
        let lost = self.strength * if won { 10 + s.child(2).below(counter, 15) } else { 25 + s.child(2).below(counter, 25) } / 100;
        self.strength -= lost.min(self.strength);
        self.exhaustion = (self.exhaustion + if won { 80 } else { 200 }).min(FULL);
        if won {
            self.at = step;
        }
        self.last = lane.propose(Proposal::new(BATTLE, time, vec![(ARMY, self.army), (PLACE, entity(step))], vec![self.last], schema.write(BATTLE, Value::List(vec![int(power as i64), int(defence as i64), int(i64::from(won)), int(lost as i64)]))?));
        Ok(Season::Fought { place: step, won })
    }

    /// Ends the campaign because the war is over.
    pub fn recall(&mut self, schema: &Schema, lane: &mut Lane, time: u32) -> Result<Cause, SchemaError> {
        self.last = lane.propose(Proposal::new(ENDED, time, vec![(ARMY, self.army)], vec![self.last], schema.write(ENDED, Value::List(vec![int(RECALLED), int(self.strength as i64)]))?));
        Ok(self.last)
    }

    pub fn sound(&self) -> bool {
        self.supply <= FULL && self.exhaustion <= FULL
    }
}

/// The pack's vectors: forty seeded campaigns on a ring of twelve places with chords, each to its end.
pub fn vectors() -> String {
    let schema = Schema::new(kinds()).expect("the pack's kinds");
    let mut out = String::new();
    for case in 0..40u64 {
        let s = Stream::new(0xC0F1, case);
        let graph = annal_sim::spread::Graph::ring_with_chords(12, 3, s.child(1));
        let mut holder: Vec<u64> = (0..12).map(|p| if p < 6 { 1 } else { 2 }).collect();
        let mut lane = Lane::new(0);
        let start = Cause::Seq(0);
        let mut c = Campaign::muster(&schema, &mut lane, 0, 99, 1, 2, s.below(0, 6) as u32, 200 + s.below(1, 400), start).expect("known");
        let mut seasons = Vec::new();
        for season in 0..40u64 {
            let got = c.season(&schema, &mut lane, season as u32, &graph.next, |p| Some(holder[p as usize]), |p| 40 + 5 * u64::from(p), u64::from, s.child(2), season).expect("known");
            assert!(c.sound());
            if let Season::Fought { place, won: true } = got {
                holder[place as usize] = 1;
            }
            seasons.push(match got {
                Season::Marched(p) => format!("m{p}"),
                Season::Fought { place, won } => format!("{}{place}", if won { "W" } else { "L" }),
                Season::Ended(why) => format!("e{why}"),
            });
            if matches!(got, Season::Ended(_)) {
                break;
            }
        }
        out.push_str(&format!("{case} {} {} {}\n", c.strength, lane.proposals.len(), seasons.join(" ")));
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
    fn an_army_marches_fights_and_tires() {
        let schema = Schema::new(kinds()).unwrap();
        // A line of places 0-1-2-3-4: we hold 0, the enemy holds 4.
        let next: Vec<Vec<u32>> = (0..5u32).map(|p| [p.wrapping_sub(1), p + 1].into_iter().filter(|&q| q < 5).collect()).collect();
        assert_eq!(toward(&next, 0, |p| p == 4), Some((1, 4)));
        let mut lane = Lane::new(0);
        let mut c = Campaign::muster(&schema, &mut lane, 0, 9, 1, 2, 0, 500, Cause::Seq(0)).unwrap();
        let holder = |p: u32| Some(if p == 4 { 2 } else if p == 0 { 1 } else { 3 });
        let mut log = Vec::new();
        for t in 1..30u32 {
            let before = c.strength;
            let got = c.season(&schema, &mut lane, t, &next, holder, |_| 50, u64::from, Stream::new(1, 2), u64::from(t)).unwrap();
            assert!(c.strength <= before && c.sound());
            log.push(got);
            if matches!(got, Season::Ended(_) | Season::Fought { won: true, .. }) {
                break;
            }
        }
        assert_eq!(&log[..3], &[Season::Marched(1), Season::Marched(2), Season::Marched(3)]);
        assert!(matches!(log[3], Season::Fought { place: 4, .. }), "{log:?}");
        // Every event after the muster is caused by the one before it.
        for w in lane.proposals.windows(2) {
            assert_eq!(w[1].causes, vec![Cause::Local(lane.proposals.iter().position(|p| p == &w[0]).unwrap())]);
        }
    }

    #[test]
    fn an_army_far_from_home_tires_and_ends() {
        let schema = Schema::new(kinds()).unwrap();
        let next: Vec<Vec<u32>> = (0..40u32).map(|p| [p.wrapping_sub(1), p + 1].into_iter().filter(|&q| q < 40).collect()).collect();
        let mut lane = Lane::new(0);
        let mut c = Campaign::muster(&schema, &mut lane, 0, 9, 1, 2, 0, 500, Cause::Seq(0)).unwrap();
        let mut ended = None;
        for t in 1..60u32 {
            if let Season::Ended(why) = c.season(&schema, &mut lane, t, &next, |p| Some(if p == 39 { 2 } else { 3 }), |_| 50, u64::from, Stream::new(1, 2), u64::from(t)).unwrap() {
                ended = Some(why);
                break;
            }
        }
        assert_eq!(ended, Some(TIRED), "a long march without supply tires the army out");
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
