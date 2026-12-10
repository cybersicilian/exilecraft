//! Fact and claim. The record holds what happened; a **claim** is what somebody says or believes about a subject,
//! and it is an event like any other: a row with the subject and, when somebody holds it, the holder. A claim with
//! no holder is the record's own statement. A holder's claim never changes what the record says, so a rumour, a
//! ballad's error or a lie is in the world without ever becoming true.
//!
//! A claim's body is `[property, value, rank]`. Ranks are Wikidata's: **preferred**, **normal**, **deprecated**.
//! For one holder, property and value, the latest statement sets that value's rank, so a holder takes a value
//! back by stating it again as deprecated. What a holder believes of a property is their best-ranked value that is
//! not deprecated, the later one where ranks tie.
//!
//! Questions take "as of" (only rows below that sequence number count) and "believed by" (a holder, or the
//! record), and have three answers: yes, no, and unknown when the one asked holds no view at all.

use crate::index::Index;
use crate::schema::{Read, Schema, SchemaError};
use annal_det::Value;
use annal_store::dir::{Dir, StoreError};
use annal_store::{Log, Row};

#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub enum Rank {
    Deprecated,
    Normal,
    Preferred,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Answer {
    Yes,
    No,
    /// The one asked has said nothing that still stands.
    Unknown,
}

/// Which rows are claims in this pack: their kind, and the roles of the subject and of the holder.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct ClaimKind {
    pub kind: u32,
    pub subject: u32,
    pub holder: u32,
}

#[derive(Clone, Debug, PartialEq)]
pub struct Claim {
    pub seq: u64,
    /// `None` for the record's own statement.
    pub holder: Option<u64>,
    pub subject: u64,
    pub property: u32,
    pub value: Value,
    pub rank: Rank,
}

#[derive(Debug, Clone, PartialEq)]
pub enum ModelError {
    Store(StoreError),
    Schema(SchemaError),
    /// A claim row whose roles or body are not a claim's.
    NotAClaim(u64),
    /// A claim that names no parent: nothing it came from, so it cannot be shown.
    Unsourced(u64),
    /// A record claim that would rest on this claim, whose chain holds a distortion or says something else.
    Distorted(u64),
}

impl From<StoreError> for ModelError {
    fn from(e: StoreError) -> ModelError {
        ModelError::Store(e)
    }
}

impl From<SchemaError> for ModelError {
    fn from(e: SchemaError) -> ModelError {
        ModelError::Schema(e)
    }
}

impl ClaimKind {
    /// The payload body of a claim.
    pub fn body(property: u32, value: Value, rank: Rank) -> Value {
        Value::List(vec![Value::Int(i64::from(property)), value, Value::Int(rank as i64)])
    }

    /// The roles of a claim row, in the order a row wants them.
    pub fn roles(&self, subject: u64, holder: Option<u64>) -> Vec<(u32, u64)> {
        let mut roles = vec![(self.subject, subject)];
        roles.extend(holder.map(|h| (self.holder, h)));
        roles.sort();
        roles
    }

    fn claim(&self, schema: &Schema, row: &Row) -> Result<Option<Claim>, ModelError> {
        let Read::Event { body, .. } = schema.read(row)? else { return Ok(None) };
        let role = |role: u32| row.roles.iter().find(|(r, _)| *r == role).map(|(_, entity)| *entity);
        let (Some(subject), Value::List(fields)) = (role(self.subject), body) else { return Err(ModelError::NotAClaim(row.seq)) };
        let [Value::Int(property), value, Value::Int(rank)] = fields.as_slice() else { return Err(ModelError::NotAClaim(row.seq)) };
        let rank = match rank {
            0 => Rank::Deprecated,
            1 => Rank::Normal,
            2 => Rank::Preferred,
            _ => return Err(ModelError::NotAClaim(row.seq)),
        };
        let property = u32::try_from(*property).map_err(|_| ModelError::NotAClaim(row.seq))?;
        Ok(Some(Claim { seq: row.seq, holder: role(self.holder), subject, property, value: value.clone(), rank }))
    }

    /// The claims among `rows`, in their order; rows of other kinds are passed over.
    pub fn among(&self, schema: &Schema, rows: &[Row]) -> Result<Vec<Claim>, ModelError> {
        let mut claims = Vec::new();
        for row in rows.iter().filter(|row| row.kind == self.kind) {
            claims.extend(self.claim(schema, row)?);
        }
        Ok(claims)
    }

    /// Every claim about `subject` made before `as_of`, oldest first. Claims whose detail was culled are gone.
    pub fn about<D: Dir>(&self, log: &Log<D>, index: &Index, schema: &Schema, subject: u64, as_of: u64) -> Result<Vec<Claim>, ModelError> {
        let seqs: Vec<u64> = index.of_entity(log.dir(), subject, as_of)?.into_iter().filter(|(_, role)| *role == self.subject).map(|(seq, _)| seq).collect();
        self.among(schema, &log.rows_at(&seqs)?)
    }
}

