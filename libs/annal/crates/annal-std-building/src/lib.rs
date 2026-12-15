//! Building, a tier-4 standard pack with no setting: a settlement's works, raised step by step from its stores while
//! nobody watches. A work is a plan the place chose and the steps it takes, each step one good from the stores (or
//! none, for a cut or a fill from the site). A crew lays so many steps a day; a step whose good the stores lack
//! stalls its work, and the crew goes on with the next. A work whose last step is laid is raised.
//!
//! The place chooses its next work from candidates the adapter gives it (what it may build, how much it wants each,
//! and the steps each takes): the most wanted whose goods the stores hold, after what the open works still owe. The
//! pack knows no buildings, goods or styles; those are the adapter's numbers.
//!
//! Time away is caught up in one call: [`Town::advance`] with a whole stretch's steps lays the same steps and raises
//! the same works as the stretch run day by day, so the seven-day switch (decision 12) changes how often the record
//! is written, not what is built.
//!
//! Laws (draft, T4): a step is laid at most once and only from goods in the stores; the stores never go below
//! zero; a work is raised once, after its last step; catching up n days at once lays what n single days lay.
#![forbid(unsafe_code)]

use annal_det::{Hash, Stream, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};
use std::collections::BTreeMap;

pub const PLANNED: u32 = 2600;
pub const LAID: u32 = 2601;
pub const STALLED: u32 = 2602;
pub const RAISED: u32 = 2603;
pub const STOCKED: u32 = 2604;

pub const PLACE: u32 = 1;
pub const WORK: u32 = 2;
pub const GOOD: u32 = 3;

/// The good of a step that takes nothing from the stores.
pub const NONE: u32 = 0;

pub fn kinds() -> Vec<Kind> {
    vec![
        Kind::new(PLANNED, "building.planned", &[(PLACE, "place"), (WORK, "work")]),
        Kind::new(LAID, "building.laid", &[(PLACE, "place"), (WORK, "work")]),
        Kind::new(STALLED, "building.stalled", &[(PLACE, "place"), (WORK, "work"), (GOOD, "good")]),
        Kind::new(RAISED, "building.raised", &[(PLACE, "place"), (WORK, "work")]),
        Kind::new(STOCKED, "building.stocked", &[(PLACE, "place"), (GOOD, "good")]),
    ]
}

fn int(n: u64) -> Value {
    Value::Int(n as i64)
}

/// Something the place may build: the adapter's plan number, how much the place wants it, and its steps in order.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Candidate {
    pub plan: u32,
    pub want: u64,
    pub steps: Vec<u32>,
}

/// A work under way.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Work {
    pub id: u64,
    pub plan: u32,
    pub steps: Vec<u32>,
    /// Steps laid, from the first.
    pub laid: usize,
    /// The good it waits for, once it has stalled; cleared when that good is stocked.
    pub waiting: Option<u32>,
    /// The work's last event: its planning or its last laying.
    pub last: Cause,
}

impl Work {
    pub fn done(&self) -> bool {
        self.laid >= self.steps.len()
    }

    /// The goods its unlaid steps still take.
    pub fn owed(&self) -> BTreeMap<u32, u64> {
        bill(&self.steps[self.laid..])
    }
}

/// The goods a run of steps takes.
pub fn bill(steps: &[u32]) -> BTreeMap<u32, u64> {
    let mut out = BTreeMap::new();
    for &g in steps {
        if g != NONE {
            *out.entry(g).or_insert(0) += 1;
        }
    }
    out
}

/// What one call of [`Town::advance`] did.
#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct Advance {
    pub laid: u64,
    /// Works raised, in the order they were finished.
    pub raised: Vec<u64>,
    /// Works newly stalled, with the good each waits for.
    pub stalled: Vec<(u64, u32)>,
}

