//! Artifacts, a tier-4 standard pack with no setting: a **site** in a place, its **strata** laid one on another as it
//! is built, destroyed and rebuilt, the **artifacts** made in each, and at last its **ruin**. Each stratum is laid
//! because of something (the founding, or the destruction it was rebuilt after) and closed by something (a
//! destruction, an abandonment), so a dig report ([`dig`]) is a list of handles to events, each traceable with
//! tier 2's `why`.
#![forbid(unsafe_code)]

use annal_det::Value;
use annal_model::{Index, Kind, ModelError, Read, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};
use annal_store::dir::Dir;
use annal_store::Log;

pub const SITE: u32 = 1900;
pub const LAID: u32 = 1901;
pub const CLOSED: u32 = 1902;
pub const MADE: u32 = 1903;
pub const DESTROYED: u32 = 1904;
pub const RUINED: u32 = 1905;

pub const R_SITE: u32 = 1;
pub const R_PLACE: u32 = 2;
pub const R_STRATUM: u32 = 3;
pub const R_ARTIFACT: u32 = 4;
pub const R_BY: u32 = 5;
/// The destruction as a thing people talk about: the subject of its tales.
pub const R_NAMED: u32 = 6;

/// How a stratum closed.
pub const BURNED: i64 = 1;
pub const ABANDONED: i64 = 2;

/// Forms of artifact.
pub const SHRINE: i64 = 1;

pub fn kinds() -> Vec<Kind> {
    vec![
        Kind::new(SITE, "artifacts.site", &[(R_SITE, "site"), (R_PLACE, "place")]),
        Kind::new(LAID, "artifacts.laid", &[(R_SITE, "site"), (R_STRATUM, "stratum")]),
        Kind::new(CLOSED, "artifacts.closed", &[(R_SITE, "site"), (R_STRATUM, "stratum")]),
        Kind::new(MADE, "artifacts.made", &[(R_SITE, "site"), (R_STRATUM, "stratum"), (R_ARTIFACT, "artifact")]),
        Kind::new(DESTROYED, "artifacts.destroyed", &[(R_SITE, "site"), (R_BY, "by"), (R_NAMED, "named")]),
        Kind::new(RUINED, "artifacts.ruined", &[(R_SITE, "site")]),
    ]
}

/// A site as the simulation keeps it.
#[derive(Clone, Debug)]
pub struct Site {
    pub id: u64,
    pub founded: Cause,
    /// The open stratum, and the event that laid it.
    pub open: Option<(u64, Cause)>,
    pub depth: u64,
    pub ruined: bool,
    next_stratum: u64,
}

impl Site {
    /// Founds a site in `place`, with its first stratum. Strata take ids from `strata` up.
    pub fn found(schema: &Schema, lane: &mut Lane, time: u32, id: u64, place: u64, strata: u64, causes: Vec<Cause>) -> Result<Site, SchemaError> {
        let founded = lane.propose(Proposal::new(SITE, time, vec![(R_SITE, id), (R_PLACE, place)], causes, schema.write(SITE, Value::Nil)?));
        let mut site = Site { id, founded, open: None, depth: 0, ruined: false, next_stratum: strata };
        site.lay(schema, lane, time, founded)?;
        Ok(site)
    }

    /// Lays a new stratum because of `because`. Refused (false) while one is open or after the ruin.
    pub fn lay(&mut self, schema: &Schema, lane: &mut Lane, time: u32, because: Cause) -> Result<bool, SchemaError> {
        if self.open.is_some() || self.ruined {
            return Ok(false);
        }
        let stratum = self.next_stratum;
        self.next_stratum += 1;
        let payload = schema.write(LAID, Value::List(vec![Value::Int(self.depth as i64)]))?;
        let laid = lane.propose(Proposal::new(LAID, time, vec![(R_SITE, self.id), (R_STRATUM, stratum)], vec![because], payload));
        self.depth += 1;
        self.open = Some((stratum, laid));
        Ok(true)
    }

    /// Destroys the site's open stratum, by `by`, as the event `named`; the stratum closes burned. Returns the
    /// destruction, or `None` when no stratum is open.
    pub fn destroy(&mut self, schema: &Schema, lane: &mut Lane, time: u32, by: u64, named: u64) -> Result<Option<Cause>, SchemaError> {
        let Some((stratum, laid)) = self.open.take() else { return Ok(None) };
        let payload = schema.write(DESTROYED, Value::List(vec![Value::Int(BURNED)]))?;
        let destroyed = lane.propose(Proposal::new(DESTROYED, time, vec![(R_SITE, self.id), (R_BY, by), (R_NAMED, named)], vec![laid], payload));
        let payload = schema.write(CLOSED, Value::List(vec![Value::Int(BURNED)]))?;
        lane.propose(Proposal::new(CLOSED, time, vec![(R_SITE, self.id), (R_STRATUM, stratum)], vec![laid, destroyed], payload));
        Ok(Some(destroyed))
    }

