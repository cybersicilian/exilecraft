//! Faith and tales, a tier-4 standard pack with no setting. A faith is founded by a figure in a place and spreads
//! place to place by tier 3's spread kernel, each conversion caused by the one it came from. A tale is a claim
//! (tier 2) about something that happened: the record's own, witnessed from the fact, then each place's version,
//! heard from a neighbour's and sometimes changed in the retelling by a distortion operator. A work (a ballad, a
//! chronicle) is made by a figure and carries claims and facts as its causes, so every line of it traces back to
//! what happened. A distortion is never a fact: the record's claims are written only through [`record`], which
//! refuses one that rests on a distorted chain.
#![forbid(unsafe_code)]

use annal_det::{Fix, Stream, Value};
use annal_model::{verify_record, ClaimKind, Kind, ModelError, Rank, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};
use annal_store::dir::Dir;
use annal_store::Log;
use std::collections::BTreeSet;

pub const FOUNDED: u32 = 1500;
pub const CONVERTED: u32 = 1501;
pub const TOLD: u32 = 1502;
pub const WORK: u32 = 1503;

pub const FAITH: u32 = 1;
pub const FOUNDER: u32 = 2;
pub const PLACE: u32 = 3;
pub const SUBJECT: u32 = 4;
pub const HOLDER: u32 = 5;
pub const MAKER: u32 = 6;
pub const MADE: u32 = 7;

/// Tales are claims of this kind.
pub const TALE: ClaimKind = ClaimKind { kind: TOLD, subject: SUBJECT, holder: HOLDER };

/// The forms a work takes.
pub const BALLAD: i64 = 1;
pub const CHRONICLE: i64 = 2;

pub fn kinds() -> Vec<Kind> {
    vec![
        Kind::new(FOUNDED, "faith.founded", &[(FAITH, "faith"), (FOUNDER, "founder"), (PLACE, "place")]),
        Kind::new(CONVERTED, "faith.converted", &[(FAITH, "faith"), (PLACE, "place")]),
        Kind::new(TOLD, "tales.told", &[(SUBJECT, "subject"), (HOLDER, "holder")]),
        Kind::new(WORK, "tales.work", &[(MADE, "work"), (MAKER, "maker"), (PLACE, "place")]),
    ]
}

pub fn found(schema: &Schema, lane: &mut Lane, time: u32, faith: u64, founder: u64, place: u64, causes: Vec<Cause>) -> Result<Cause, SchemaError> {
    let payload = schema.write(FOUNDED, Value::Nil)?;
    Ok(lane.propose(Proposal::new(FOUNDED, time, vec![(FAITH, faith), (FOUNDER, founder), (PLACE, place)], causes, payload)))
}

/// `place` takes the faith, from the conversion (or founding) `from`.
pub fn convert(schema: &Schema, lane: &mut Lane, time: u32, faith: u64, place: u64, from: Cause) -> Result<Cause, SchemaError> {
    let payload = schema.write(CONVERTED, Value::Nil)?;
    Ok(lane.propose(Proposal::new(CONVERTED, time, vec![(FAITH, faith), (PLACE, place)], vec![from], payload)))
}

/// A claim by `holder` about `subject`, heard from (or witnessed in) `parent`.
pub fn tell(schema: &Schema, lane: &mut Lane, time: u32, subject: u64, holder: u64, property: u32, value: Value, parent: Cause) -> Result<Cause, SchemaError> {
    let payload = schema.write(TOLD, ClaimKind::body(property, value, Rank::Normal))?;
    Ok(lane.propose(Proposal::new(TOLD, time, TALE.roles(subject, Some(holder)), vec![parent], payload)))
}

/// The record's own claim about `subject`, from `parent` (a fact, or a claim already in the log). Refused when the
/// parent is a claim whose chain holds a distortion or which says something else.
#[allow(clippy::too_many_arguments)]
pub fn record<D: Dir>(log: &Log<D>, schema: &Schema, lane: &mut Lane, time: u32, subject: u64, property: u32, value: Value, parent: u64) -> Result<Cause, ModelError> {
    verify_record(log, schema, &TALE, &BTreeSet::new(), parent, property, &value)?;
    let payload = schema.write(TOLD, ClaimKind::body(property, value, Rank::Normal))?;
    Ok(lane.propose(Proposal::new(TOLD, time, TALE.roles(subject, None), vec![Cause::Seq(parent)], payload)))
}

/// A record claim straight from a fact proposed in the same lane (a witness): nothing to verify, since its parent
/// is a fact, not a claim.
pub fn witness(schema: &Schema, lane: &mut Lane, time: u32, subject: u64, property: u32, value: Value, fact: Cause) -> Result<Cause, SchemaError> {
    let payload = schema.write(TOLD, ClaimKind::body(property, value, Rank::Normal))?;
    Ok(lane.propose(Proposal::new(TOLD, time, TALE.roles(subject, None), vec![fact], payload)))
}

/// A work of `form` made by `maker` in `place`, carrying `causes` (the claims and facts it tells of; at most 255).
pub fn make(schema: &Schema, lane: &mut Lane, time: u32, work: u64, maker: u64, place: u64, form: i64, causes: Vec<Cause>) -> Result<Cause, SchemaError> {
    let payload = schema.write(WORK, Value::List(vec![Value::Int(form)]))?;
    Ok(lane.propose(Proposal::new(WORK, time, vec![(MADE, work), (MAKER, maker), (PLACE, place)], causes, payload)))
}

