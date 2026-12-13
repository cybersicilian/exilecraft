//! Courts: who rules a polity, and how that changes (#3208, intrigue as a mechanic). The bones of the realm rules'
//! plots and succession (`libs/exile-sim/rules` `realm/step/plots.rs`, `succession.rs`) as events, with no setting.
//!
//! A polity's court has one ruler at a time, crowned by an event. A ruler dies in time and an heir is crowned, the
//! death its cause. A ruler who gave the court a **grievance** the record holds (a place lost in war, a loan
//! defaulted on) is plotted against, the grievance the plot's cause; a long reign with no grievance may still draw a
//! plot out of ambition, its cause the crowning. A plot takes a year or more to ripen. Each year it may be found
//! out; ripe, it strikes: on a roll the plotter takes the throne (the strike is the crowning's cause), else the
//! plotter is caught. So asking why someone rules walks from the crowning to the strike, the plot and what the old
//! ruler did.
//!
//! A plot in the making is in the record from the day it is hatched, so the record can explain it later; what a
//! player may see of it before it is exposed or strikes is the host's to withhold (decision 14: plots stay secret).
//!
//! Laws (draft, T4): a court has one ruler at a time and at most one plot; every crowning by coup cites a strike,
//! every strike and exposure its plot, every plot a cause; an exposed plot crowns nobody.

use crate::{LOSER, POLITY};
use annal_det::{Fix, Stream, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};

pub const CROWNED: u32 = 2106;
pub const PLOTTED: u32 = 2107;
pub const EXPOSED: u32 = 2108;
pub const STRUCK: u32 = 2109;
pub const RULER_DIED: u32 = 2110;

pub const RULER: u32 = 6;
pub const PLOTTER: u32 = 7;

/// How a ruler came to rule: the first field of a crowning's body.
pub const BY_FOUNDING: i64 = 1;
pub const BY_DESCENT: i64 = 2;
pub const BY_COUP: i64 = 3;

/// Why a plot was hatched: the first field of its body.
pub const OVER_DEFEAT: i64 = 1;
pub const OVER_DEBT: i64 = 2;
pub const OVER_AMBITION: i64 = 3;

/// How a plot came to light: the first field of an exposure's body.
pub const FOUND_OUT: i64 = 1;
pub const CAUGHT_STRIKING: i64 = 2;

/// A ruler is safe from old age for this many years after the crowning; after, one chance in `DEATH_ODDS` a year.
pub const REIGN_YEARS: u32 = 8;
pub const DEATH_ODDS: i64 = 20;
/// A grievance draws a plot with one chance in this a year.
pub const GRIEVANCE_ODDS: i64 = 4;
/// A reign this long may draw a plot with no grievance: one chance in `AMBITION_ODDS` a year.
pub const AMBITION_YEARS: u32 = 12;
pub const AMBITION_ODDS: i64 = 50;
/// A plot in the making is found out with one chance in this a year.
pub const FIND_ODDS: i64 = 8;
/// A ripe plot succeeds seven times in ten; failing, the plotter is caught.
pub const STRIKE_IN_TEN: i64 = 7;
/// Years from hatching to ripeness: one, and up to this many more.
pub const RIPEN_SPREAD: u64 = 3;

