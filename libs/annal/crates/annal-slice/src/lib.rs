//! The vertical slice (U6, grown in U8): the standard packs (ecology, demography, culture, faith and tales, artifacts) composed over a small world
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
use annal_sim::spread::Graph;
use annal_std_artifacts::{Site, SHRINE};
use annal_std_culture::Culture;
use annal_std_demography::{natural, People};
use annal_std_economy::{self as econ, Market};
use annal_std_ecology::Land;
use annal_std_kin_polity::Realm;
use annal_std_faith_tales::{self as tales, Distortion, BALLAD, CHRONICLE};
use annal_store::dir::{MemDir, Res};
use annal_store::Log;
use std::collections::BTreeMap;

/// A row's time in the slice is a day: four seasons of 42 make a year. (In ticks, 32 bits hold about a thousand
/// years; a history of millennia counts days.)
pub const YEAR_DAYS: u32 = 4 * 42;
/// The tale property: the year a burning happened.
pub const BURNED_IN: u32 = 1;
/// The property a deed's tale tells: the year it was done.
pub const DONE_IN: u32 = 2;
/// The year the faith is founded.
pub const FAITH_YEAR: u32 = 30;
/// Years a tale keeps spreading.
pub const TALE_LIFE: u32 = 80;
/// Years a singer or chronicler lives on as a figure.
pub const FIGURE_YEARS: u32 = 30;
/// The farthest a tale travels, in places from where it happened: a burning is local news, not the world's.
pub const TALE_HOPS: u8 = 4;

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
pub const CULTURES: u64 = 10;
pub const POLITIES: u64 = 11;
pub const ARMIES: u64 = 12;
pub const DEEDS: u64 = 13;
pub const RULERS: u64 = 14;

/// The goods the slice's markets trade.
pub const GRAIN: u32 = 1;
pub const TOOLS: u32 = 2;

mod polity;
mod deeds;
mod spread;
pub use spread::Outbreak;

/// Goods reaching a region's market from outside it in a year: a factory line, a caravan.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Supply {
    pub good: u32,
    pub amount: u64,
    /// The entity it came from (a line, say).
    pub source: u64,
}

/// What comes into a region's market from outside in a year: a pure function of the region and the year, so a
/// world with one is the same on any number of threads.
pub type SupplyHook = dyn Fn(u32, u32) -> Vec<Supply> + Sync + Send;

pub fn ent(space: u64, n: u64) -> u64 {
    (space << 40) | n
}

/// Region `r`'s own range within a space.
pub(crate) fn own(space: u64, r: u32) -> u64 {
    ent(space, u64::from(r) << 20)
}

#[derive(Clone, Copy, Debug)]
pub struct Config {
    pub seed: u64,
    pub regions: u32,
    pub years: u32,
    pub threads: usize,
    /// Years between seals of the log.
    pub seal_every: u32,
    /// The fine window, in years before the run's last (#3214): years older than it are coarse, and in a coarse year
    /// each cohort is demoted, its figures folding into the count behind one digest row. `None`: every year is fine.
    pub fine_years: Option<u32>,
}

impl Config {
    pub fn new(seed: u64, regions: u32, years: u32, threads: usize) -> Config {
        Config { seed, regions, years, threads, seal_every: 1, fine_years: None }
    }
}

/// What one place has heard of one burning: the claim its people hold, and the year it says.
#[derive(Clone, Copy, Debug)]
pub struct Heard {
    pub claim: Cause,
    pub value: i64,
    /// Places the tale passed through to get here: zero where it happened.
    pub hops: u8,
    /// What the tale says the value of: the year of a burning, or of a deed.
    pub property: u32,
}

/// A burning, as a tale: the thing talked about, where and when it happened.
#[derive(Clone, Debug)]
pub struct Tale {
    pub named: u64,
    pub origin: u32,
    pub year: u32,
    /// The places that have heard it, in the order they heard.
    pub places: Vec<u32>,
}

