//! Demography, a tier-4 standard pack with no setting: a place's people as a cohort (a count) and the few among
//! them who matter as figures. A cohort is settled, counted each year with its births and deaths, and gives up
//! figures when something needs one (a prophet, a singer, a chronicler); a figure dies, or is culled back into the
//! count when nothing refers to them. The pool's totals follow tier 3's level-of-detail rule (`annal_sim::lod`).
//!
//! Three things keep detail cheap (#3214, paper A11). A figure's **relations** (kin, friends, rivals) are never
//! stored: [`relations`] draws them from the seed when something asks, the same every time and from both ends. A
//! figure promoted late gets an **alibi** ([`alibi`]): where they were at each event of their lifetime that the
//! record holds, never somewhere the record says nobody was. And past the fine window a cohort is **demoted**
//! ([`People::demote`]): its unreferenced figures fold into the count, one digest row standing for them with the
//! counts by calling.
#![forbid(unsafe_code)]

use annal_det::{Stream, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::lod::Pool;
use annal_sim::proposal::{Cause, Lane, Proposal};
use std::collections::BTreeMap;

pub const SETTLED: u32 = 1000;
pub const CENSUS: u32 = 1001;
pub const PROMOTED: u32 = 1002;
pub const DIED: u32 = 1003;
pub const CULLED_BACK: u32 = 1004;
pub const MIGRATED: u32 = 1005;
pub const EPIDEMIC: u32 = 1006;
pub const RELATED: u32 = 1007;
pub const BACKSTORY: u32 = 1008;
pub const DEMOTED: u32 = 1009;

pub const PLACE: u32 = 1;
pub const COHORT: u32 = 2;
pub const FIGURE: u32 = 3;
/// The cohort people leave, in a migration.
pub const FROM: u32 = 4;
/// The other end of a relation.
pub const OTHER: u32 = 5;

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
        Kind::new(RELATED, "demography.related", &[(FIGURE, "figure"), (OTHER, "other")]),
        Kind::new(BACKSTORY, "demography.backstory", &[(FIGURE, "figure"), (PLACE, "place")]),
        Kind::new(DEMOTED, "demography.demoted", &[(COHORT, "cohort")]),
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
    /// Each living figure's calling, for the counts a demotion keeps.
    callings: BTreeMap<u64, u64>,
    /// The first figure id of the cohort: slot 0 of its relations.
    first_figure: u64,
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
        Ok(People { cohort, pool: Pool::new(count), last, made: Vec::new(), callings: BTreeMap::new(), first_figure: figures, next_figure: figures })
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
        self.callings.insert(figure, calling);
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
        self.callings.remove(&figure);
        Ok(true)
    }

    /// Culls a figure back into the count unless `referenced` says something refers to them.
    pub fn cull(&mut self, schema: &Schema, lane: &mut Lane, time: u32, figure: u64, referenced: impl Fn(u64) -> bool) -> Result<bool, SchemaError> {
        let Some(made) = self.made_by(figure) else { return Ok(false) };
        if !self.pool.cull(figure, referenced) {
            return Ok(false);
        }
        lane.propose(Proposal::new(CULLED_BACK, time, vec![(COHORT, self.cohort), (FIGURE, figure)], vec![made], schema.write(CULLED_BACK, Value::Nil)?));
        self.callings.remove(&figure);
        Ok(true)
    }

    /// Demotes the whole cohort (past the fine window): every figure `referenced` does not vouch for folds into the
    /// count, and one digest row stands for them all: the count after, how many folded, and how many of each
    /// calling, its causes the events that made them. Returns the figures folded and the row, or `None` when there
    /// was nobody to fold (no row is written then).
    pub fn demote(&mut self, schema: &Schema, lane: &mut Lane, time: u32, referenced: impl Fn(u64) -> bool) -> Result<Option<(Vec<u64>, Cause)>, SchemaError> {
        let folded = self.pool.demote(referenced);
        if folded.is_empty() {
            return Ok(None);
        }
        let mut by_calling: BTreeMap<u64, u64> = BTreeMap::new();
        let mut causes = Vec::with_capacity(folded.len());
        for f in &folded {
            *by_calling.entry(self.callings.remove(f).unwrap_or(0)).or_default() += 1;
            causes.extend(self.made_by(*f));
        }
        self.made.retain(|(f, _)| !folded.contains(f));
        let callings = Value::List(by_calling.into_iter().map(|(c, n)| Value::List(vec![int(c), int(n)])).collect());
        let payload = schema.write(DEMOTED, Value::List(vec![int(self.pool.count), int(folded.len() as u64), callings]))?;
        let row = lane.propose(Proposal::new(DEMOTED, time, vec![(COHORT, self.cohort)], causes, payload));
        Ok(Some((folded, row)))
    }

    /// A figure's relations, drawn from the seed (`s`, the cohort's own stream): see [`relations`].
    pub fn relations(&self, s: Stream, figure: u64) -> Vec<Relation> {
        relations(s, self.first_figure, figure)
    }

    /// Records one of a figure's relations as an event, when something has come to rest on it: its cause the
    /// figure's promotion. `None` for someone who is not a figure here or a relation [`relations`] does not give.
    pub fn relate(&self, schema: &Schema, lane: &mut Lane, time: u32, s: Stream, figure: u64, other: u64) -> Result<Option<Cause>, SchemaError> {
        let (Some(made), Some(rel)) = (self.made_by(figure), self.relations(s, figure).into_iter().find(|r| r.other == other)) else { return Ok(None) };
        let payload = schema.write(RELATED, Value::List(vec![int(rel.tie as u64)]))?;
        Ok(Some(lane.propose(Proposal::new(RELATED, time, vec![(FIGURE, figure), (OTHER, other)], vec![made], payload))))
    }

    /// Writes a figure's alibi (from [`alibi`]) as backstory rows, each caused by the figure's promotion and the
    /// event it answers for. Returns the rows; nothing for someone who is not a figure here.
    pub fn backstory(&self, schema: &Schema, lane: &mut Lane, time: u32, figure: u64, pasts: &[Past]) -> Result<Vec<Cause>, SchemaError> {
        let Some(made) = self.made_by(figure) else { return Ok(Vec::new()) };
        let mut rows = Vec::with_capacity(pasts.len());
        for p in pasts {
            let payload = schema.write(BACKSTORY, Value::List(vec![int(u64::from(p.year)), int(u64::from(p.present))]))?;
            rows.push(lane.propose(Proposal::new(BACKSTORY, time, vec![(FIGURE, figure), (PLACE, p.at)], vec![made, p.event], payload)));
        }
        Ok(rows)
    }

    /// After the lane is written: local causes become sequence numbers.
    pub fn settle_causes(&mut self, given: &[u64]) {
        self.last.settle(given);
        self.made.iter_mut().for_each(|(_, c)| c.settle(given));
    }
}

