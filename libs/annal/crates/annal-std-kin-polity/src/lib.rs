//! Kin and polity, a tier-4 standard pack with no setting: the realm rules' bones (`libs/exile-sim/rules` `realm`) as
//! events. A polity holds places and a treasury; it goes to war against another for a cause that is itself an event
//! (a defaulted loan, a border quarrel), and the war's first cause is that event, so asking why a war began walks to
//! it. In war the stronger side takes the weaker's places one by one; a war ends in peace after some years, or when
//! one side has nothing left.
//!
//! Laws (draft, T4): a place belongs to one polity at a time; a polity is at war with at most one other, and both
//! know it; every war has a cause.
//!
//! [`court`] holds who rules each polity: crownings, deaths, and plots that change the ruler (#3208).
#![forbid(unsafe_code)]

pub mod court;

use annal_det::{Fix, Hash, Stream, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};
use std::collections::{BTreeMap, BTreeSet};

pub const FORMED: u32 = 2100;
pub const WAR: u32 = 2101;
pub const PEACE: u32 = 2102;
pub const CONQUERED: u32 = 2103;
pub const FELL: u32 = 2104;
pub const SECEDED: u32 = 2105;

pub const POLITY: u32 = 1;
pub const PLACE: u32 = 2;
pub const ATTACKER: u32 = 3;
pub const DEFENDER: u32 = 4;
pub const LOSER: u32 = 5;

/// Why a war began.
pub const FOR_DEFAULT: i64 = 1;
pub const FOR_BORDER: i64 = 2;

pub fn kinds() -> Vec<Kind> {
    let mut kinds = realm_kinds();
    kinds.extend(court::kinds());
    kinds
}