/// One place's stores and works.
#[derive(Clone, Debug)]
pub struct Town {
    pub place: u64,
    /// Steps the crew lays in a day.
    pub rate: u64,
    /// The most works open at once.
    pub most_open: usize,
    pub stores: BTreeMap<u32, u64>,
    pub works: Vec<Work>,
    next_work: u64,
}

impl Town {
    /// A place with empty stores and no works; work ids are given from `first_work` up.
    pub fn new(place: u64, rate: u64, most_open: usize, first_work: u64) -> Town {
        Town { place, rate, most_open, stores: BTreeMap::new(), works: Vec::new(), next_work: first_work }
    }

    /// The id the next planned or adopted work will take; an adapter that keeps the book between calls saves it and
    /// passes it back to [`Town::new`] as `first_work`.
    pub fn next_work(&self) -> u64 {
        self.next_work
    }

    /// A work the place began while it was watched, handed to the book with `laid` of its `steps` already laid. It is
    /// recorded as planned with no want (the place chose it, not the book) and goes on from there like any other work.
    /// It may take the place past its most works open: the watched place decided that, and the book plans no more
    /// until it is back under.
    #[allow(clippy::too_many_arguments)]
    pub fn adopt(&mut self, schema: &Schema, lane: &mut Lane, time: u32, plan: u32, steps: Vec<u32>, laid: usize, causes: Vec<Cause>) -> Result<(u64, Cause), SchemaError> {
        let id = self.next_work;
        self.next_work += 1;
        let laid = laid.min(steps.len());
        let payload = schema.write(PLANNED, Value::List(vec![int(u64::from(plan)), int(steps.len() as u64), int(0)]))?;
        let made = lane.propose(Proposal::new(PLANNED, time, vec![(PLACE, self.place), (WORK, id)], causes, payload));
        self.works.push(Work { id, plan, steps, laid, waiting: None, last: made });
        Ok((id, made))
    }

    /// Goods come into the stores (a harvest, a trade, a delivery); works waiting for that good may go on.
    pub fn stock(&mut self, schema: &Schema, lane: &mut Lane, time: u32, good: u32, count: u64, causes: Vec<Cause>) -> Result<Cause, SchemaError> {
        *self.stores.entry(good).or_insert(0) += count;
        for w in &mut self.works {
            if w.waiting == Some(good) {
                w.waiting = None;
            }
        }
        let payload = schema.write(STOCKED, Value::List(vec![int(count)]))?;
        Ok(lane.propose(Proposal::new(STOCKED, time, vec![(PLACE, self.place), (GOOD, u64::from(good))], causes, payload)))
    }

    /// What the stores hold beyond what the open works still owe.
    pub fn free(&self) -> BTreeMap<u32, u64> {
        let mut free = self.stores.clone();
        for w in &self.works {
            for (g, n) in w.owed() {
                let have = free.entry(g).or_insert(0);
                *have = have.saturating_sub(n);
            }
        }
        free
    }

    /// Chooses the next work: the most wanted candidate whose goods the free stores cover (ties to the lower plan),
    /// unless the place has its most works open already. `None` when nothing fits.
    pub fn plan(&mut self, schema: &Schema, lane: &mut Lane, time: u32, candidates: &[Candidate], causes: Vec<Cause>) -> Result<Option<(u64, Cause)>, SchemaError> {
        if self.works.len() >= self.most_open {
            return Ok(None);
        }
        let free = self.free();
        let covered = |c: &Candidate| bill(&c.steps).iter().all(|(g, n)| free.get(g).copied().unwrap_or(0) >= *n);
        let Some(pick) = candidates.iter().filter(|c| !c.steps.is_empty() && covered(c)).max_by(|a, b| a.want.cmp(&b.want).then(b.plan.cmp(&a.plan))) else {
            return Ok(None);
        };
        let id = self.next_work;
        self.next_work += 1;
        let payload = schema.write(PLANNED, Value::List(vec![int(u64::from(pick.plan)), int(pick.steps.len() as u64), int(pick.want)]))?;
        let made = lane.propose(Proposal::new(PLANNED, time, vec![(PLACE, self.place), (WORK, id)], causes, payload));
        self.works.push(Work { id, plan: pick.plan, steps: pick.steps.clone(), laid: 0, waiting: None, last: made });
        Ok(Some((id, made)))
    }