/// How two people of one cohort stand to each other. Kin ties have two ends: the elder of a pair (the lower
/// slot) is the parent or the elder sibling.
#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub enum Tie {
    Parent = 1,
    Child = 2,
    Sibling = 3,
    Friend = 4,
    Rival = 5,
}

impl Tie {
    /// The same tie seen from the other end.
    pub fn back(self) -> Tie {
        match self {
            Tie::Parent => Tie::Child,
            Tie::Child => Tie::Parent,
            other => other,
        }
    }
}

/// One relation of a figure: `other` is `tie` to them (their parent, their rival). `other` is a figure id of the
/// same cohort, whether or not anyone has been promoted to it yet: when someone is, they are this person.
#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub struct Relation {
    pub tie: Tie,
    pub other: u64,
}

/// How far, in figure ids, a relation reaches within a cohort.
pub const REACH: u64 = 16;
/// The most parents a person has.
pub const PARENTS: usize = 2;

/// What the pair of slots `a < b` are to each other, as `a` is to `b`: a pure function of the seed and the pair.
fn pair(s: Stream, a: u64, b: u64) -> Option<Tie> {
    match s.child(a).below(b, 48) {
        0..=2 => Some(Tie::Parent),
        3..=6 => Some(Tie::Sibling),
        7..=12 => Some(Tie::Friend),
        13..=16 => Some(Tie::Rival),
        _ => None,
    }
}

/// The slots that are parents of slot `x`: the nearest elder slots the pair draw makes a parent, two at most.
fn parents(s: Stream, x: u64) -> Vec<u64> {
    (x.saturating_sub(REACH)..x).rev().filter(|&p| pair(s, p, x) == Some(Tie::Parent)).take(PARENTS).collect()
}