/// The distortion operators. A retelling keeps the value with chance `1 - p`; otherwise one operator changes it.
#[derive(Clone, Debug, PartialEq, Eq)]
pub enum Distortion {
    /// A number moved by 1 to `max` either way (a date misremembered, a count inflated).
    Shift(i64),
    /// The value swapped for another of these (the wrong villain, the wrong town).
    Swap(Vec<i64>),
}

/// The value as retold: with chance `p` changed by one of `ops`, chosen by the stream. A value an operator cannot
/// change (not a number, or nothing to swap to) is kept.
pub fn retell(value: &Value, ops: &[Distortion], p: Fix, s: Stream, counter: u64) -> Value {
    let Value::Int(n) = value else { return value.clone() };
    if ops.is_empty() || !s.chance(3 * counter, p) {
        return value.clone();
    }
    match &ops[s.below(3 * counter + 1, ops.len() as u64) as usize] {
        Distortion::Shift(max) if *max > 0 => {
            let by = 1 + s.below(3 * counter + 2, *max as u64) as i64;
            Value::Int(if s.at(3 * counter + 2) & 1 == 0 { n + by } else { n - by })
        }
        Distortion::Swap(others) => {
            let others: Vec<i64> = others.iter().copied().filter(|o| o != n).collect();
            if others.is_empty() { value.clone() } else { Value::Int(others[s.below(3 * counter + 2, others.len() as u64) as usize]) }
        }
        Distortion::Shift(_) => value.clone(),
    }
}

/// The pack's vectors: a tale retold down chains of forty tellers, two hundred times, with both operators.
pub fn vectors() -> String {
    let ops = [Distortion::Shift(12), Distortion::Swap(vec![3, 5, 8, 13])];
    let p = Fix::ratio(3, 10).expect("three tenths");
    let mut out = String::new();
    for chain in 0..200u64 {
        let s = Stream::new(0xFA1, chain);
        let mut v = Value::Int(s.below(0, 300) as i64);
        let mut line = format!("{chain}");
        for teller in 0..40u64 {
            v = retell(&v, &ops, p, s.child(teller), teller);
            if let Value::Int(n) = v {
                line.push_str(&format!(" {n}"));
            }
        }
        out.push_str(&line);
        out.push('\n');
    }
    out
}

pub fn vectors_digest() -> annal_det::Hash {
    annal_det::Hash::of(vectors().as_bytes())
}

#[cfg(test)]
mod tests {
    use super::*;
    use annal_model::{trace, Root, Step};
    use annal_sim::proposal::commit;
    use annal_store::dir::MemDir;

    const BURNED_IN: u32 = 1;

    #[test]
    fn retelling_changes_a_value_only_as_often_as_asked() {
        let ops = [Distortion::Shift(10), Distortion::Swap(vec![1, 2, 3])];
        let quarter = Fix::ratio(1, 4).unwrap();
        let changed = (0..4_000).filter(|i| retell(&Value::Int(50), &ops, quarter, Stream::new(5, 0), *i) != Value::Int(50)).count();
        assert!((800..1_200).contains(&changed), "{changed} of 4,000");
        assert!((0..200).all(|i| retell(&Value::Int(50), &ops, Fix::ZERO, Stream::new(5, 0), i) == Value::Int(50)));
        assert_eq!(retell(&Value::Text("x".into()), &ops, Fix::ONE, Stream::new(5, 0), 0), Value::Text("x".into()));
        assert_eq!(retell(&Value::Int(1), &[Distortion::Swap(vec![1])], Fix::ONE, Stream::new(5, 0), 0), Value::Int(1));
    }

    #[test]
    fn the_record_repeats_a_faithful_version_and_refuses_a_ballads() {
        let mut kinds = kinds();
        kinds.push(Kind::new(9, "burned", &[(1, "place")]));
        let schema = Schema::new(kinds).unwrap();
        let mut log = Log::open(MemDir::default()).unwrap();
        let mut lane = Lane::new(0);
        let fire = lane.propose(Proposal::new(9, 0, vec![(1, 40)], vec![], schema.write(9, Value::Nil).unwrap()));
        let seen = witness(&schema, &mut lane, 0, 40, BURNED_IN, Value::Int(120), fire).unwrap();
        let village = tell(&schema, &mut lane, 0, 40, 77, BURNED_IN, Value::Int(120), seen).unwrap();
        let sung = tell(&schema, &mut lane, 0, 40, 78, BURNED_IN, Value::Int(112), village).unwrap();
        let given = commit(&mut log, vec![lane]).unwrap().remove(0).1;
        let (mut village, mut sung) = (village, sung);
        village.settle(&given);
        sung.settle(&given);
        let p = trace(&log, &schema, &TALE, &BTreeSet::new(), sung.seq().unwrap()).unwrap();
        assert_eq!((p.root, p.chain[0].1), (Root::Fact(given[0]), Step::Distortion));
        let mut lane = Lane::new(0);
        assert!(record(&log, &schema, &mut lane, 1, 40, BURNED_IN, Value::Int(120), village.seq().unwrap()).is_ok());
        assert_eq!(record(&log, &schema, &mut lane, 1, 40, BURNED_IN, Value::Int(112), sung.seq().unwrap()), Err(ModelError::Distorted(sung.seq().unwrap())));
        assert_eq!(lane.proposals.len(), 1);
    }

    /// Rewrite after a deliberate change of rules with `ANNAL_BLESS=1 cargo test -p annal-std-faith-tales`.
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