fn realm_kinds() -> Vec<Kind> {
    vec![
        Kind::new(FORMED, "polity.formed", &[(POLITY, "polity"), (PLACE, "seat")]),
        Kind::new(WAR, "polity.war", &[(ATTACKER, "attacker"), (DEFENDER, "defender")]),
        Kind::new(PEACE, "polity.peace", &[(ATTACKER, "attacker"), (DEFENDER, "defender")]),
        Kind::new(CONQUERED, "polity.conquered", &[(POLITY, "taker"), (PLACE, "place"), (LOSER, "loser")]),
        Kind::new(FELL, "polity.fell", &[(POLITY, "polity")]),
        Kind::new(SECEDED, "polity.seceded", &[(POLITY, "polity"), (PLACE, "place"), (LOSER, "from")]),
    ]
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct War {
    pub enemy: u64,
    pub attacking: bool,
    pub since: u32,
    /// The war's own event.
    pub declared: Cause,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Polity {
    pub id: u64,
    pub seat: u32,
    pub places: BTreeSet<u32>,
    pub treasury: i64,
    pub war: Option<War>,
    pub formed: Cause,
}

fn int(n: i64) -> Value {
    Value::Int(n)
}

impl Polity {
    pub fn form(schema: &Schema, lane: &mut Lane, time: u32, id: u64, seat: u32, seat_entity: u64, causes: Vec<Cause>) -> Result<Polity, SchemaError> {
        let formed = lane.propose(Proposal::new(FORMED, time, vec![(POLITY, id), (PLACE, seat_entity)], causes, schema.write(FORMED, Value::List(vec![]))?));
        Ok(Polity { id, seat, places: BTreeSet::from([seat]), treasury: 0, war: None, formed })
    }
}

/// The polities of a world, by id, and which holds each place.
#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct Realm {
    pub polities: BTreeMap<u64, Polity>,
    pub holder: BTreeMap<u32, u64>,
}

impl Realm {
    pub fn add(&mut self, p: Polity) {
        for &place in &p.places {
            self.holder.insert(place, p.id);
        }
        self.polities.insert(p.id, p);
    }

    /// `a` declares war on `b` for `reason`, its first cause the event that gave it (a default, say). Refused (`None`)
    /// when either is already at war or they are the same.
    #[allow(clippy::too_many_arguments)]
    pub fn declare(&mut self, schema: &Schema, lane: &mut Lane, time: u32, year: u32, a: u64, b: u64, reason: i64, cause: Cause) -> Result<Option<Cause>, SchemaError> {
        let free = |id: u64| self.polities.get(&id).is_some_and(|p| p.war.is_none());
        if a == b || !free(a) || !free(b) {
            return Ok(None);
        }
        let declared = lane.propose(Proposal::new(WAR, time, vec![(ATTACKER, a), (DEFENDER, b)], vec![cause], schema.write(WAR, Value::List(vec![int(reason)]))?));
        self.polities.get_mut(&a).expect("free").war = Some(War { enemy: b, attacking: true, since: year, declared });
        self.polities.get_mut(&b).expect("free").war = Some(War { enemy: a, attacking: false, since: year, declared });
        Ok(Some(declared))
    }

    /// Ends `a`'s war in peace.
    pub fn peace(&mut self, schema: &Schema, lane: &mut Lane, time: u32, a: u64) -> Result<Option<Cause>, SchemaError> {
        let Some(war) = self.polities.get(&a).and_then(|p| p.war) else { return Ok(None) };
        let (att, def) = if war.attacking { (a, war.enemy) } else { (war.enemy, a) };
        let made = lane.propose(Proposal::new(PEACE, time, vec![(ATTACKER, att), (DEFENDER, def)], vec![war.declared], schema.write(PEACE, Value::List(vec![]))?));
        for id in [a, war.enemy] {
            if let Some(p) = self.polities.get_mut(&id) {
                p.war = None;
            }
        }
        Ok(Some(made))
    }

    /// `taker` takes `place` from its holder in their war, the war and `also` (the battle, say) its causes; a polity
    /// left with nothing falls.
    #[allow(clippy::too_many_arguments)]
    pub fn conquer(&mut self, schema: &Schema, lane: &mut Lane, time: u32, taker: u64, place: u32, place_entity: u64, also: Vec<Cause>) -> Result<Option<Cause>, SchemaError> {
        let Some(&loser) = self.holder.get(&place) else { return Ok(None) };
        let Some(war) = self.polities.get(&taker).and_then(|p| p.war).filter(|w| w.enemy == loser) else { return Ok(None) };
        let made = lane.propose(Proposal::new(CONQUERED, time, vec![(POLITY, taker), (PLACE, place_entity), (LOSER, loser)], std::iter::once(war.declared).chain(also).collect(), schema.write(CONQUERED, Value::List(vec![]))?));
        self.holder.insert(place, taker);
        self.polities.get_mut(&taker).expect("at war").places.insert(place);
        let l = self.polities.get_mut(&loser).expect("the holder");
        l.places.remove(&place);
        if l.seat == place {
            l.seat = l.places.iter().next().copied().unwrap_or(place);
        }
        if l.places.is_empty() {
            let gone = self.polities.remove(&loser).expect("present");
            lane.propose(Proposal::new(FELL, time, vec![(POLITY, loser)], vec![made], schema.write(FELL, Value::List(vec![int(gone.treasury)]))?));
            if let Some(p) = self.polities.get_mut(&taker) {
                p.treasury += gone.treasury.max(0);
                p.war = None;
            }
        }
        Ok(Some(made))
    }

    /// `place` breaks from its holder and becomes the seat of a new polity `id`, `causes` the seceding's causes. Refused
    /// (`None`) for a place nobody holds, a holder's seat or its last place, or a holder at war.
    #[allow(clippy::too_many_arguments)]
    pub fn secede(&mut self, schema: &Schema, lane: &mut Lane, time: u32, place: u32, place_entity: u64, id: u64, causes: Vec<Cause>) -> Result<Option<Cause>, SchemaError> {
        let Some(&from) = self.holder.get(&place) else { return Ok(None) };
        let old = &self.polities[&from];
        if old.seat == place || old.places.len() < 2 || old.war.is_some() || self.polities.contains_key(&id) {
            return Ok(None);
        }
        let made = lane.propose(Proposal::new(SECEDED, time, vec![(POLITY, id), (PLACE, place_entity), (LOSER, from)], causes, schema.write(SECEDED, Value::List(vec![]))?));
        self.polities.get_mut(&from).expect("the holder").places.remove(&place);
        self.add(Polity::form(schema, lane, time, id, place, place_entity, vec![made])?);
        Ok(Some(made))
    }

    /// Whether every place has one holder that holds it, and every war is known to both sides.
    pub fn sound(&self) -> bool {
        let held = self.polities.values().all(|p| p.places.iter().all(|pl| self.holder.get(pl) == Some(&p.id)));
        let counted: usize = self.polities.values().map(|p| p.places.len()).sum();
        let wars = self.polities.values().all(|p| p.war.is_none_or(|w| self.polities.get(&w.enemy).and_then(|e| e.war).is_some_and(|e| e.enemy == p.id && e.declared == w.declared)));
        held && wars && counted == self.holder.values().filter(|h| self.polities.contains_key(h)).count()
    }
}

/// One year of a war between `a` and its enemy, with each side's strength: the stronger may take one of the
/// weaker's places (a chance of a quarter); after `min_years` the war ends in peace with a chance of a third.
/// Returns the place taken, if any, and whether peace was made.
pub fn war_year(realm: &Realm, a: u64, strength: impl Fn(u64) -> u64, year: u32, min_years: u32, s: Stream, counter: u64) -> (Option<(u64, u32)>, bool) {
    let Some(war) = realm.polities.get(&a).and_then(|p| p.war) else { return (None, false) };
    let (sa, sb) = (strength(a), strength(war.enemy));
    let (winner, loser) = if sa >= sb { (a, war.enemy) } else { (war.enemy, a) };
    let take = s.chance(counter, Fix::ratio(1, 4).expect("a quarter")).then(|| {
        let places: Vec<u32> = realm.polities[&loser].places.iter().copied().collect();
        (winner, places[s.child(1).below(counter, places.len() as u64) as usize])
    });
    let peace = year >= war.since + min_years && s.child(2).chance(counter, Fix::ratio(1, 3).expect("a third"));
    (take, peace)
}

/// The pack's vectors: forty seeded realms of eight polities, a war a year started for a border, fought for twenty.
pub fn vectors() -> String {
    let schema = Schema::new(kinds()).expect("the pack's kinds");
    let mut out = String::new();
    for case in 0..40u64 {
        let s = Stream::new(0x9011, case);
        let mut lane = Lane::new(0);
        let mut realm = Realm::default();
        for p in 0..8u32 {
            let mut polity = Polity::form(&schema, &mut lane, 0, u64::from(p) + 1, p * 3, u64::from(p * 3), vec![]).expect("known");
            polity.places.extend([p * 3 + 1, p * 3 + 2]);
            realm.add(polity);
        }
        for year in 0..20u32 {
            let y = u64::from(year);
            let ids: Vec<u64> = realm.polities.keys().copied().collect();
            if ids.len() >= 2 {
                let (a, b) = (ids[s.below(10 * y, ids.len() as u64) as usize], ids[s.below(10 * y + 1, ids.len() as u64) as usize]);
                let cause = realm.polities[&a].formed;
                realm.declare(&schema, &mut lane, year, year, a, b, FOR_BORDER, cause).expect("known");
            }
            for a in realm.polities.keys().copied().collect::<Vec<_>>() {
                if !realm.polities.get(&a).is_some_and(|p| p.war.is_some_and(|w| w.attacking)) {
                    continue;
                }
                let (take, peace) = war_year(&realm, a, |id| realm.polities.get(&id).map_or(0, |p| p.places.len() as u64 * 10 + id % 7), year, 3, s.child(100 + a), y);
                if let Some((taker, place)) = take {
                    realm.conquer(&schema, &mut lane, year, taker, place, u64::from(place), vec![]).expect("known");
                }
                if peace && realm.polities.contains_key(&a) {
                    realm.peace(&schema, &mut lane, year, a).expect("known");
                }
            }
            assert!(realm.sound());
        }
        let holders: Vec<String> = realm.holder.values().map(|h| h.to_string()).collect();
        out.push_str(&format!("{case} {} {} {}\n", realm.polities.len(), lane.proposals.len(), holders.join(",")));
    }
    court::vectors(&schema, &mut out);
    out
}

pub fn vectors_digest() -> Hash {
    Hash::of(vectors().as_bytes())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_war_needs_a_cause_and_conquest_moves_places() {
        let schema = Schema::new(kinds()).unwrap();
        let mut lane = Lane::new(0);
        let mut realm = Realm::default();
        let a = Polity::form(&schema, &mut lane, 0, 1, 0, 100, vec![]).unwrap();
        let mut b = Polity::form(&schema, &mut lane, 0, 2, 5, 105, vec![]).unwrap();
        b.places.insert(6);
        let cause = a.formed;
        realm.add(a);
        realm.add(b);
        assert_eq!(realm.conquer(&schema, &mut lane, 1, 1, 5, 105, vec![]).unwrap(), None, "no conquest without a war");
        let war = realm.declare(&schema, &mut lane, 1, 1, 1, 2, FOR_DEFAULT, cause).unwrap().unwrap();
        assert_eq!(realm.declare(&schema, &mut lane, 1, 1, 2, 1, FOR_BORDER, cause).unwrap(), None, "one war at a time");
        assert_eq!(lane.proposals.last().unwrap().causes, vec![cause], "the war's cause is the event given");
        realm.conquer(&schema, &mut lane, 2, 1, 5, 105, vec![]).unwrap().unwrap();
        assert_eq!(realm.holder[&5], 1);
        assert!(realm.sound());
        realm.conquer(&schema, &mut lane, 3, 1, 6, 106, vec![]).unwrap().unwrap();
        assert!(!realm.polities.contains_key(&2), "a polity with nothing left falls");
        assert!(realm.polities[&1].war.is_none() && realm.sound());
        let _ = war;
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
