//! The U6 vertical slice: three standard packs (demography, faith and tales, artifacts) composed over a small world
//! of regions and run year by year, through tier 3's proposals and sorted merge, into one log. People settle and
//! found sites; sites burn, are rebuilt and fall to ruin, layer on layer; a faith is founded and spreads, raising
//! shrines; each burning becomes a tale that spreads and changes as it is retold; singers make ballads of the
//! version they heard and chroniclers write chronicles from the facts. Every one of those is an event whose causes
//! lead back to what happened, which `tests/slice.rs` checks.
//!
//! Each year has two phases. In the **local** phase every region works alone (on any number of threads) and
//! proposes its events; the lanes are merged in region order and written. In the **spread** phase the faith and
//! the tales move to neighbouring regions by the spread kernel, read from the state the local phase left. The log
//! is the same for any number of threads.
//!
//! The slice owns no rules of its own beyond the chances below; the game master's tool (`annal-gm`, U12) will
//! take its place as the composition of the standard packs.
#![forbid(unsafe_code)]

use annal_det::{Fix, Stream, Value};
use annal_model::{Index, ModelError, Schema};
use annal_sim::proposal::{commit, run_lanes, Cause, Lane};
use annal_sim::spread::{self, Graph};
use annal_std_artifacts::{Site, SHRINE};
use annal_std_demography::{natural, People};
use annal_std_faith_tales::{self as tales, Distortion, BALLAD, CHRONICLE};
use annal_store::dir::{MemDir, Res};
use annal_store::Log;
use std::collections::BTreeMap;

/// Four seasons of 42 days.
pub const YEAR_TICKS: u32 = 4 * 42 * 24_000;
/// The tale property: the year a burning happened.
pub const BURNED_IN: u32 = 1;
/// The year the faith is founded.
pub const FAITH_YEAR: u32 = 30;
/// Years a tale keeps spreading.
pub const TALE_LIFE: u32 = 80;

/// What a promoted figure was promoted for.
pub const PROPHET: u64 = 1;
pub const SINGER: u64 = 2;
pub const CHRONICLER: u64 = 3;
pub const ELDER: u64 = 4;

/// Entity spaces: an entity is `space << 40 | n`.
pub const PLACES: u64 = 1;
pub const COHORTS: u64 = 2;
pub const FIGURES: u64 = 3;
pub const SITES: u64 = 4;
pub const STRATA: u64 = 5;
pub const ARTIFACTS: u64 = 6;
pub const FAITHS: u64 = 7;
pub const NAMED: u64 = 8;
pub const WORKS: u64 = 9;

pub fn ent(space: u64, n: u64) -> u64 {
    (space << 40) | n
}

/// Region `r`'s own range within a space.
fn own(space: u64, r: u32) -> u64 {
    ent(space, u64::from(r) << 20)
}

#[derive(Clone, Copy, Debug)]
pub struct Config {
    pub seed: u64,
    pub regions: u32,
    pub years: u32,
    pub threads: usize,
}

/// What one place has heard of one burning: the claim its people hold, and the year it says.
#[derive(Clone, Copy, Debug)]
pub struct Heard {
    pub claim: Cause,
    pub value: i64,
}

/// A burning, as a tale: the thing talked about, where and when it happened.
#[derive(Clone, Copy, Debug)]
pub struct Tale {
    pub named: u64,
    pub origin: u32,
    pub year: u32,
}

#[derive(Clone, Debug)]
pub struct Region {
    pub index: u32,
    pub place: u64,
    pub people: Option<People>,
    pub site: Option<Site>,
    rebuild: Option<Cause>,
    pub converted: Option<Cause>,
    shrine_due: bool,
    pub tales: BTreeMap<u64, Heard>,
    /// The site's facts a chronicler writes from: the founding, each stratum laid, each destruction.
    facts: Vec<Cause>,
    /// This site's burnings: (named, destruction, year).
    burnings: Vec<(u64, Cause, u32)>,
    elders: Vec<(u64, u32)>,
    born_tales: Vec<Tale>,
    next: u64,
}