/// The relations of `figure`, a figure id of the cohort whose ids start at `first`: kin, friends and rivals among
/// the ids within [`REACH`] of it. Nothing is stored: the answer is drawn from `s` (the cohort's stream of the
/// world's seed), so it is the same whenever it is asked, and each relation is seen from the other end by the
/// other's own answer (if `b` is `a`'s parent, `a` is `b`'s child). A person has at most [`PARENTS`] parents.
pub fn relations(s: Stream, first: u64, figure: u64) -> Vec<Relation> {
    let Some(x) = figure.checked_sub(first) else { return Vec::new() };
    let mut out = Vec::new();
    let mine = parents(s, x);
    for o in x.saturating_sub(REACH)..x {
        let tie = match pair(s, o, x) {
            Some(Tie::Parent) if mine.contains(&o) => Tie::Parent,
            // A third parent by the draw is no relation at all.
            Some(Tie::Parent) | None => continue,
            Some(t) => t,
        };
        out.push(Relation { tie, other: first + o });
    }
    for o in x + 1..=x + REACH {
        let tie = match pair(s, x, o) {
            Some(Tie::Parent) if parents(s, o).contains(&x) => Tie::Child,
            Some(Tie::Parent) | None => continue,
            Some(t) => t,
        };
        out.push(Relation { tie, other: first + o });
    }
    out
}

/// Where a figure was at one event of the record: at `at` (a place), and whether that is where it happened.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Past {
    pub event: Cause,
    pub year: u32,
    pub at: u64,
    pub present: bool,
}

/// The youngest and oldest a figure is when promoted.
pub const AGE: (u32, u32) = (16, 56);

/// A figure's age when promoted in `year`, drawn from `s` (the cohort's stream) by the figure.
pub fn age(s: Stream, figure: u64) -> u32 {
    AGE.0 + s.child(1).below(figure, u64::from(AGE.1 - AGE.0) + 1) as u32
}