    /// Abandons the site for good, because of `because`; an open stratum closes abandoned.
    pub fn ruin(&mut self, schema: &Schema, lane: &mut Lane, time: u32, because: Cause) -> Result<Cause, SchemaError> {
        if let Some((stratum, laid)) = self.open.take() {
            let payload = schema.write(CLOSED, Value::List(vec![Value::Int(ABANDONED)]))?;
            lane.propose(Proposal::new(CLOSED, time, vec![(R_SITE, self.id), (R_STRATUM, stratum)], vec![laid, because], payload));
        }
        self.ruined = true;
        Ok(lane.propose(Proposal::new(RUINED, time, vec![(R_SITE, self.id)], vec![because], schema.write(RUINED, Value::Nil)?)))
    }

    /// People come back to a ruin, because of `because`: a new stratum is laid on the old ones.
    pub fn reoccupy(&mut self, schema: &Schema, lane: &mut Lane, time: u32, because: Cause) -> Result<bool, SchemaError> {
        if !self.ruined {
            return Ok(false);
        }
        self.ruined = false;
        self.lay(schema, lane, time, because)
    }

    /// Makes an artifact of `form` in the open stratum, because of `because` as well as the stratum.
    pub fn make(&mut self, schema: &Schema, lane: &mut Lane, time: u32, artifact: u64, form: i64, because: Vec<Cause>) -> Result<Option<Cause>, SchemaError> {
        let Some((stratum, laid)) = self.open else { return Ok(None) };
        let payload = schema.write(MADE, Value::List(vec![Value::Int(form)]))?;
        let mut causes = vec![laid];
        causes.extend(because);
        Ok(Some(lane.propose(Proposal::new(MADE, time, vec![(R_SITE, self.id), (R_STRATUM, stratum), (R_ARTIFACT, artifact)], causes, payload))))
    }

    pub fn settle_causes(&mut self, given: &[u64]) {
        self.founded.settle(given);
        if let Some((_, laid)) = &mut self.open {
            laid.settle(given);
        }
    }
}

/// One stratum in a dig report: handles only.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Stratum {
    pub stratum: u64,
    pub laid: u64,
    pub closed: Option<u64>,
    /// The artifacts made in it: (artifact, the event that made it, its form).
    pub artifacts: Vec<(u64, u64, i64)>,
}

/// A dig report for `site` as of `as_of`: its strata from the bottom up, and whether (and by which event) it lies in
/// ruin.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Dig {
    pub founded: Option<u64>,
    pub strata: Vec<Stratum>,
    pub ruined: Option<u64>,
}

fn form(schema: &Schema, row: &annal_store::Row) -> Result<i64, ModelError> {
    match schema.read(row)? {
        Read::Event { body: Value::List(f), .. } => match f.first() {
            Some(Value::Int(n)) => Ok(*n),
            _ => Err(ModelError::Schema(SchemaError::Malformed)),
        },
        _ => Err(ModelError::Schema(SchemaError::Malformed)),
    }
}

pub fn dig<D: Dir>(log: &Log<D>, index: &Index, schema: &Schema, site: u64, as_of: u64) -> Result<Dig, ModelError> {
    let seqs: Vec<u64> = index.of_entity(log.dir(), site, as_of)?.into_iter().filter(|(_, role)| *role == R_SITE).map(|(seq, _)| seq).collect();
    let mut report = Dig { founded: None, strata: Vec::new(), ruined: None };
    for row in log.rows_at(&seqs)? {
        let role = |r: u32| row.roles.iter().find(|(x, _)| *x == r).map(|(_, e)| *e);
        match row.kind {
            SITE => report.founded = Some(row.seq),
            LAID => {
                // A stratum laid after a ruin is the place lived in again.
                report.ruined = None;
                report.strata.push(Stratum { stratum: role(R_STRATUM).unwrap_or(0), laid: row.seq, closed: None, artifacts: Vec::new() });
            }
            CLOSED => {
                if let Some(s) = report.strata.iter_mut().find(|s| Some(s.stratum) == role(R_STRATUM)) {
                    s.closed = Some(row.seq);
                }
            }
            MADE => {
                let f = form(schema, &row)?;
                if let Some(s) = report.strata.iter_mut().find(|s| Some(s.stratum) == role(R_STRATUM)) {
                    s.artifacts.push((role(R_ARTIFACT).unwrap_or(0), row.seq, f));
                }
            }
            RUINED => report.ruined = Some(row.seq),
            _ => {}
        }
    }
    Ok(report)
}

