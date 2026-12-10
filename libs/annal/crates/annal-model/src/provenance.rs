//! Provenance: where a claim came from (axiom A8). A claim names its **parent** as its first cause: a world fact (any
//! event that is not a claim), an authored anchor, or another claim it was heard from. Following parents always ends,
//! since references point backward, and it ends in a fact or an anchor; a claim with no parent has none and is
//! refused as unsourced.
//!
//! Each step of the chain is one of three: a **witness** (the claim was made from the fact itself), a **copy** (heard
//! and kept as it was) and a **distortion** (heard and changed: the property or the value differs from the parent
//! claim's). The record's own claims (no holder) may never rest on a distortion: [`verify_record`] refuses one, and
//! packs call it before they write a record claim. That is the tier-2 law "a distortion is never a fact".

use crate::claims::{Claim, ClaimKind, ModelError};
use crate::schema::Schema;
use annal_store::dir::{Dir, StoreError};
use annal_store::{Log, Row};
use std::collections::BTreeSet;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Step {
    /// Made from the fact or anchor at the chain's root.
    Witness,
    /// Heard from the parent claim and kept as it was.
    Copy,
    /// Heard from the parent claim and changed.
    Distortion,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Root {
    /// A world fact: an event that is not a claim.
    Fact(u64),
    /// An authored anchor: an event of a kind the caller names as anchors.
    Anchor(u64),
}

/// A claim's chain back to its root, the claim itself first.
#[derive(Clone, Debug, PartialEq)]
pub struct Provenance {
    pub chain: Vec<(Claim, Step)>,
    pub root: Root,
}

impl Provenance {
    pub fn distorted(&self) -> bool {
        self.chain.iter().any(|(_, step)| *step == Step::Distortion)
    }

    /// The sequence numbers from the claim back to the root, the root last.
    pub fn seqs(&self) -> Vec<u64> {
        let root = match self.root {
            Root::Fact(seq) | Root::Anchor(seq) => seq,
        };
        self.chain.iter().map(|(c, _)| c.seq).chain([root]).collect()
    }
}

fn row<D: Dir>(log: &Log<D>, seq: u64) -> Result<Row, ModelError> {
    let mut found = None;
    log.rows_in(seq, seq + 1, |rows| found = rows.first().cloned())?;
    found.ok_or(ModelError::Store(StoreError::Row("no such event")))
}

/// The chain from the claim at `seq` back to its root. `anchors` are the kinds that are authored anchors.
pub fn trace<D: Dir>(log: &Log<D>, schema: &Schema, ck: &ClaimKind, anchors: &BTreeSet<u32>, seq: u64) -> Result<Provenance, ModelError> {
    let mut chain: Vec<(Claim, Step)> = Vec::new();
    let mut at = row(log, seq)?;
    loop {
        let Some(claim) = ck.among(schema, std::slice::from_ref(&at))?.pop() else { return Err(ModelError::NotAClaim(at.seq)) };
        let Some(&parent) = at.causes.first() else { return Err(ModelError::Unsourced(at.seq)) };
        let up = row(log, parent)?;
        if up.kind != ck.kind {
            chain.push((claim, Step::Witness));
            let root = if anchors.contains(&up.kind) { Root::Anchor(parent) } else { Root::Fact(parent) };
            return Ok(Provenance { chain, root });
        }
        let heard = ck.among(schema, std::slice::from_ref(&up))?.pop().ok_or(ModelError::NotAClaim(parent))?;
        let step = if (heard.property, &heard.value) == (claim.property, &claim.value) { Step::Copy } else { Step::Distortion };
        chain.push((claim, step));
        at = up;
    }
}

/// Whether a record claim (no holder) heard from `parent` may be written: its chain must hold no distortion. A claim
/// made straight from a fact passes. Returns the parent's provenance when the parent is a claim.
pub fn verify_record<D: Dir>(log: &Log<D>, schema: &Schema, ck: &ClaimKind, anchors: &BTreeSet<u32>, parent: u64, property: u32, value: &annal_det::Value) -> Result<(), ModelError> {
    let up = row(log, parent)?;
    if up.kind != ck.kind {
        return Ok(());
    }
    let heard = trace(log, schema, ck, anchors, parent)?;
    let first = &heard.chain[0].0;
    if heard.distorted() || first.property != property || &first.value != value {
        return Err(ModelError::Distorted(parent));
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::claims::Rank;
    use crate::schema::Kind;
    use annal_det::Value;
    use annal_store::dir::MemDir;

    const CK: ClaimKind = ClaimKind { kind: 7, subject: 1, holder: 2 };
    const BURNED: u32 = 3;
    const CHARTER: u32 = 4;
    const TOWN: u64 = 500;

    fn world() -> (Log<MemDir>, Schema) {
        let schema = Schema::new(vec![
            Kind::new(CK.kind, "claim", &[(1, "subject"), (2, "holder")]),
            Kind::new(BURNED, "burned", &[(1, "place")]),
            Kind::new(CHARTER, "charter", &[(1, "place")]),
        ])
        .unwrap();
        (Log::open(MemDir::default()).unwrap(), schema)
    }

    fn say(log: &mut Log<MemDir>, schema: &Schema, holder: Option<u64>, value: i64, parent: Option<u64>) -> u64 {
        let payload = schema.write(CK.kind, ClaimKind::body(1, Value::Int(value), Rank::Normal)).unwrap();
        log.append(CK.kind, 0, 0, CK.roles(TOWN, holder), parent.into_iter().collect(), payload).unwrap()
    }

    #[test]
    fn a_ballad_traces_through_its_distortion_to_the_fire() {
        let (mut log, schema) = world();
        let fire = log.append(BURNED, 10, 0, vec![(1, TOWN)], vec![], schema.write(BURNED, Value::Nil).unwrap()).unwrap();
        let record = say(&mut log, &schema, None, 120, Some(fire));
        let village = say(&mut log, &schema, Some(9), 120, Some(record));
        let ballad = say(&mut log, &schema, Some(11), 95, Some(village));
        let p = trace(&log, &schema, &CK, &BTreeSet::new(), ballad).unwrap();
        assert_eq!(p.root, Root::Fact(fire));
        assert_eq!(p.chain.iter().map(|(_, s)| *s).collect::<Vec<_>>(), vec![Step::Distortion, Step::Copy, Step::Witness]);
        assert_eq!(p.seqs(), vec![ballad, village, record, fire]);
        assert!(p.distorted() && !trace(&log, &schema, &CK, &BTreeSet::new(), village).unwrap().distorted());
        // The record may repeat the village's faithful copy, never the ballad's version.
        let anchors = BTreeSet::new();
        assert_eq!(verify_record(&log, &schema, &CK, &anchors, village, 1, &Value::Int(120)), Ok(()));
        assert_eq!(verify_record(&log, &schema, &CK, &anchors, ballad, 1, &Value::Int(95)), Err(ModelError::Distorted(ballad)));
        assert_eq!(verify_record(&log, &schema, &CK, &anchors, village, 1, &Value::Int(95)), Err(ModelError::Distorted(village)));
        assert_eq!(verify_record(&log, &schema, &CK, &anchors, fire, 1, &Value::Int(120)), Ok(()));
    }

    #[test]
    fn anchors_end_a_chain_and_an_unsourced_claim_is_refused() {
        let (mut log, schema) = world();
        let charter = log.append(CHARTER, 0, 0, vec![(1, TOWN)], vec![], schema.write(CHARTER, Value::Nil).unwrap()).unwrap();
        let held = say(&mut log, &schema, Some(3), 1, Some(charter));
        let anchors = BTreeSet::from([CHARTER]);
        assert_eq!(trace(&log, &schema, &CK, &anchors, held).unwrap().root, Root::Anchor(charter));
        let bare = say(&mut log, &schema, Some(3), 2, None);
        assert_eq!(trace(&log, &schema, &CK, &anchors, bare), Err(ModelError::Unsourced(bare)));
        assert_eq!(trace(&log, &schema, &CK, &anchors, charter), Err(ModelError::NotAClaim(charter)));
    }
}