    /// Lays up to `budget` steps, work by work in the order they were planned. A step whose good is short stalls its
    /// work, once, until that good is stocked; the crew goes on with the next work. Finished works are raised and
    /// leave the book. One `laid` event per work that moved.
    pub fn advance(&mut self, schema: &Schema, lane: &mut Lane, time: u32, budget: u64) -> Result<Advance, SchemaError> {
        let mut out = Advance::default();
        let mut left = budget;
        for w in &mut self.works {
            if left == 0 {
                break;
            }
            if w.waiting.is_some() {
                continue;
            }
            let before = w.laid;
            while left > 0 && !w.done() {
                let g = w.steps[w.laid];
                if g != NONE {
                    let have = self.stores.get(&g).copied().unwrap_or(0);
                    if have == 0 {
                        w.waiting = Some(g);
                        break;
                    }
                    self.stores.insert(g, have - 1);
                }
                w.laid += 1;
                left -= 1;
            }
            let moved = (w.laid - before) as u64;
            if moved > 0 {
                out.laid += moved;
                let payload = schema.write(LAID, Value::List(vec![int(moved), int(w.laid as u64), int(w.steps.len() as u64)]))?;
                w.last = lane.propose(Proposal::new(LAID, time, vec![(PLACE, self.place), (WORK, w.id)], vec![w.last], payload));
            }
            if let Some(g) = w.waiting {
                let payload = schema.write(STALLED, Value::Nil)?;
                lane.propose(Proposal::new(STALLED, time, vec![(PLACE, self.place), (WORK, w.id), (GOOD, u64::from(g))], vec![w.last], payload));
                out.stalled.push((w.id, g));
            }
            if w.done() {
                let payload = schema.write(RAISED, Value::List(vec![int(u64::from(w.plan))]))?;
                lane.propose(Proposal::new(RAISED, time, vec![(PLACE, self.place), (WORK, w.id)], vec![w.last], payload));
                out.raised.push(w.id);
            }
        }
        self.works.retain(|w| !w.done());
        Ok(out)
    }

    /// A day's work.
    pub fn day(&mut self, schema: &Schema, lane: &mut Lane, time: u32) -> Result<Advance, SchemaError> {
        self.advance(schema, lane, time, self.rate)
    }

    /// `days` days caught up at once (time away, past the fine window or not): the same steps as `days` calls of
    /// [`Town::day`] with nothing stocked or planned between them.
    pub fn catch_up(&mut self, schema: &Schema, lane: &mut Lane, time: u32, days: u64) -> Result<Advance, SchemaError> {
        self.advance(schema, lane, time, self.rate.saturating_mul(days))
    }

    /// After the lane is written: local causes become sequence numbers.
    pub fn settle_causes(&mut self, given: &[u64]) {
        self.works.iter_mut().for_each(|w| w.last.settle(given));
    }
}

/// A seeded town for the vectors and tests: `goods` kinds of good, candidates of 4 to 40 steps.
fn candidates(s: Stream, goods: u64, n: u64) -> Vec<Candidate> {
    (0..n)
        .map(|i| {
            let len = 4 + s.below(100 * i, 37);
            let steps = (0..len).map(|k| if s.below(100 * i + 1 + k, 5) == 0 { NONE } else { 1 + s.below(10_000 + 100 * i + k, goods) as u32 }).collect();
            Candidate { plan: i as u32 + 1, want: s.below(50_000 + i, 10), steps }
        })
        .collect()
}