impl Region {
    fn new(index: u32) -> Region {
        Region {
            index,
            place: ent(PLACES, u64::from(index)),
            people: None,
            site: None,
            rebuild: None,
            converted: None,
            shrine_due: false,
            tales: BTreeMap::new(),
            facts: Vec::new(),
            burnings: Vec::new(),
            elders: Vec::new(),
            born_tales: Vec::new(),
            next: 0,
        }
    }

    /// Settled, and its site not in ruin.
    pub fn living(&self) -> bool {
        self.people.is_some() && self.site.as_ref().is_some_and(|s| !s.ruined)
    }

    fn settle_causes(&mut self, given: &[u64]) {
        if let Some(p) = &mut self.people {
            p.settle_causes(given);
        }
        if let Some(s) = &mut self.site {
            s.settle_causes(given);
        }
        for c in self.rebuild.iter_mut().chain(self.converted.iter_mut()).chain(self.facts.iter_mut()) {
            c.settle(given);
        }
        self.tales.values_mut().for_each(|h| h.claim.settle(given));
        self.burnings.iter_mut().for_each(|(_, c, _)| c.settle(given));
    }
}

struct Shared<'a> {
    cfg: Config,
    year: u32,
    graph: &'a Graph,
    schema: &'a Schema,
    faith_place: Option<u32>,
}

fn ratio(n: i64, d: i64) -> Fix {
    Fix::ratio(n, d).expect("a small ratio")
}

const KNOWN: &str = "the pack's kinds are in the slice's schema";