pub fn kinds() -> Vec<Kind> {
    vec![
        Kind::new(CROWNED, "polity.crowned", &[(POLITY, "polity"), (RULER, "ruler"), (LOSER, "from")]),
        Kind::new(PLOTTED, "polity.plotted", &[(POLITY, "polity"), (PLOTTER, "plotter"), (RULER, "ruler")]),
        Kind::new(EXPOSED, "polity.exposed", &[(POLITY, "polity"), (PLOTTER, "plotter"), (RULER, "ruler")]),
        Kind::new(STRUCK, "polity.struck", &[(POLITY, "polity"), (PLOTTER, "plotter"), (RULER, "ruler")]),
        Kind::new(RULER_DIED, "polity.ruler_died", &[(POLITY, "polity"), (RULER, "ruler")]),
    ]
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Plot {
    pub plotter: u64,
    pub motive: i64,
    /// The plot's own event.
    pub hatched: Cause,
    /// The first year it may strike.
    pub ripe: u32,
}

/// What a year did to a court.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Turn {
    Quiet,
    Hatched { plotter: u64 },
    Exposed { plotter: u64 },
    /// The plot struck and its plotter rules.
    Usurped { from: u64, to: u64 },
    /// The ruler died and an heir rules.
    Inherited { from: u64, to: u64 },
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Court {
    pub polity: u64,
    pub ruler: u64,
    /// The ruler's crowning.
    pub crowned: Cause,
    /// The year of it.
    pub since: u32,
    /// What the ruler has done that a plotter would hold against them, and the event that was it.
    pub grievance: Option<(i64, Cause)>,
    pub plot: Option<Plot>,
}

fn odds(n: i64, d: i64) -> Fix {
    Fix::ratio(n, d).expect("small odds")
}

impl Court {
    fn crown(schema: &Schema, lane: &mut Lane, time: u32, polity: u64, ruler: u64, from: Option<u64>, how: i64, causes: Vec<Cause>) -> Result<Cause, SchemaError> {
        let roles = [(POLITY, polity), (RULER, ruler)].into_iter().chain(from.map(|f| (LOSER, f))).collect();
        Ok(lane.propose(Proposal::new(CROWNED, time, roles, causes, schema.write(CROWNED, Value::List(vec![Value::Int(how)]))?)))
    }

    /// A polity's first ruler, crowned for `causes` (its forming).
    pub fn seat(schema: &Schema, lane: &mut Lane, time: u32, year: u32, polity: u64, ruler: u64, causes: Vec<Cause>) -> Result<Court, SchemaError> {
        let crowned = Court::crown(schema, lane, time, polity, ruler, None, BY_FOUNDING, causes)?;
        Ok(Court { polity, ruler, crowned, since: year, grievance: None, plot: None })
    }

    /// The ruler has done something to be held against them: `cause` is the event (a place lost, a default). The
    /// latest grievance is the one a plotter acts on.
    pub fn aggrieve(&mut self, motive: i64, cause: Cause) {
        self.grievance = Some((motive, cause));
    }

    fn part(&self, plotter: u64) -> Vec<(u32, u64)> {
        vec![(POLITY, self.polity), (PLOTTER, plotter), (RULER, self.ruler)]
    }

    fn expose(&mut self, schema: &Schema, lane: &mut Lane, time: u32, plot: Plot, how: i64) -> Result<Turn, SchemaError> {
        lane.propose(Proposal::new(EXPOSED, time, self.part(plot.plotter), vec![plot.hatched], schema.write(EXPOSED, Value::List(vec![Value::Int(how)]))?));
        self.plot = None;
        self.grievance = None;
        Ok(Turn::Exposed { plotter: plot.plotter })
    }

    fn pass(&mut self, schema: &Schema, lane: &mut Lane, time: u32, year: u32, to: u64, how: i64, cause: Cause) -> Result<u64, SchemaError> {
        let from = self.ruler;
        self.crowned = Court::crown(schema, lane, time, self.polity, to, Some(from), how, vec![cause])?;
        self.ruler = to;
        self.since = year;
        self.grievance = None;
        self.plot = None;
        Ok(from)
    }

    /// One year at court. `fresh` gives the entity of someone new (a plotter, an heir) when one is needed; `s` is
    /// the court's own stream, drawn at the year.
    pub fn year(&mut self, schema: &Schema, lane: &mut Lane, time: u32, year: u32, mut fresh: impl FnMut() -> u64, s: Stream) -> Result<Turn, SchemaError> {
        let y = u64::from(year);
        if let Some(plot) = self.plot {
            if s.child(1).chance(y, odds(1, FIND_ODDS)) {
                return self.expose(schema, lane, time, plot, FOUND_OUT);
            }
            if year < plot.ripe {
                return Ok(Turn::Quiet);
            }
            if !s.child(2).chance(y, odds(STRIKE_IN_TEN, 10)) {
                return self.expose(schema, lane, time, plot, CAUGHT_STRIKING);
            }
            let struck = lane.propose(Proposal::new(STRUCK, time, self.part(plot.plotter), vec![plot.hatched], schema.write(STRUCK, Value::List(vec![]))?));
            let from = self.pass(schema, lane, time, year, plot.plotter, BY_COUP, struck)?;
            return Ok(Turn::Usurped { from, to: plot.plotter });
        }
        if year >= self.since + REIGN_YEARS && s.child(3).chance(y, odds(1, DEATH_ODDS)) {
            let died = lane.propose(Proposal::new(RULER_DIED, time, vec![(POLITY, self.polity), (RULER, self.ruler)], vec![self.crowned], schema.write(RULER_DIED, Value::List(vec![]))?));
            let heir = fresh();
            let from = self.pass(schema, lane, time, year, heir, BY_DESCENT, died)?;
            return Ok(Turn::Inherited { from, to: heir });
        }
        let (chance, motive, cause) = match self.grievance {
            Some((motive, cause)) => (odds(1, GRIEVANCE_ODDS), motive, cause),
            None if year >= self.since + AMBITION_YEARS => (odds(1, AMBITION_ODDS), OVER_AMBITION, self.crowned),
            None => return Ok(Turn::Quiet),
        };
        if !s.child(4).chance(y, chance) {
            return Ok(Turn::Quiet);
        }
        let plotter = fresh();
        let hatched = lane.propose(Proposal::new(PLOTTED, time, self.part(plotter), vec![cause], schema.write(PLOTTED, Value::List(vec![Value::Int(motive)]))?));
        self.plot = Some(Plot { plotter, motive, hatched, ripe: year + 1 + s.child(5).below(y, RIPEN_SPREAD + 1) as u32 });
        Ok(Turn::Hatched { plotter })
    }

    /// After the lane is written: local causes become sequence numbers.
    pub fn settle_causes(&mut self, given: &[u64]) {
        self.crowned.settle(given);
        if let Some((_, c)) = self.grievance.as_mut() {
            c.settle(given);
        }
        if let Some(p) = self.plot.as_mut() {
            p.hatched.settle(given);
        }
    }
}

/// The courts' share of the pack's vectors: thirty seeded courts over three centuries, a ruler aggrieved now and
/// then, a line each: the case, crownings by descent and by coup, plots, exposures, and the last ruler.
pub(crate) fn vectors(schema: &Schema, out: &mut String) {
    for case in 0..30u64 {
        let s = Stream::new(0xC0A7, case);
        let mut lane = Lane::new(0);
        let mut next = 1u64;
        let mut court = Court::seat(schema, &mut lane, 0, 0, 1, 0, vec![]).expect("known");
        let (mut heirs, mut coups, mut plots, mut exposed) = (0u32, 0u32, 0u32, 0u32);
        for year in 1..300u32 {
            if s.child(9).below(u64::from(year), 15) == 0 {
                court.aggrieve(if year % 2 == 0 { OVER_DEFEAT } else { OVER_DEBT }, court.crowned);
            }
            let turn = court.year(schema, &mut lane, year, year, || {
                next += 1;
                next - 1
            }, s).expect("known");
            match turn {
                Turn::Inherited { .. } => heirs += 1,
                Turn::Usurped { .. } => coups += 1,
                Turn::Hatched { .. } => plots += 1,
                Turn::Exposed { .. } => exposed += 1,
                Turn::Quiet => {}
            }
        }
        out.push_str(&format!("court {case} {heirs} {coups} {plots} {exposed} {} {}\n", court.ruler, lane.proposals.len()));
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use annal_sim::proposal::commit;
    use annal_store::{dir::MemDir, Log, Row};
    use std::collections::BTreeMap;

    fn role(row: &Row, r: u32) -> Option<u64> {
        row.roles.iter().find(|(x, _)| *x == r).map(|(_, e)| *e)
    }

    fn how(schema: &Schema, row: &Row) -> i64 {
        match schema.read(row).unwrap() {
            annal_model::Read::Event { body: Value::List(f), .. } => match f.first() {
                Some(Value::Int(n)) => *n,
                _ => panic!("a number first"),
            },
            _ => panic!("not culled"),
        }
    }

    /// Two hundred seeded courts over two centuries, written a year at a time: the record alone says who rules;
    /// every coup walks back through its strike and its plot to what the old ruler did; an exposed plot crowns nobody.
    #[test]
    fn the_record_says_who_rules_and_why() {
        let schema = Schema::new(crate::kinds()).unwrap();
        let (mut coups, mut foiled, mut heirs, mut over_defeat) = (0, 0, 0, 0);
        for case in 0..200u64 {
            let s = Stream::new(77, case);
            let mut log = Log::open(MemDir::default()).unwrap();
            let mut next = 100u64;
            let mut lane = Lane::new(0);
            // A stand-in for the ruler's failure: the polity's forming is the event a grievance cites.
            let formed = lane.propose(Proposal::new(crate::FORMED, 0, vec![(POLITY, 1), (crate::PLACE, 9)], vec![], schema.write(crate::FORMED, Value::List(vec![])).unwrap()));
            let mut court = Court::seat(&schema, &mut lane, 0, 0, 1, 50, vec![formed]).unwrap();
            let given = commit(&mut log, vec![lane]).unwrap();
            court.settle_causes(&given[0].1);
            let lost = Cause::Seq(given[0].1[0]);
            for year in 1..200u32 {
                let mut lane = Lane::new(0);
                if s.child(9).below(u64::from(year), 12) == 0 {
                    court.aggrieve(OVER_DEFEAT, lost);
                }
                let before = court;
                let turn = court.year(&schema, &mut lane, year, year, || {
                    next += 1;
                    next
                }, s).unwrap();
                match turn {
                    Turn::Usurped { from, to } => {
                        assert_eq!((from, to), (before.ruler, before.plot.unwrap().plotter));
                        assert!(year >= before.plot.unwrap().ripe, "a plot strikes only when ripe");
                    }
                    Turn::Exposed { .. } => assert_eq!(court.ruler, before.ruler, "an exposed plot crowns nobody"),
                    Turn::Hatched { .. } => assert!(before.plot.is_none(), "one plot at a time"),
                    Turn::Inherited { from, .. } => assert!(from == before.ruler && year >= before.since + REIGN_YEARS),
                    Turn::Quiet => assert_eq!(court.ruler, before.ruler),
                }
                if !lane.proposals.is_empty() {
                    let given = commit(&mut log, vec![lane]).unwrap();
                    court.settle_causes(&given[0].1);
                }
            }
            let rows = log.rows().unwrap();
            let by_seq: BTreeMap<u64, &Row> = rows.iter().map(|r| (r.seq, r)).collect();
            let mut ruler = None;
            for row in &rows {
                schema.admit(row.kind, &row.roles).unwrap();
                match row.kind {
                    CROWNED => {
                        assert_eq!(role(row, LOSER), ruler, "the one crowned follows the one who ruled");
                        ruler = role(row, RULER);
                        let cause = by_seq[&row.causes[0]];
                        match how(&schema, row) {
                            BY_COUP => {
                                coups += 1;
                                assert_eq!(cause.kind, STRUCK);
                                assert_eq!(role(cause, PLOTTER), ruler, "the plotter rules");
                                let plot = by_seq[&cause.causes[0]];
                                assert_eq!((plot.kind, role(plot, PLOTTER)), (PLOTTED, ruler));
                                let grievance = by_seq[&plot.causes[0]];
                                match how(&schema, plot) {
                                    OVER_DEFEAT => {
                                        over_defeat += 1;
                                        assert_eq!(grievance.kind, crate::FORMED, "the grievance given");
                                    }
                                    OVER_AMBITION => assert_eq!(grievance.kind, CROWNED, "ambition cites the crowning"),
                                    other => panic!("motive {other}"),
                                }
                            }
                            BY_DESCENT => {
                                heirs += 1;
                                assert_eq!(cause.kind, RULER_DIED);
                            }
                            BY_FOUNDING => assert_eq!(cause.kind, crate::FORMED),
                            other => panic!("crowned how {other}"),
                        }
                    }
                    EXPOSED => {
                        foiled += 1;
                        assert_eq!(by_seq[&row.causes[0]].kind, PLOTTED);
                        assert!(!rows.iter().any(|r| r.kind == STRUCK && r.causes == row.causes), "a plot is exposed or strikes, never both");
                    }
                    PLOTTED | STRUCK => assert_eq!(role(row, RULER), ruler, "plots aim at the one who rules"),
                    _ => {}
                }
            }
            assert_eq!(ruler, Some(court.ruler), "the record's last crowning is the court's ruler");
        }
        assert!(coups > 100 && foiled > 100 && heirs > 100 && over_defeat > 50, "{coups} coups, {foiled} foiled, {heirs} heirs, {over_defeat} over a defeat");
    }
}