/// What `holder` (the record, for `None`) holds of `property` among `claims`: each value at the rank its latest
/// statement gave it, deprecated ones left out, best first.
pub fn held<'a>(claims: &'a [Claim], holder: Option<u64>, property: u32) -> Vec<&'a Claim> {
    let mut latest: Vec<&Claim> = Vec::new();
    for claim in claims.iter().filter(|c| c.holder == holder && c.property == property) {
        match latest.iter_mut().find(|kept| kept.value == claim.value) {
            Some(kept) if kept.seq < claim.seq => *kept = claim,
            Some(_) => {}
            None => latest.push(claim),
        }
    }
    latest.retain(|c| c.rank != Rank::Deprecated);
    latest.sort_by(|a, b| (b.rank, b.seq).cmp(&(a.rank, a.seq)));
    latest
}

/// The value `holder` believes `property` to have, if any.
pub fn believed(claims: &[Claim], holder: Option<u64>, property: u32) -> Option<&Value> {
    held(claims, holder, property).first().map(|c| &c.value)
}

/// Whether `holder` (the record, for `None`) holds that `property` is `value`.
pub fn ask(claims: &[Claim], holder: Option<u64>, property: u32, value: &Value) -> Answer {
    match believed(claims, holder, property) {
        None => Answer::Unknown,
        Some(best) if best == value => Answer::Yes,
        Some(_) => Answer::No,
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::schema::Kind;
    use annal_det::Stream;
    use annal_store::dir::MemDir;

    const CK: ClaimKind = ClaimKind { kind: 7, subject: 1, holder: 2 };
    const FOUNDED: u32 = 1;
    const FOUNDER: u32 = 2;
    const TOWN: u64 = 500;
    const SINGER: u64 = 7;
    const MONK: u64 = 8;

    struct World {
        log: Log<MemDir>,
        index: Index,
        schema: Schema,
    }

    impl World {
        fn new() -> World {
            let schema = Schema::new(vec![Kind::new(CK.kind, "claim", &[(CK.subject, "subject"), (CK.holder, "holder")]), Kind::new(3, "visit", &[(1, "place"), (2, "visitor")])]).unwrap();
            World { log: Log::open(MemDir::default()).unwrap(), index: Index::EMPTY, schema }
        }

        fn say(&mut self, holder: Option<u64>, subject: u64, property: u32, value: i64, rank: Rank) -> u64 {
            let roles = CK.roles(subject, holder);
            self.schema.admit(CK.kind, &roles).unwrap();
            let payload = self.schema.write(CK.kind, ClaimKind::body(property, Value::Int(value), rank)).unwrap();
            let seq = self.log.append(CK.kind, 0, 0, roles, vec![], payload).unwrap();
            let rows = self.log.rows().unwrap();
            self.index = self.index.extend(self.log.dir_mut(), &rows[seq as usize..]).unwrap();
            seq
        }

        fn about(&self, subject: u64, as_of: u64) -> Vec<Claim> {
            CK.about(&self.log, &self.index, &self.schema, subject, as_of).unwrap()
        }
    }

    #[test]
    fn a_distortion_is_never_a_fact() {
        let mut w = World::new();
        w.say(None, TOWN, FOUNDED, 100, Rank::Normal);
        let sung = w.say(Some(SINGER), TOWN, FOUNDED, 90, Rank::Normal);
        w.say(Some(SINGER), 501, FOUNDED, 12, Rank::Normal);
        let all = w.about(TOWN, u64::MAX);
        assert_eq!(all.len(), 2, "claims about another town are not this town's");
        let (hundred, ninety) = (Value::Int(100), Value::Int(90));
        // The record is not moved by what is sung.
        assert_eq!((ask(&all, None, FOUNDED, &hundred), ask(&all, None, FOUNDED, &ninety)), (Answer::Yes, Answer::No));
        // The singer believes the ballad; the monk has heard nothing; nobody has said who founded it.
        assert_eq!((ask(&all, Some(SINGER), FOUNDED, &ninety), ask(&all, Some(SINGER), FOUNDED, &hundred)), (Answer::Yes, Answer::No));
        assert_eq!(ask(&all, Some(MONK), FOUNDED, &hundred), Answer::Unknown);
        assert_eq!(ask(&all, None, FOUNDER, &Value::Int(1)), Answer::Unknown);
        // As of before the ballad, the singer had no view.
        assert_eq!(ask(&w.about(TOWN, sung), Some(SINGER), FOUNDED, &ninety), Answer::Unknown);
    }

    #[test]
    fn ranks_decide_and_a_value_is_taken_back_by_deprecating_it() {
        let mut w = World::new();
        w.say(Some(MONK), TOWN, FOUNDED, 90, Rank::Normal);
        let corrected = w.say(Some(MONK), TOWN, FOUNDED, 100, Rank::Preferred);
        w.say(Some(MONK), TOWN, FOUNDED, 95, Rank::Normal);
        let all = w.about(TOWN, u64::MAX);
        assert_eq!(believed(&all, Some(MONK), FOUNDED), Some(&Value::Int(100)), "preferred beats a later normal");
        assert_eq!(held(&all, Some(MONK), FOUNDED).iter().map(|c| &c.value).collect::<Vec<_>>(), vec![&Value::Int(100), &Value::Int(95), &Value::Int(90)]);
        assert_eq!(believed(&w.about(TOWN, corrected), Some(MONK), FOUNDED), Some(&Value::Int(90)), "as of before the correction");
        // He takes the preferred value back: the best of what still stands is the later normal one.
        let taken_back = w.say(Some(MONK), TOWN, FOUNDED, 100, Rank::Deprecated);
        let all = w.about(TOWN, u64::MAX);
        assert_eq!(believed(&all, Some(MONK), FOUNDED), Some(&Value::Int(95)));
        assert_eq!(believed(&w.about(TOWN, taken_back), Some(MONK), FOUNDED), Some(&Value::Int(100)));
        // Everything deprecated: no view left.
        w.say(Some(MONK), TOWN, FOUNDED, 95, Rank::Deprecated);
        w.say(Some(MONK), TOWN, FOUNDED, 90, Rank::Deprecated);
        assert_eq!(ask(&w.about(TOWN, u64::MAX), Some(MONK), FOUNDED, &Value::Int(90)), Answer::Unknown);
    }

    #[test]
    fn other_events_about_a_subject_are_not_claims_and_a_bad_claim_is_named() {
        let mut w = World::new();
        w.say(None, TOWN, FOUNDED, 100, Rank::Normal);
        // A visit names the town in the same role number; it is another kind, so it is passed over.
        let payload = w.schema.write(3, Value::Nil).unwrap();
        w.log.append(3, 0, 0, vec![(1, TOWN), (2, SINGER)], vec![], payload).unwrap();
        // A claim row with a body that is not a claim's.
        let payload = w.schema.write(CK.kind, Value::Text("founded long ago".into())).unwrap();
        let bad = w.log.append(CK.kind, 0, 0, vec![(CK.subject, TOWN)], vec![], payload).unwrap();
        let rows = w.log.rows().unwrap();
        w.index = w.index.extend(w.log.dir_mut(), &rows[1..]).unwrap();
        assert_eq!(w.about(TOWN, bad).len(), 1);
        assert_eq!(CK.about(&w.log, &w.index, &w.schema, TOWN, u64::MAX), Err(ModelError::NotAClaim(bad)));
    }

    /// 200 seeded worlds of statements by several holders: what each believes is what a plain replay of their
    /// statements, one at a time, says they believe, at every point in the log.
    #[test]
    fn belief_is_the_replay_of_what_was_said() {
        for case in 0..200u64 {
            let s = Stream::new(0xC1A1, case);
            let mut w = World::new();
            let mut said: Vec<(Option<u64>, u32, i64, Rank)> = Vec::new();
            for i in 0..1 + s.below(0, 25) {
                let holder = [None, Some(SINGER), Some(MONK)][s.below(100 + i, 3) as usize];
                let (property, value) = (1 + s.below(200 + i, 2) as u32, s.below(300 + i, 3) as i64);
                let rank = [Rank::Deprecated, Rank::Normal, Rank::Preferred][s.below(400 + i, 3) as usize];
                w.say(holder, TOWN, property, value, rank);
                said.push((holder, property, value, rank));
            }
            for as_of in 0..=said.len() {
                let claims = w.about(TOWN, as_of as u64);
                for holder in [None, Some(SINGER), Some(MONK)] {
                    for property in 1..=2u32 {
                        // Replay: a table of value -> (rank, when), overwritten by each statement in turn.
                        let mut table: std::collections::BTreeMap<i64, (Rank, usize)> = Default::default();
                        for (at, (h, p, v, r)) in said[..as_of].iter().enumerate() {
                            if *h == holder && *p == property {
                                table.insert(*v, (*r, at));
                            }
                        }
                        let want = table.iter().filter(|(_, (r, _))| *r != Rank::Deprecated).max_by_key(|(_, (r, at))| (*r, *at)).map(|(v, _)| Value::Int(*v));
                        assert_eq!(believed(&claims, holder, property), want.as_ref(), "case {case} as of {as_of}, {holder:?}, property {property}");
                    }
                }
            }
        }
    }
}
