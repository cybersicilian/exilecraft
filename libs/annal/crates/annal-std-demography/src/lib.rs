//! Demography, a tier-4 standard pack with no setting: a place's people as a cohort (a count) and the few among
//! them who matter as figures. A cohort is settled, counted each year with its births and deaths, and gives up
//! figures when something needs one (a prophet, a singer, a chronicler); a figure dies, or is culled back into the
//! count when nothing refers to them. The pool's totals follow tier 3's level-of-detail rule (`annal_sim::lod`).
#![forbid(unsafe_code)]

use annal_det::{Stream, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::lod::Pool;
use annal_sim::proposal::{Cause, Lane, Proposal};

pub const SETTLED: u32 = 1000;
pub const CENSUS: u32 = 1001;
pub const PROMOTED: u32 = 1002;
pub const DIED: u32 = 1003;
pub const CULLED_BACK: u32 = 1004;
pub const MIGRATED: u32 = 1005;
pub const EPIDEMIC: u32 = 1006;

pub const PLACE: u32 = 1;
pub const COHORT: u32 = 2;
pub const FIGURE: u32 = 3;
/// The cohort people leave, in a migration.
pub const FROM: u32 = 4;

/// The kinds this pack writes, and no others.
pub fn kinds() -> Vec<Kind> {
    vec![
        Kind::new(SETTLED, "demography.settled", &[(PLACE, "place"), (COHORT, "cohort")]),
        Kind::new(CENSUS, "demography.census", &[(COHORT, "cohort")]),
        Kind::new(PROMOTED, "demography.promoted", &[(COHORT, "cohort"), (FIGURE, "figure")]),
        Kind::new(DIED, "demography.died", &[(FIGURE, "figure")]),
        Kind::new(CULLED_BACK, "demography.culled_back", &[(COHORT, "cohort"), (FIGURE, "figure")]),
        Kind::new(MIGRATED, "demography.migrated", &[(COHORT, "cohort"), (FROM, "from")]),
        Kind::new(EPIDEMIC, "demography.epidemic", &[(COHORT, "cohort")]),
    ]
}

/// One place's people.
#[derive(Clone, Debug)]
pub struct People {
    pub cohort: u64,
    pub pool: Pool,
    /// The last census, or the settling: what the next census follows from.
    pub last: Cause,
    /// Each figure and the event that made them.
    pub made: Vec<(u64, Cause)>,
    next_figure: u64,
}

fn int(n: u64) -> Value {
    Value::Int(n as i64)
}

impl People {
    /// Settles `count` people at `place`. Figures get ids from `figures` up, one a promotion.
    pub fn settle(schema: &Schema, lane: &mut Lane, time: u32, place: u64, cohort: u64, figures: u64, count: u64, causes: Vec<Cause>) -> Result<People, SchemaError> {
        let payload = schema.write(SETTLED, Value::List(vec![int(count)]))?;
        let last = lane.propose(Proposal::new(SETTLED, time, vec![(PLACE, place), (COHORT, cohort)], causes, payload));
        Ok(People { cohort, pool: Pool::new(count), last, made: Vec::new(), next_figure: figures })
    }

    /// The year's census: `born` and up to `died` among the count, caused by the last census and by `also`.
    pub fn census(&mut self, schema: &Schema, lane: &mut Lane, time: u32, born: u64, died: u64, also: Vec<Cause>) -> Result<Cause, SchemaError> {
        let died = self.pool.change(born, died);
        let payload = schema.write(CENSUS, Value::List(vec![int(self.pool.count), int(born), int(died)]))?;
        let mut causes = vec![self.last];
        causes.extend(also);
        self.last = lane.propose(Proposal::new(CENSUS, time, vec![(COHORT, self.cohort)], causes, payload));
        Ok(self.last)
    }

    /// Promotes one of the count to a figure with a `calling` (a number the caller gives meaning to). `None` when
    /// nobody is left to promote.
    pub fn promote(&mut self, schema: &Schema, lane: &mut Lane, time: u32, calling: u64, causes: Vec<Cause>) -> Result<Option<(u64, Cause)>, SchemaError> {
        let figure = self.next_figure;
        if !self.pool.promote(figure) {
            return Ok(None);
        }
        self.next_figure += 1;
        let payload = schema.write(PROMOTED, Value::List(vec![int(calling)]))?;
        let mut all = vec![self.last];
        all.extend(causes);
        let made = lane.propose(Proposal::new(PROMOTED, time, vec![(COHORT, self.cohort), (FIGURE, figure)], all, payload));
        self.made.push((figure, made));
        Ok(Some((figure, made)))
    }

    fn made_by(&self, figure: u64) -> Option<Cause> {
        self.made.iter().find(|(f, _)| *f == figure).map(|(_, c)| *c)
    }

    /// A figure's death.
    pub fn died(&mut self, schema: &Schema, lane: &mut Lane, time: u32, figure: u64) -> Result<bool, SchemaError> {
        let Some(made) = self.made_by(figure) else { return Ok(false) };
        if !self.pool.died(figure) {
            return Ok(false);
        }
        lane.propose(Proposal::new(DIED, time, vec![(FIGURE, figure)], vec![made], schema.write(DIED, Value::Nil)?));
        Ok(true)
    }

    /// Culls a figure back into the count unless `referenced` says something refers to them.
    pub fn cull(&mut self, schema: &Schema, lane: &mut Lane, time: u32, figure: u64, referenced: impl Fn(u64) -> bool) -> Result<bool, SchemaError> {
        let Some(made) = self.made_by(figure) else { return Ok(false) };
        if !self.pool.cull(figure, referenced) {
            return Ok(false);
        }
        lane.propose(Proposal::new(CULLED_BACK, time, vec![(COHORT, self.cohort), (FIGURE, figure)], vec![made], schema.write(CULLED_BACK, Value::Nil)?));
        Ok(true)
    }

    /// After the lane is written: local causes become sequence numbers.
    pub fn settle_causes(&mut self, given: &[u64]) {
        self.last.settle(given);
        self.made.iter_mut().for_each(|(_, c)| c.settle(given));
    }
}

/// Up to `count` people leave `from` for `to`; returns how many went. The event is proposed in the lane of the place
/// they arrive at (`lane`), caused by both cohorts' last counts and by `also`.
pub fn migrate(schema: &Schema, lane: &mut Lane, time: u32, from: &mut People, to: &mut People, count: u64, also: Vec<Cause>) -> Result<(u64, Cause), SchemaError> {
    let went = from.pool.change(0, count);
    to.pool.change(went, 0);
    let payload = schema.write(MIGRATED, Value::List(vec![int(went)]))?;
    let mut causes = vec![from.last, to.last];
    causes.extend(also);
    Ok((went, lane.propose(Proposal::new(MIGRATED, time, vec![(COHORT, to.cohort), (FROM, from.cohort)], causes, payload))))
}

/// A sickness takes up to `deaths` of the count, caught from `source` (another place's epidemic) or breaking out
/// here (`None`). Returns the deaths and the event.
pub fn sicken(schema: &Schema, lane: &mut Lane, time: u32, people: &mut People, deaths: u64, source: Option<Cause>) -> Result<(u64, Cause), SchemaError> {
    let died = people.pool.change(0, deaths);
    let payload = schema.write(EPIDEMIC, Value::List(vec![int(died)]))?;
    let causes = source.into_iter().chain([people.last]).collect();
    Ok((died, lane.propose(Proposal::new(EPIDEMIC, time, vec![(COHORT, people.cohort)], causes, payload))))
}

/// A year of births and deaths for `count` people: about one in sixteen born and one in twenty-eight dying, drawn.
/// Hunger, fire and sickness take the rest; the land's yield is what bounds a place.
pub fn natural(count: u64, s: Stream, counter: u64) -> (u64, u64) {
    (s.below(2 * counter, count / 8 + 1), s.below(2 * counter + 1, count / 14 + 1))
}

/// The pack's vectors: forty seeded pools over a century of births, deaths, promotions, culls and sickness, a line
/// each decade. Any implementation of these rules prints the same text.
pub fn vectors() -> String {
    let mut out = String::new();
    for case in 0..40u64 {
        let s = Stream::new(0xDE0, case);
        let mut pool = Pool::new(10 + s.below(0, 200));
        let mut next = 0u64;
        for year in 0..100u64 {
            let (born, died) = natural(pool.count, s.child(1), year);
            let died = pool.change(born, died);
            if s.below(2_000 + year, 6) == 0 && pool.promote(next) {
                next += 1;
            }
            if s.below(3_000 + year, 9) == 0 {
                let f = s.below(4_000 + year, next.max(1));
                pool.cull(f, |f| f % 3 == 0);
            }
            if s.below(5_000 + year, 40) == 0 {
                pool.change(0, pool.count / 4);
            }
            if year % 10 == 9 {
                out.push_str(&format!("{case} {year} {} {:?} {born} {died}\n", pool.count, pool.figures));
            }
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
    use annal_store::{dir::MemDir, Log};

    #[test]
    fn a_figure_is_promoted_counted_and_culled_back_and_the_rows_say_so() {
        let schema = Schema::new(kinds()).unwrap();
        let mut log = Log::open(MemDir::default()).unwrap();
        let mut lane = Lane::new(1);
        let mut people = People::settle(&schema, &mut lane, 0, 7, 70, 1_000, 3, vec![]).unwrap();
        let (sage, _) = people.promote(&schema, &mut lane, 1, 9, vec![]).unwrap().unwrap();
        let (elder, _) = people.promote(&schema, &mut lane, 1, 9, vec![]).unwrap().unwrap();
        assert!(!people.cull(&schema, &mut lane, 2, sage, |f| f == sage).unwrap(), "a referenced figure stays");
        assert!(people.cull(&schema, &mut lane, 2, elder, |_| false).unwrap());
        assert!(people.died(&schema, &mut lane, 3, sage).unwrap());
        people.census(&schema, &mut lane, 4, 2, 0, vec![]).unwrap();
        assert_eq!(people.pool.total(), 4);
        let given = commit(&mut log, vec![lane]).unwrap();
        people.settle_causes(&given[0].1);
        let kinds: Vec<u32> = log.rows().unwrap().iter().map(|r| r.kind).collect();
        assert_eq!(kinds, vec![SETTLED, PROMOTED, PROMOTED, CULLED_BACK, DIED, CENSUS]);
        for row in log.rows().unwrap() {
            schema.admit(row.kind, &row.roles).unwrap();
        }
        assert_eq!(people.last, Cause::Seq(5));
    }

    /// Rewrite after a deliberate change of rules with `ANNAL_BLESS=1 cargo test -p annal-std-demography`.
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