/// The pack's vectors: forty seeded towns over ninety days of stocking, planning and laying, a line each ten days.
/// Any implementation of these rules prints the same text.
pub fn vectors() -> String {
    let schema = Schema::new(kinds()).expect("kinds");
    let mut out = String::new();
    for case in 0..40u64 {
        let s = Stream::new(0xB01D, case);
        let goods = 2 + s.below(0, 5);
        let mut town = Town::new(case, 2 + s.below(1, 12), 1 + s.below(2, 3) as usize, 1);
        let cands = candidates(s.child(1), goods, 3 + s.below(3, 6));
        let mut raised = 0usize;
        for day in 0..90u64 {
            let mut lane = Lane::new(case);
            if s.below(1_000 + day, 3) == 0 {
                let g = 1 + s.below(2_000 + day, goods) as u32;
                town.stock(&schema, &mut lane, day as u32, g, 1 + s.below(3_000 + day, 30), vec![]).expect("stock");
            }
            town.plan(&schema, &mut lane, day as u32, &cands, vec![]).expect("plan");
            raised += town.day(&schema, &mut lane, day as u32).expect("day").raised.len();
            if day % 10 == 9 {
                let open: Vec<(u32, usize, Option<u32>)> = town.works.iter().map(|w| (w.plan, w.laid, w.waiting)).collect();
                out.push_str(&format!("{case} {day} {raised} {:?} {:?}\n", town.stores, open));
            }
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
    use annal_sim::proposal::commit;
    use annal_store::{dir::MemDir, Log};

    fn schema() -> Schema {
        Schema::new(kinds()).unwrap()
    }

    #[test]
    fn a_work_is_planned_laid_stalled_stocked_and_raised_and_the_rows_say_so() {
        let schema = schema();
        let mut log = Log::open(MemDir::default()).unwrap();
        let mut lane = Lane::new(9);
        let mut town = Town::new(9, 3, 2, 100);
        town.stock(&schema, &mut lane, 0, 1, 2, vec![]).unwrap();
        town.stock(&schema, &mut lane, 0, 2, 1, vec![]).unwrap();
        let hut = Candidate { plan: 7, want: 5, steps: vec![1, NONE, 1, 2] };
        let hall = Candidate { plan: 8, want: 9, steps: vec![1, 1, 1, 1, 1] };
        let (id, _) = town.plan(&schema, &mut lane, 1, &[hut.clone(), hall], vec![]).unwrap().expect("the hut fits");
        assert_eq!((id, town.works[0].plan), (100, 7), "the hall wants more than the stores hold");
        assert!(town.plan(&schema, &mut lane, 1, &[hut], vec![]).unwrap().is_none(), "the hut's goods are owed already");
        assert_eq!(town.day(&schema, &mut lane, 2).unwrap().laid, 3);
        town.stores.insert(2, 0);
        let a = town.day(&schema, &mut lane, 3).unwrap();
        assert_eq!(a.stalled, vec![(100, 2)]);
        assert_eq!(town.day(&schema, &mut lane, 4).unwrap(), Advance::default(), "a stalled work waits");
        town.stock(&schema, &mut lane, 5, 2, 1, vec![]).unwrap();
        assert_eq!(town.day(&schema, &mut lane, 5).unwrap().raised, vec![100]);
        assert!(town.works.is_empty());
        let given = commit(&mut log, vec![lane]).unwrap();
        town.settle_causes(&given[0].1);
        let kinds: Vec<u32> = log.rows().unwrap().iter().map(|r| r.kind).collect();
        assert_eq!(kinds, vec![STOCKED, STOCKED, PLANNED, LAID, STALLED, STOCKED, LAID, RAISED]);
        for row in log.rows().unwrap() {
            schema.admit(row.kind, &row.roles).unwrap();
        }
    }

    #[test]
    fn catching_up_n_days_at_once_lays_what_n_single_days_lay() {
        let schema = schema();
        for case in 0..200u64 {
            let s = Stream::new(0xCA7C, case);
            let goods = 1 + s.below(0, 4);
            let cands = candidates(s.child(1), goods, 2 + s.below(1, 5));
            let mut a = Town::new(1, 1 + s.below(2, 9), 1 + s.below(3, 3) as usize, 1);
            for g in 1..=goods as u32 {
                a.stores.insert(g, s.below(10 + u64::from(g), 60));
            }
            let mut lane = Lane::new(1);
            while a.plan(&schema, &mut lane, 0, &cands, vec![]).unwrap().is_some() {}
            let mut b = a.clone();
            let days = 1 + s.below(4, 30);
            let bulk = a.catch_up(&schema, &mut lane, 1, days).unwrap();
            let (mut laid, mut raised) = (0, Vec::new());
            for d in 0..days {
                let one = b.day(&schema, &mut lane, 1 + d as u32).unwrap();
                laid += one.laid;
                raised.extend(one.raised);
            }
            assert_eq!((bulk.laid, &bulk.raised), (laid, &raised), "case {case}");
            assert_eq!(a.stores, b.stores, "case {case}");
            let left = |t: &Town| t.works.iter().map(|w| (w.id, w.laid, w.waiting)).collect::<Vec<_>>();
            assert_eq!(left(&a), left(&b), "case {case}");
        }
    }

    #[test]
    fn the_stores_pay_for_every_step_and_never_go_below_zero() {
        let schema = schema();
        for case in 0..100u64 {
            let s = Stream::new(0x5703, case);
            let goods = 1 + s.below(0, 4);
            let cands = candidates(s.child(1), goods, 4);
            let mut t = Town::new(1, 5, 3, 1);
            let mut lane = Lane::new(1);
            let mut stocked = 0u64;
            let mut used = 0u64;
            for day in 0..60u64 {
                let n = s.below(100 + day, 8);
                stocked += n;
                t.stock(&schema, &mut lane, day as u32, 1 + s.below(200 + day, goods) as u32, n, vec![]).unwrap();
                t.plan(&schema, &mut lane, day as u32, &cands, vec![]).unwrap();
                let before: Vec<(u64, usize)> = t.works.iter().map(|w| (w.id, w.laid)).collect();
                let steps: BTreeMap<u64, Vec<u32>> = t.works.iter().map(|w| (w.id, w.steps.clone())).collect();
                t.day(&schema, &mut lane, day as u32).unwrap();
                for (id, from) in before {
                    let to = t.works.iter().find(|w| w.id == id).map(|w| w.laid).unwrap_or(steps[&id].len());
                    used += steps[&id][from..to].iter().filter(|&&g| g != NONE).count() as u64;
                }
            }
            assert_eq!(stocked, used + t.stores.values().sum::<u64>(), "case {case}");
        }
    }

    #[test]
    fn an_adopted_work_goes_on_from_where_the_watched_place_left_it() {
        let schema = schema();
        let mut lane = Lane::new(4);
        let mut town = Town::new(4, 2, 1, 50);
        town.stores.insert(1, 3);
        let (id, _) = town.adopt(&schema, &mut lane, 0, 9, vec![1, 1, 1, 1, NONE], 2, vec![]).unwrap();
        assert_eq!((id, town.next_work()), (50, 51));
        assert_eq!(town.free().get(&1), Some(&1), "the two unlaid goods are owed");
        let shed = Candidate { plan: 3, want: 1, steps: vec![NONE] };
        assert!(town.plan(&schema, &mut lane, 0, &[shed], vec![]).unwrap().is_none(), "one work open is the most");
        let a = town.catch_up(&schema, &mut lane, 1, 2).unwrap();
        assert_eq!((a.laid, a.raised), (3, vec![50]));
        assert_eq!(town.stores.get(&1), Some(&1));
        let resumed = Town::new(4, 2, 1, town.next_work());
        assert_eq!(resumed.next_work(), 51, "a saved book resumes its work ids");
    }

    /// Rewrite after a deliberate change of rules with `ANNAL_BLESS=1 cargo test -p annal-std-building`.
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