#[derive(Clone, Debug)]
pub struct Region {
    pub index: u32,
    pub place: u64,
    pub people: Option<People>,
    pub site: Option<Site>,
    pub(crate) rebuild: Option<Cause>,
    pub converted: Option<Cause>,
    pub(crate) shrine_due: bool,
    pub tales: BTreeMap<u64, Heard>,
    /// The site's facts a chronicler writes from: the founding, each stratum laid, each destruction.
    pub(crate) facts: Vec<Cause>,
    /// This site's burnings: (named, destruction, year).
    burnings: Vec<(u64, Cause, u32)>,
    /// Elders and the year they go back to being counted.
    elders: Vec<(u64, u32)>,
    /// Singers and chroniclers and the year they die (#3196: figures that never left starved the count of births).
    lives: Vec<(u64, u32)>,
    born_tales: Vec<Tale>,
    pub(crate) next: u64,
    pub land: Option<Land>,
    pub culture: Option<Culture>,
    /// The year the site fell to ruin, while it lies in ruin.
    pub ruined_at: Option<u32>,
    pub market: Market,
    /// People who went hungry this year.
    pub hungry: u64,
    /// The year people first settled here: what an alibi may say of the place before then is nothing.
    pub settled_at: Option<u32>,
    /// Figures something living rests on (the faith's founder): a demotion leaves them figures.
    pub(crate) kept: Vec<u64>,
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
            lives: Vec::new(),
            born_tales: Vec::new(),
            next: 0,
            land: None,
            culture: None,
            ruined_at: None,
            market: Market::default(),
            hungry: 0,
            settled_at: None,
            kept: Vec::new(),
        }
    }

    /// Settled, and its site not in ruin.
    pub fn living(&self) -> bool {
        self.people.is_some() && self.site.as_ref().is_some_and(|s| !s.ruined)
    }

    pub(crate) fn settle_causes(&mut self, given: &[u64]) {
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
    supply: Option<&'a SupplyHook>,
    /// The year each region was first settled, as the year began.
    settled: &'a [Option<u32>],
    /// Whether the year lies past the fine window.
    coarse: bool,
}

/// The stream a region's cohort draws its figures' relations, ages and alibis from.
fn cohort_stream(seed: u64, region: u32) -> Stream {
    Stream::new(seed, u64::from(region)).child(20)
}

/// A late-promoted figure's past (#3214): where they were at each burning of their lifetime here, at home or away
/// at a neighbouring place that was settled by then, written as backstory rows.
fn give_past(r_index: u32, place: u64, burnings: &[(u64, Cause, u32)], people: &People, figure: u64, lane: &mut Lane, sh: &Shared<'_>) {
    let events: Vec<(Cause, u32)> = burnings.iter().map(|&(_, destroyed, when)| (destroyed, when)).collect();
    let next = &sh.graph.next[r_index as usize];
    let elsewhere = |when: u32| next.iter().filter(|&&n| sh.settled[n as usize].is_some_and(|at| at <= when)).map(|&n| ent(PLACES, u64::from(n))).collect::<Vec<_>>();
    let pasts = annal_std_demography::alibi(cohort_stream(sh.cfg.seed, r_index), figure, sh.year, place, &events, elsewhere);
    people.backstory(sh.schema, lane, sh.year * YEAR_DAYS, figure, &pasts).expect(KNOWN);
}

pub(crate) fn ratio(n: i64, d: i64) -> Fix {
    Fix::ratio(n, d).expect("a small ratio")
}

pub(crate) const KNOWN: &str = "the pack's kinds are in the slice's schema";