/// The pack's vectors: twenty seeded sites through two centuries of shrines, fires, rebuilding and ruin, each dug
/// up at the end, one line per stratum.
pub fn vectors() -> String {
    use annal_det::Stream;
    let schema = Schema::new(kinds()).expect("the pack's kinds");
    let mut log = Log::open(annal_store::dir::MemDir::default()).expect("an empty log");
    let mut out = String::new();
    for case in 0..20u64 {
        let s = Stream::new(0xA27, case);
        let mut lane = Lane::new(case);
        let mut site = Site::found(&schema, &mut lane, 0, 100 + case, case, 1_000 * (case + 1), vec![]).expect("known kinds");
        let mut artifact = 50_000 * (case + 1);
        for year in 1..200u32 {
            let y = u64::from(year);
            match s.below(y, 30) {
                0 => {
                    if let Some(fire) = site.destroy(&schema, &mut lane, year, 7, artifact).expect("known kinds") {
                        if s.below(1_000 + y, 4) == 0 {
                            site.ruin(&schema, &mut lane, year, fire).expect("known kinds");
                            break;
                        }
                        site.lay(&schema, &mut lane, year, fire).expect("known kinds");
                    }
                }
                1 | 2 => {
                    artifact += 1;
                    site.make(&schema, &mut lane, year, artifact, SHRINE, vec![]).expect("known kinds");
                }
                _ => {}
            }
        }
        let given = annal_sim::proposal::commit(&mut log, vec![lane]).expect("a lane writes");
        site.settle_causes(&given[0].1);
    }
    let rows = log.rows().expect("rows");
    let index = Index::EMPTY.extend_with(log.dir_mut(), &schema, &rows).expect("an index");
    for case in 0..20u64 {
        let report = dig(&log, &index, &schema, 100 + case, u64::MAX).expect("a dig");
        for st in &report.strata {
            out.push_str(&format!("{case} {} {} {:?} {:?} {:?}\n", st.stratum, st.laid, st.closed, st.artifacts, report.ruined));
        }
    }
    out
}

pub fn vectors_digest() -> annal_det::Hash {
    annal_det::Hash::of(vectors().as_bytes())
}

#[cfg(test)]
mod tests {
    use super::*;
    use annal_sim::proposal::commit;
    use annal_store::dir::MemDir;

    #[test]
    fn a_site_burned_rebuilt_and_abandoned_digs_up_as_three_strata() {
        let schema = Schema::new(kinds()).unwrap();
        let mut log = Log::open(MemDir::default()).unwrap();
        let mut lane = Lane::new(0);
        let mut site = Site::found(&schema, &mut lane, 0, 5, 1, 100, vec![]).unwrap();
        site.make(&schema, &mut lane, 1, 900, SHRINE, vec![]).unwrap().unwrap();
        let fire = site.destroy(&schema, &mut lane, 2, 2, 800).unwrap().unwrap();
        assert!(site.make(&schema, &mut lane, 2, 901, SHRINE, vec![]).unwrap().is_none(), "nothing is made in ashes");
        site.lay(&schema, &mut lane, 3, fire).unwrap();
        let fire2 = site.destroy(&schema, &mut lane, 4, 3, 801).unwrap().unwrap();
        site.lay(&schema, &mut lane, 5, fire2).unwrap();
        site.ruin(&schema, &mut lane, 6, fire2).unwrap();
        assert!(!site.lay(&schema, &mut lane, 7, fire2).unwrap());
        commit(&mut log, vec![lane]).unwrap();
        let rows = log.rows().unwrap();
        let index = Index::EMPTY.extend_with(log.dir_mut(), &schema, &rows).unwrap();
        let report = dig(&log, &index, &schema, 5, u64::MAX).unwrap();
        assert_eq!(report.strata.len(), 3);
        assert!(report.strata.iter().all(|s| s.closed.is_some()) && report.ruined.is_some() && report.founded == Some(0));
        assert_eq!(report.strata[0].artifacts.iter().map(|a| (a.0, a.2)).collect::<Vec<_>>(), vec![(900, SHRINE)]);
        for s in &report.strata {
            let why = annal_model::why(&log, s.closed.unwrap()).unwrap();
            assert_eq!(why.first().map(|r| r.kind), Some(SITE), "every stratum's end traces back to the founding");
        }
    }

    /// Rewrite after a deliberate change of rules with `ANNAL_BLESS=1 cargo test -p annal-std-artifacts`.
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