/// One region's year, alone.
fn local(r: &mut Region, sh: &Shared<'_>) -> Lane {
    let mut lane = Lane::new(u64::from(r.index));
    let (schema, year) = (sh.schema, sh.year);
    let time = year * YEAR_TICKS;
    let s = Stream::new(sh.cfg.seed, u64::from(r.index));
    let y = u64::from(year);
    if r.people.is_none() {
        if year < 60 && s.child(1).chance(y, ratio(1, 4)) {
            let count = 40 + s.child(2).below(y, 80);
            let people = People::settle(schema, &mut lane, time, r.place, own(COHORTS, r.index), own(FIGURES, r.index), count, vec![]).expect(KNOWN);
            let site = Site::found(schema, &mut lane, time, own(SITES, r.index), r.place, own(STRATA, r.index), vec![people.last]).expect(KNOWN);
            r.facts.push(site.founded);
            r.facts.extend(site.open.map(|(_, laid)| laid));
            r.people = Some(people);
            r.site = Some(site);
        }
        return lane;
    }
    let people = r.people.as_mut().expect("settled");
    let site = r.site.as_mut().expect("a settled region has a site");
    if site.ruined {
        return lane;
    }
    if let Some(after) = r.rebuild.take() {
        site.lay(schema, &mut lane, time, after).expect(KNOWN);
        r.facts.extend(site.open.map(|(_, laid)| laid));
    }
    if sh.faith_place == Some(r.index) && year == FAITH_YEAR {
        if let Some((prophet, made)) = people.promote(schema, &mut lane, time, PROPHET, vec![]).expect(KNOWN) {
            r.converted = Some(tales::found(schema, &mut lane, time, ent(FAITHS, 1), prophet, r.place, vec![made]).expect(KNOWN));
            r.shrine_due = true;
        }
    }
    if r.shrine_due && site.open.is_some() {
        let artifact = own(ARTIFACTS, r.index) + r.next + 1;
        r.next += 1;
        site.make(schema, &mut lane, time, artifact, SHRINE, r.converted.into_iter().collect()).expect(KNOWN);
        r.shrine_due = false;
    }
    let next = &sh.graph.next[r.index as usize];
    if site.open.is_some() && !next.is_empty() && s.child(3).chance(y, ratio(1, 25)) {
        let by = ent(PLACES, u64::from(next[s.child(4).below(y, next.len() as u64) as usize]));
        r.next += 1;
        let named = own(NAMED, r.index) + r.next;
        let destroyed = site.destroy(schema, &mut lane, time, by, named).expect(KNOWN).expect("a stratum was open");
        r.facts.push(destroyed);
        r.burnings.push((named, destroyed, year));
        let record = tales::witness(schema, &mut lane, time, named, BURNED_IN, Value::Int(i64::from(year)), destroyed).expect(KNOWN);
        let claim = tales::tell(schema, &mut lane, time, named, people.cohort, BURNED_IN, Value::Int(i64::from(year)), record).expect(KNOWN);
        r.tales.insert(named, Heard { claim, value: i64::from(year) });
        r.born_tales.push(Tale { named, origin: r.index, year });
        let (born, died) = natural(people.pool.count, s.child(5), y);
        people.census(schema, &mut lane, time, born, died + people.pool.count / 3, vec![destroyed]).expect(KNOWN);
        if people.pool.count < 20 || s.child(6).chance(y, ratio(1, 4)) {
            site.ruin(schema, &mut lane, time, destroyed).expect(KNOWN);
            return lane;
        }
        r.rebuild = Some(destroyed);
    } else {
        let (born, died) = natural(people.pool.count, s.child(5), y);
        people.census(schema, &mut lane, time, born, died, vec![]).expect(KNOWN);
    }
    if !r.tales.is_empty() && s.child(7).chance(y, ratio(1, 12)) {
        let (&named, &heard) = r.tales.iter().nth(s.child(8).below(y, r.tales.len() as u64) as usize).expect("in range");
        if let Some((singer, _)) = people.promote(schema, &mut lane, time, SINGER, vec![heard.claim]).expect(KNOWN) {
            let sung = tales::retell(&Value::Int(heard.value), &[Distortion::Shift(12)], ratio(35, 100), s.child(9), y);
            let claim = tales::tell(schema, &mut lane, time, named, singer, BURNED_IN, sung, heard.claim).expect(KNOWN);
            r.next += 1;
            tales::make(schema, &mut lane, time, own(WORKS, r.index) + r.next, singer, r.place, BALLAD, vec![claim]).expect(KNOWN);
        }
    }
    if year % 60 == 59 && people.pool.count >= 30 {
        if let Some((chronicler, _)) = people.promote(schema, &mut lane, time, CHRONICLER, vec![]).expect(KNOWN) {
            let mut causes: Vec<Cause> = r.facts.iter().rev().take(120).copied().collect();
            for &(named, destroyed, when) in r.burnings.iter().rev().take(120) {
                causes.push(tales::tell(schema, &mut lane, time, named, chronicler, BURNED_IN, Value::Int(i64::from(when)), destroyed).expect(KNOWN));
            }
            r.next += 1;
            tales::make(schema, &mut lane, time, own(WORKS, r.index) + r.next, chronicler, r.place, CHRONICLE, causes).expect(KNOWN);
        }
    }
    let gone: Vec<u64> = r.elders.iter().filter(|(_, since)| year >= since + 5).map(|(f, _)| *f).collect();
    for figure in gone {
        people.cull(schema, &mut lane, time, figure, |_| false).expect(KNOWN);
        r.elders.retain(|(f, _)| *f != figure);
    }
    if s.child(10).chance(y, ratio(1, 20)) {
        if let Some((elder, _)) = people.promote(schema, &mut lane, time, ELDER, vec![]).expect(KNOWN) {
            r.elders.push((elder, year));
        }
    }
    lane
}

pub struct World {
    pub cfg: Config,
    pub log: Log<MemDir>,
    pub schema: Schema,
    pub graph: Graph,
    pub regions: Vec<Region>,
    pub tales: Vec<Tale>,
}

/// The slice's schema: every kind of the three packs.
pub fn schema() -> Schema {
    let mut kinds = annal_std_demography::kinds();
    kinds.extend(tales::kinds());
    kinds.extend(annal_std_artifacts::kinds());
    Schema::new(kinds).expect("the packs' kinds do not collide")
}