/// One region's year, alone.
fn local(r: &mut Region, sh: &Shared<'_>) -> Lane {
    let mut lane = Lane::new(u64::from(r.index));
    let (schema, year) = (sh.schema, sh.year);
    let time = year * YEAR_DAYS;
    let s = Stream::new(sh.cfg.seed, u64::from(r.index));
    let y = u64::from(year);
    r.hungry = 0;
    if r.people.is_none() {
        // The first settlers come in the first sixty years; wanderers, rarely, ever after.
        if (year < 60 && s.child(1).chance(y, ratio(1, 4))) || s.child(17).chance(y, ratio(1, 80)) {
            let count = 40 + s.child(2).below(y, 80);
            let people = People::settle(schema, &mut lane, time, r.place, own(COHORTS, r.index), own(FIGURES, r.index), count, vec![]).expect(KNOWN);
            let site = Site::found(schema, &mut lane, time, own(SITES, r.index), r.place, own(STRATA, r.index), vec![people.last]).expect(KNOWN);
            r.facts.push(site.founded);
            r.facts.extend(site.open.map(|(_, laid)| laid));
            r.next += 1;
            let culture = Culture::seeded(own(CULTURES, r.index) + r.next, s.child(12), y);
            annal_std_culture::name(schema, &mut lane, time, culture.id, site.id, 0, vec![site.founded]).expect(KNOWN);
            r.land = Some(Land::wild(s.child(13), y));
            r.settled_at.get_or_insert(year);
            r.culture = Some(culture);
            r.people = Some(people);
            r.site = Some(site);
        }
        return lane;
    }
    let people = r.people.as_mut().expect("settled");
    let site = r.site.as_mut().expect("a settled region has a site");
    if site.ruined {
        // Now and then wanderers come back to a long-empty ruin with no neighbour to send them.
        if r.ruined_at.is_some_and(|at| year >= at + 15) && s.child(16).chance(y, ratio(1, 80)) {
            let came = people.census(schema, &mut lane, time, 30, 0, vec![]).expect(KNOWN);
            site.reoccupy(schema, &mut lane, time, came).expect(KNOWN);
            if let (Some(land), Some(at)) = (r.land.as_mut(), r.ruined_at) {
                land.left(year - at);
            }
            r.facts.extend(site.open.map(|(_, laid)| laid));
            r.ruined_at = None;
        }
        return lane;
    }
    let land = r.land.as_mut().expect("a settled region has land");
    let eaters = people.pool.total();
    let harvest = land.year(eaters, people.pool.count / 50, s.child(11), y);
    let hungry = (eaters - harvest.fed) / 2;
    if year % 10 == 0 {
        annal_std_ecology::record(schema, &mut lane, time, r.place, land, &harvest, vec![people.last]).expect(KNOWN);
    }
    if let Some(culture) = r.culture.as_mut() {
        culture.drift(s.child(14), y, 12);
        if culture.ripe() {
            r.next += 1;
            let child = culture.split(own(CULTURES, r.index) + r.next, s.child(15), y, 4);
            annal_std_culture::split_off(schema, &mut lane, time, &child, culture.id, r.place, vec![people.last]).expect(KNOWN);
            *culture = child;
        } else if year % 50 == 0 {
            annal_std_culture::snapshot(schema, &mut lane, time, culture, r.place, vec![people.last]).expect(KNOWN);
        }
    }
    if let Some(after) = r.rebuild.take() {
        site.lay(schema, &mut lane, time, after).expect(KNOWN);
        r.facts.extend(site.open.map(|(_, laid)| laid));
    }
    if sh.faith_place == Some(r.index) && year == FAITH_YEAR {
        if let Some((prophet, made)) = people.promote(schema, &mut lane, time, PROPHET, vec![]).expect(KNOWN) {
            r.converted = Some(tales::found(schema, &mut lane, time, ent(FAITHS, 1), prophet, r.place, vec![made]).expect(KNOWN));
            r.kept.push(prophet);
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
        r.tales.insert(named, Heard { claim, value: i64::from(year), hops: 0, property: BURNED_IN });
        r.born_tales.push(Tale { named, origin: r.index, year, places: vec![r.index] });
        let (born, died) = natural(people.pool.count, s.child(5), y);
        people.census(schema, &mut lane, time, born, died + hungry + people.pool.count / 3, vec![destroyed]).expect(KNOWN);
        if people.pool.count < 20 || s.child(6).chance(y, ratio(1, 6)) {
            site.ruin(schema, &mut lane, time, destroyed).expect(KNOWN);
            r.ruined_at = Some(year);
            return lane;
        }
        r.rebuild = Some(destroyed);
    } else {
        let (born, died) = natural(people.pool.count, s.child(5), y);
        people.census(schema, &mut lane, time, born, died + hungry, vec![]).expect(KNOWN);
    }
    // The market: the harvest's surplus, the smiths' tools and what comes from outside, priced for the year.
    r.hungry = hungry;
    r.market.supply(GRAIN, harvest.yield_.saturating_sub(harvest.fed));
    r.market.supply(TOOLS, people.pool.count / 200);
    let mut moved: BTreeMap<u32, Vec<Cause>> = BTreeMap::new();
    for got in sh.supply.map(|f| f(r.index, year)).unwrap_or_default() {
        r.market.supply(got.good, got.amount);
        moved.entry(got.good).or_default().push(econ::supplied(schema, &mut lane, time, r.place, got.good, got.source, got.amount, vec![people.last]).expect(KNOWN));
    }
    for sale in r.market.season(&econ::sample_goods(), people.pool.total()) {
        let from = moved.remove(&sale.good);
        if from.is_some() || year % 10 == 5 {
            let mut causes = vec![people.last];
            causes.extend(from.unwrap_or_default());
            econ::priced(schema, &mut lane, time, r.place, &sale, causes).expect(KNOWN);
        }
    }
    if !r.tales.is_empty() && s.child(7).chance(y, ratio(1, 12)) {
        let (&named, &heard) = r.tales.iter().nth(s.child(8).below(y, r.tales.len() as u64) as usize).expect("in range");
        if let Some((singer, _)) = people.promote(schema, &mut lane, time, SINGER, vec![heard.claim]).expect(KNOWN) {
            r.lives.push((singer, year + FIGURE_YEARS));
            give_past(r.index, r.place, &r.burnings, people, singer, &mut lane, sh);
            let sung = tales::retell(&Value::Int(heard.value), &[Distortion::Shift(12)], ratio(35, 100), s.child(9), y);
            let claim = tales::tell(schema, &mut lane, time, named, singer, heard.property, sung, heard.claim).expect(KNOWN);
            r.next += 1;
            tales::make(schema, &mut lane, time, own(WORKS, r.index) + r.next, singer, r.place, BALLAD, vec![claim]).expect(KNOWN);
        }
    }
    if year % 60 == 59 && people.pool.count >= 30 {
        if let Some((chronicler, _)) = people.promote(schema, &mut lane, time, CHRONICLER, vec![]).expect(KNOWN) {
            r.lives.push((chronicler, year + FIGURE_YEARS));
            give_past(r.index, r.place, &r.burnings, people, chronicler, &mut lane, sh);
            let mut causes: Vec<Cause> = r.facts.iter().rev().take(120).copied().collect();
            for &(named, destroyed, when) in r.burnings.iter().rev().take(120) {
                causes.push(tales::tell(schema, &mut lane, time, named, chronicler, BURNED_IN, Value::Int(i64::from(when)), destroyed).expect(KNOWN));
            }
            r.next += 1;
            tales::make(schema, &mut lane, time, own(WORKS, r.index) + r.next, chronicler, r.place, CHRONICLE, causes).expect(KNOWN);
        }
    }
    let gone: Vec<u64> = r.elders.iter().filter(|(_, until)| year >= *until).map(|(f, _)| *f).collect();
    for figure in gone {
        people.cull(schema, &mut lane, time, figure, |_| false).expect(KNOWN);
        r.elders.retain(|(f, _)| *f != figure);
    }
    let ended: Vec<u64> = r.lives.iter().filter(|(_, until)| year >= *until).map(|(f, _)| *f).collect();
    for figure in ended {
        people.died(schema, &mut lane, time, figure).expect(KNOWN);
        r.lives.retain(|(f, _)| *f != figure);
    }
    if s.child(10).chance(y, ratio(1, 20)) {
        if let Some((elder, _)) = people.promote(schema, &mut lane, time, ELDER, vec![]).expect(KNOWN) {
            r.elders.push((elder, year + 5));
        }
    }
    // Past the fine window the cohort is held in aggregate: its figures fold into the count behind one digest row.
    if sh.coarse {
        if let Some((folded, _)) = people.demote(schema, &mut lane, time, |f| r.kept.contains(&f)).expect(KNOWN) {
            r.elders.retain(|(f, _)| !folded.contains(f));
            r.lives.retain(|(f, _)| !folded.contains(f));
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
    pub outbreak: Option<Outbreak>,
    pub realm: Realm,
    /// Loans not yet due.
    pub loans: Vec<econ::Loan>,
    /// Armies on campaign, one for each attacking polity at war.
    pub campaigns: Vec<annal_std_conflict::Campaign>,
    /// Armies mustered so far, for their entities.
    pub armies: u64,
    /// Each polity's court: who rules it, and any plot against them (#3208).
    pub courts: BTreeMap<u64, annal_std_kin_polity::court::Court>,
    /// Rulers, heirs and plotters named so far, for their entities.
    pub rulers: u64,
    /// Deeds waiting for their year (U12), and each deed tale's actor.
    pub outbox: annal_std_deeds::Outbox,
    pub deed_of: BTreeMap<u64, u64>,
    pub supply: Option<Box<SupplyHook>>,
}

/// The slice's schema: every kind of the three packs.
pub fn schema() -> Schema {
    let mut kinds = annal_std_ecology::kinds();
    kinds.extend(annal_std_demography::kinds());
    kinds.extend(annal_std_culture::kinds());
    kinds.extend(tales::kinds());
    kinds.extend(annal_std_artifacts::kinds());
    kinds.extend(econ::kinds());
    kinds.extend(annal_std_kin_polity::kinds());
    kinds.extend(annal_std_conflict::kinds());
    kinds.extend(annal_std_deeds::kinds());
    Schema::new(kinds).expect("the packs' kinds do not collide")
}

impl World {
    /// A world over the slice's own small graph: a ring of `cfg.regions` with seeded chords.
    pub fn new(cfg: Config) -> Res<World> {
        World::on(cfg, Graph::ring_with_chords(cfg.regions, cfg.regions / 4, Stream::new(cfg.seed, 1 << 32)))
    }

    /// A world over a given graph (a planet plan's regions, say); `cfg.regions` is taken from it.
    pub fn on(mut cfg: Config, graph: Graph) -> Res<World> {
        cfg.regions = graph.len() as u32;
        Ok(World { cfg, log: Log::open(MemDir::default())?, schema: schema(), graph, regions: (0..cfg.regions).map(Region::new).collect(), tales: Vec::new(), outbreak: None, realm: Realm::default(), loans: Vec::new(), campaigns: Vec::new(), armies: 0, courts: BTreeMap::new(), rulers: 0, outbox: Default::default(), deed_of: BTreeMap::new(), supply: None })
    }

    /// Runs every year of the configuration over a given graph.
    pub fn run_on(cfg: Config, graph: Graph) -> Result<World, ModelError> {
        let mut world = World::on(cfg, graph)?;
        for year in 0..cfg.years {
            world.year(year)?;
        }
        world.log.seal()?;
        Ok(world)
    }

    pub(crate) fn write(&mut self, lanes: Vec<Lane>) -> Result<Vec<(u64, Vec<u64>)>, ModelError> {
        for lane in &lanes {
            for p in &lane.proposals {
                self.schema.admit(p.kind, &p.roles)?;
            }
        }
        let written = commit(&mut self.log, lanes)?;
        for (target, given) in &written {
            self.regions[*target as usize].settle_causes(given);
            if let Some(Some(c)) = self.outbreak.as_mut().map(|o| &mut o.at[*target as usize]) {
                c.settle(given);
            }
        }
        Ok(written)
    }

    /// One year: the local phase, then the spread phase, then the year is sealed.
    pub fn year(&mut self, year: u32) -> Result<(), ModelError> {
        let faith_place = (year == FAITH_YEAR).then(|| self.regions.iter().filter(|r| r.living()).max_by_key(|r| (r.people.as_ref().map(|p| p.pool.count), std::cmp::Reverse(r.index))).map(|r| r.index)).flatten();
        let settled: Vec<Option<u32>> = self.regions.iter().map(|r| r.settled_at).collect();
        let coarse = self.cfg.fine_years.is_some_and(|fine| year + fine < self.cfg.years);
        let shared = Shared { cfg: self.cfg, year, graph: &self.graph, schema: &self.schema, faith_place, supply: self.supply.as_deref(), settled: &settled, coarse };
        let lanes = run_lanes(&mut self.regions, &shared, self.cfg.threads, local);
        self.write(lanes)?;
        for r in &mut self.regions {
            self.tales.append(&mut r.born_tales);
        }
        let lanes = self.spread(year)?;
        self.write(lanes)?;
        self.polities(year)?;
        self.deeds(year)?;
        if (year + 1) % self.cfg.seal_every.max(1) == 0 {
            self.log.seal()?;
        }
        Ok(())
    }

    /// Runs every year of the configuration.
    pub fn run(cfg: Config) -> Result<World, ModelError> {
        let mut world = World::new(cfg)?;
        for year in 0..cfg.years {
            world.year(year)?;
        }
        world.log.seal()?;
        Ok(world)
    }

    /// A figure's kin, friends and rivals (#3214): never stored, drawn from the seed when asked, so the same every
    /// time and from both ends. Empty for an entity that is no figure of this world's regions.
    pub fn relations(&self, figure: u64) -> Vec<annal_std_demography::Relation> {
        let Some(n) = figure.checked_sub(ent(FIGURES, 0)).filter(|n| n >> 40 == 0) else { return Vec::new() };
        let region = (n >> 20) as u32;
        if region >= self.cfg.regions {
            return Vec::new();
        }
        annal_std_demography::relations(cohort_stream(self.cfg.seed, region), own(FIGURES, region), figure)
    }

    /// The indexes over the whole log.
    pub fn index(&mut self) -> Result<Index, ModelError> {
        let rows = self.log.rows()?;
        Index::EMPTY.extend_with(self.log.dir_mut(), &self.schema, &rows)
    }
}