/// The alibi of a figure promoted in `year` at `home`: for each event of the home's record (`events`: the event and
/// its year) that fell in the figure's lifetime, where they were. Three times in four they were at home and saw it;
/// otherwise they were away at one of the places `elsewhere` gives for that year (places the record says were
/// settled then), and at home after all when it gives none. Events before the figure was born, or not yet past,
/// get no answer: nobody was anywhere before their birth. Drawn from `s` by the figure and the event's year, so the
/// same figure asked again gives the same past.
pub fn alibi(s: Stream, figure: u64, year: u32, home: u64, events: &[(Cause, u32)], elsewhere: impl Fn(u32) -> Vec<u64>) -> Vec<Past> {
    let born = year.saturating_sub(age(s, figure));
    let mine = s.child(2).child(figure);
    events
        .iter()
        .filter(|(_, when)| (born..year).contains(when))
        .map(|&(event, when)| {
            let away = elsewhere(when);
            let w = u64::from(when);
            if away.is_empty() || mine.chance(w, annal_det::Fix::ratio(3, 4).expect("three quarters")) {
                Past { event, year: when, at: home, present: true }
            } else {
                Past { event, year: when, at: away[mine.child(1).below(w, away.len() as u64) as usize], present: false }
            }
        })
        .collect()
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

    /// #3214: relations are the same whenever asked, agree from both ends, stay inside the reach, and give nobody
    /// more than two parents.
    #[test]
    fn relations_are_the_same_whenever_asked_and_agree_from_both_ends() {
        let (mut ties, mut kin) = (0usize, 0usize);
        for case in 0..50u64 {
            let s = Stream::new(0x3214, case);
            let first = 1_000 * (case + 1);
            for figure in first..first + 120 {
                let mine = relations(s, first, figure);
                assert_eq!(mine, relations(s, first, figure), "asked twice");
                assert!(mine.iter().filter(|r| r.tie == Tie::Parent).count() <= PARENTS);
                for r in &mine {
                    assert!(r.other != figure && r.other >= first && r.other.abs_diff(figure) <= REACH);
                    let back = relations(s, first, r.other);
                    assert!(back.contains(&Relation { tie: r.tie.back(), other: figure }), "{figure} has {r:?} but {} has {back:?}", r.other);
                    assert_eq!(mine.iter().filter(|q| q.other == r.other).count(), 1, "one tie a pair");
                    assert!(match r.tie {
                        Tie::Parent => r.other < figure,
                        Tie::Child => r.other > figure,
                        _ => true,
                    }, "a parent is the elder");
                    kin += usize::from(matches!(r.tie, Tie::Parent | Tie::Child | Tie::Sibling));
                }
                ties += mine.len();
            }
            assert!(relations(s, first, first - 1).is_empty(), "not of this cohort");
        }
        assert!(ties > 20_000 && kin > 5_000, "{ties} ties, {kin} of kin");
    }

    /// #3214: an alibi never puts a figure anywhere before their birth, nor away at a place the record does not
    /// hold for that year; it is the same asked twice; and its rows cite the promotion and the event.
    #[test]
    fn an_alibi_is_consistent_with_the_record() {
        let schema = Schema::new(kinds()).unwrap();
        let (mut present, mut away) = (0, 0);
        for case in 0..200u64 {
            let s = Stream::new(0xA11B, case);
            let mut lane = Lane::new(0);
            let mut people = People::settle(&schema, &mut lane, 0, 7, 70, 500, 30, vec![]).unwrap();
            let events: Vec<(Cause, u32)> = (0..40u32).map(|i| (Cause::Seq(u64::from(i)), 3 * i + s.below(u64::from(i), 3) as u32)).collect();
            // Place 100 + n is settled from year 20 n.
            let elsewhere = |year: u32| (0..5u64).filter(|n| u64::from(year) >= 20 * n && *n != 4).map(|n| 100 + n).collect::<Vec<_>>();
            let year = 60 + s.below(1_000, 60) as u32;
            let (figure, made) = people.promote(&schema, &mut lane, year, 2, vec![]).unwrap().unwrap();
            let pasts = alibi(s, figure, year, 7, &events, elsewhere);
            assert_eq!(pasts, alibi(s, figure, year, 7, &events, elsewhere), "asked twice");
            let born = year - age(s, figure);
            assert!((AGE.0..=AGE.1).contains(&age(s, figure)));
            assert_eq!(pasts.len(), events.iter().filter(|(_, w)| (born..year).contains(w)).count(), "every event of the lifetime, and no other");
            for p in &pasts {
                assert!(p.year >= born && p.year < year);
                assert_eq!(p.present, p.at == 7);
                assert!(p.present || elsewhere(p.year).contains(&p.at), "away only where the record has a place");
                present += usize::from(p.present);
                away += usize::from(!p.present);
            }
            let rows = people.backstory(&schema, &mut lane, year, figure, &pasts).unwrap();
            assert_eq!(rows.len(), pasts.len());
            for (row, p) in rows.iter().zip(&pasts) {
                let Cause::Local(n) = row else { panic!("proposed here") };
                assert_eq!(lane.proposals[*n].causes, vec![made, p.event]);
                schema.admit(lane.proposals[*n].kind, &lane.proposals[*n].roles).unwrap();
            }
            assert!(people.backstory(&schema, &mut lane, year, 9_999, &pasts).unwrap().is_empty());
        }
        assert!(present > 2 * away && away > 100, "{present} present, {away} away");
    }

    /// #3214: a demotion folds every unreferenced figure into the count, conserves the total, and leaves one digest
    /// row with the counts by calling, caused by the promotions it stands for.
    #[test]
    fn a_demotion_folds_the_cohort_into_one_digest_row() {
        let schema = Schema::new(kinds()).unwrap();
        let mut lane = Lane::new(0);
        let mut people = People::settle(&schema, &mut lane, 0, 7, 70, 500, 30, vec![]).unwrap();
        let mut made = Vec::new();
        for calling in [2, 2, 3, 4, 2, 9] {
            made.push(people.promote(&schema, &mut lane, 1, calling, vec![]).unwrap().unwrap());
        }
        assert!(people.died(&schema, &mut lane, 2, made[1].0).unwrap());
        let keep = made[5].0;
        let before = people.pool.total();
        let (folded, row) = people.demote(&schema, &mut lane, 3, |f| f == keep).unwrap().unwrap();
        assert_eq!(folded, vec![made[0].0, made[2].0, made[3].0, made[4].0]);
        assert_eq!(people.pool.total(), before, "people are conserved");
        assert_eq!(people.pool.figures.iter().copied().collect::<Vec<_>>(), vec![keep], "the referenced figure stays a figure");
        let Cause::Local(n) = row else { panic!("proposed here") };
        let p = &lane.proposals[n];
        assert_eq!((p.kind, p.roles.clone()), (DEMOTED, vec![(COHORT, 70)]));
        assert_eq!(p.causes, vec![made[0].1, made[2].1, made[3].1, made[4].1], "the digest cites what it stands for");
        let pair = |c: u64, n: u64| Value::List(vec![int(c), int(n)]);
        assert_eq!(p.payload, schema.write(DEMOTED, Value::List(vec![int(28), int(4), Value::List(vec![pair(2, 2), pair(3, 1), pair(4, 1)])])).unwrap());
        assert!(people.demote(&schema, &mut lane, 4, |f| f == keep).unwrap().is_none(), "nobody left to fold: no row");
        assert!(!people.died(&schema, &mut lane, 5, folded[0]).unwrap(), "a folded figure is one of the count again");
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