impl World {
    pub fn new(cfg: Config) -> Res<World> {
        Ok(World { cfg, log: Log::open(MemDir::default())?, schema: schema(), graph: Graph::ring_with_chords(cfg.regions, cfg.regions / 4, Stream::new(cfg.seed, 1 << 32)), regions: (0..cfg.regions).map(Region::new).collect(), tales: Vec::new() })
    }

    fn write(&mut self, lanes: Vec<Lane>) -> Result<(), ModelError> {
        for lane in &lanes {
            for p in &lane.proposals {
                self.schema.admit(p.kind, &p.roles)?;
            }
        }
        for (target, given) in commit(&mut self.log, lanes)? {
            self.regions[target as usize].settle_causes(&given);
        }
        Ok(())
    }

    /// One year: the local phase, then the spread phase, then the year is sealed.
    pub fn year(&mut self, year: u32) -> Result<(), ModelError> {
        let faith_place = (year == FAITH_YEAR).then(|| self.regions.iter().filter(|r| r.living()).max_by_key(|r| (r.people.as_ref().map(|p| p.pool.count), std::cmp::Reverse(r.index))).map(|r| r.index)).flatten();
        let shared = Shared { cfg: self.cfg, year, graph: &self.graph, schema: &self.schema, faith_place };
        let lanes = run_lanes(&mut self.regions, &shared, self.cfg.threads, local);
        self.write(lanes)?;
        for r in &mut self.regions {
            self.tales.append(&mut r.born_tales);
        }
        let lanes = self.spread(year)?;
        self.write(lanes)?;
        self.log.seal()?;
        Ok(())
    }

    fn spread(&mut self, year: u32) -> Result<Vec<Lane>, ModelError> {
        let (schema, time, y) = (&self.schema, year * YEAR_TICKS, u64::from(year));
        let mut lanes: Vec<Lane> = (0..self.cfg.regions).map(|r| Lane::new(u64::from(r))).collect();
        let aware: Vec<bool> = self.regions.iter().map(|r| r.converted.is_some()).collect();
        for (place, from) in spread::step(&self.graph, &aware, Stream::new(self.cfg.seed, 2 << 32), y, ratio(1, 6)) {
            let (to, src) = (place as usize, from as usize);
            let (Some(source), true) = (self.regions[src].converted, self.regions[to].living()) else { continue };
            let r = &mut self.regions[to];
            r.converted = Some(tales::convert(schema, &mut lanes[to], time, ent(FAITHS, 1), r.place, source)?);
            r.shrine_due = true;
        }
        for tale in self.tales.iter().filter(|t| year < t.year + TALE_LIFE) {
            let aware: Vec<bool> = self.regions.iter().map(|r| r.tales.contains_key(&tale.named)).collect();
            let s = Stream::new(self.cfg.seed, 3 << 32).child(tale.named);
            for (place, from) in spread::step(&self.graph, &aware, s, y, ratio(1, 3)) {
                let (to, src) = (place as usize, from as usize);
                let heard = self.regions[src].tales[&tale.named];
                let r = &mut self.regions[to];
                let (true, Some(cohort)) = (r.living(), r.people.as_ref().map(|p| p.cohort)) else { continue };
                let value = tales::retell(&Value::Int(heard.value), &[Distortion::Shift(8)], ratio(1, 4), s.child(u64::from(place)), y);
                let Value::Int(n) = value else { unreachable!("a year stays a number") };
                let claim = tales::tell(schema, &mut lanes[to], time, tale.named, cohort, BURNED_IN, value, heard.claim)?;
                r.tales.insert(tale.named, Heard { claim, value: n });
            }
        }
        Ok(lanes)
    }

    /// Runs every year of the configuration.
    pub fn run(cfg: Config) -> Result<World, ModelError> {
        let mut world = World::new(cfg)?;
        for year in 0..cfg.years {
            world.year(year)?;
        }
        Ok(world)
    }

    /// The indexes over the whole log.
    pub fn index(&mut self) -> Result<Index, ModelError> {
        let rows = self.log.rows()?;
        Index::EMPTY.extend_with(self.log.dir_mut(), &self.schema, &rows)
    }
}
