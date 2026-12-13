//! The first page of history: the fixed de jure map, then founding houses (no two of one name), each a named ruling
//! couple with a few named children holding one barony (landless peoples get a small order and no land), and the towns
//! on their seats. [`seats`] chooses those seats by what each people wants of the land. The first sites stand where the
//! history starts: each seat at the slot its people like best (and a mine when that is an ore body), and each order's
//! house at the best site left for it.

use super::{de_jure_map, towns};
use crate::dice;
use crate::realm::VERSION;
use crate::realm::calc::geo::Geo;
use crate::realm::calc::ground;
use crate::realm::config::TurnConfig;
use crate::realm::event::Cause;
use crate::realm::ids::{CultureId, HoldingId, HouseId, LandId, PersonId, SiteId, TownId};
use crate::realm::model::{Holding, House, Person, Plan, Rank, RealmState, Sex, Site, SiteKind};
use crate::realm::people::Culture;
use crate::realm::world::{FeatureKind, Land, WorldView};
use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, BTreeSet};
use std::sync::Arc;

const STEP: i32 = 97;

/// A founding house: its people and its seat. Landless peoples ignore the seat.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Founder {
    pub culture: CultureId,
    pub seat: LandId,
}

/// How many founding houses a people gets, and its homeland (the lands its houses may seat on; empty for anywhere).
/// Landless peoples are listed with no seat.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Quota {
    pub people: CultureId,
    pub houses: i32,
    pub homeland: BTreeSet<LandId>,
}

/// Founding seats: the peoples take turns (in quota order), each house choosing the most appealing free site in its
/// homeland at least `gap` hops from every seat already chosen. The gap narrows by one when no land is left, so every
/// house is seated if the map has room. Landless peoples get [`LandId::NONE`].
pub fn seats(lands: &Arc<Vec<Land>>, quotas: &[Quota], c: &TurnConfig, gap: i32) -> Vec<Founder> {
    let geo = Geo::of(lands);
    let mut out: Vec<Founder> = vec![];
    let mut taken: Vec<LandId> = vec![];
    for round in 0..quotas.iter().map(|q| q.houses).max().unwrap_or(0) {
        for q in quotas.iter().filter(|q| q.houses > round) {
            let cu = c.culture(&q.people);
            if !cu.landed {
                out.push(Founder { culture: cu.id.clone(), seat: LandId::NONE });
                continue;
            }
            let home = |l: &&Land| q.homeland.is_empty() || q.homeland.contains(&l.id);
            let seat = (1..=gap).rev().find_map(|g| {
                let clear = |l: &&Land| taken.iter().all(|t| geo.hops(*t, l.id) >= g);
                ground::best_site(cu, lands.iter().filter(home).filter(clear), |_, _| true)
            });
            if let Some((land, _)) = seat {
                taken.push(land.id);
                out.push(Founder { culture: cu.id.clone(), seat: land.id });
            }
        }
    }
    out
}

/// The state being written, with its id counter.
struct Draft<'a> {
    seed: i64,
    next: i32,
    houses: Vec<House>,
    people: BTreeMap<PersonId, Person>,
    holdings: BTreeMap<HoldingId, Holding>,
    c: &'a TurnConfig,
}

pub fn build(lands: &Arc<Vec<Land>>, founders: &[Founder], c: &TurnConfig) -> RealmState {
    let mut next = 0;
    let de_jure = de_jure_map::build(lands, c.seed, || {
        next += 1;
        next
    });
    let mut d = Draft {
        seed: c.seed,
        next: next + 1,
        houses: vec![],
        people: BTreeMap::new(),
        holdings: BTreeMap::new(),
        c,
    };
    for f in founders {
        d.house(f);
    }
    let sites = d.sites(lands, founders);
    RealmState {
        version: VERSION,
        turn: 0,
        next_id: d.next,
        holdings: d.holdings,
        houses: d.houses.into_iter().map(|h| (h.id, h)).collect(),
        people: d.people,
        lineages: BTreeMap::new(),
        claims: BTreeMap::new(),
        grudges: BTreeMap::new(),
        wars: BTreeMap::new(),
        pacts: BTreeMap::new(),
        pending: BTreeMap::new(),
        artifacts: BTreeMap::new(),
        sites,
        beasts: BTreeMap::new(),
        plots: BTreeMap::new(),
        de_jure,
        seats: BTreeMap::new(),
        companies: BTreeMap::new(),
    }
}

impl<'a> Draft<'a> {
    fn id(&mut self) -> i32 {
        self.next += 1;
        self.next - 1
    }

    fn pick(&self, subject: i32, salt: i32, n: usize) -> i32 {
        dice::pick(self.seed, 0, STEP, subject.into(), salt, n as i32)
    }

    fn coin(&self, turn: i32, subject: i32, salt: i32) -> Sex {
        match dice::roll(self.seed, turn, STEP, subject.into(), salt) < 0.5 {
            true => Sex::Female,
            false => Sex::Male,
        }
    }

    fn house(&mut self, f: &Founder) {
        let cu = self.c.culture(&f.culture);
        let id = HouseId::new(self.id());
        let pick = self.pick(id.v, 1, cu.names.houses.len().max(1));
        let used: BTreeSet<&str> = self.houses.iter().map(|h| h.name_key.as_str()).collect();
        let name_key = cu.names.house_key(pick, &used);
        self.houses.push(House {
            id,
            culture: cu.id.clone(),
            name_key,
            banner_seed: dice::hash(self.seed, id.v, 0, STEP),
            player: false,
            founded_turn: 0,
            ended_turn: 0,
        });
        let mut names = BTreeSet::new();
        if !cu.landed {
            for i in 0..3 {
                let sex = if i % 2 == 0 { Sex::Female } else { Sex::Male };
                self.person(id, -100 - 8 * i, sex, cu, &mut names);
            }
            return;
        }
        let age = 100 + self.pick(id.v, 2, 80);
        let sex = self.coin(0, id.v, 3);
        let ruler = self.person(id, -age, sex, cu, &mut names);
        let other = if sex == Sex::Female { Sex::Male } else { Sex::Female };
        let spouse = self.person(id, -age + 8, other, cu, &mut names);
        for (p, wed) in [(ruler, spouse), (spouse, ruler)] {
            self.people.entry(p).and_modify(|p| p.spouse = Some(wed));
        }
        let (mother, father) = if sex == Sex::Female { (ruler, spouse) } else { (spouse, ruler) };
        for k in 0..1 + self.pick(id.v, 4, 3) {
            let sex = self.coin(k, id.v, 5);
            let child = self.person(id, -(age - 80 - 12 * k).max(4), sex, cu, &mut names);
            self.people.entry(child).and_modify(|p| {
                p.mother = Some(mother);
                p.father = Some(father);
            });
        }
        let holding = Holding {
            id: HoldingId::new(self.id()),
            rank: Rank::Barony,
            lands: vec![f.seat],
            liege: None,
            holder: Some(ruler),
            culture: cu.id.clone(),
            opinion: 0,
            low_seasons: 0,
            tithe_rate_permille: 0,
            legitimacy: 100,
            chartered: false,
            outgrow_seasons: 0,
        };
        self.holdings.insert(holding.id, holding);
    }

    /// A founding member, named apart from the rest of the house (`names` so far).
    fn person(
        &mut self,
        house: HouseId,
        born_turn: i32,
        sex: Sex,
        cu: &'a Culture,
        names: &mut BTreeSet<&'a str>,
    ) -> PersonId {
        let id = PersonId::new(self.id());
        let total = cu.total_weight();
        let leanings = if total > 0 { 0..2 } else { 0..0 };
        let traits = leanings.filter_map(|i| cu.trait_at(self.pick(id.v, 10 + i, total as usize))).collect();
        let pick = self.pick(id.v, 12, cu.names.given.len().max(1));
        let given = cu.names.given_free(pick, names, |_| false);
        names.insert(given);
        let person = Person {
            id,
            house,
            given: given.to_string(),
            ordinal: 1,
            born_turn,
            died_turn: 0,
            sex,
            mother: None,
            father: None,
            spouse: None,
            traits,
            deeds: vec![],
            epithet_key: None,
        };
        self.people.insert(id, person);
        id
    }

    /// The sites standing at genesis: seats (and their mines), then the orders' houses on lands no seat took.
    fn sites(&mut self, lands: &Arc<Vec<Land>>, founders: &[Founder]) -> BTreeMap<SiteId, Site> {
        let geo = Geo::of(lands);
        let mut out = BTreeMap::new();
        let mut seated = BTreeSet::new();
        let houses: Vec<(HouseId, &Culture)> = self.houses.iter().map(|h| (h.id, self.c.culture(&h.culture))).collect();
        let mut plans = vec![];
        for ((house, cu), f) in houses.iter().zip(founders) {
            if !cu.landed || f.seat == LandId::NONE {
                continue;
            }
            seated.insert(f.seat);
            let land = geo.land(f.seat);
            let slot = ground::best_slot(cu, land, |_, _| true);
            let feature = slot.and_then(|s| s.feature);
            let plan = |kind, slot| Plan::new(kind, land.id, slot, feature, cu.id.clone(), Some(*house));
            plans.push(plan(SiteKind::Seat, slot.map(|s| s.index)));
            if feature.is_some_and(|i| land.feature(i).kind == FeatureKind::Ore) {
                plans.push(plan(SiteKind::Mine, None));
            }
        }
        for (house, cu) in houses.iter().filter(|(_, cu)| !cu.landed) {
            let open = lands.iter().filter(|l| !seated.contains(&l.id));
            if let Some((land, slot)) = ground::best_site(cu, open, |_, _| true) {
                seated.insert(land.id);
                let (kind, index) = (SiteKind::OrderHouse, Some(slot.index));
                plans.push(Plan::new(kind, land.id, index, slot.feature, cu.id.clone(), Some(*house)));
            }
        }
        for p in plans {
            let id = SiteId::new(self.id());
            out.insert(id, p.make(id, Cause::GENESIS));
        }
        out
    }
}

/// The world at genesis: a town on each held seat at half its land's capacity, and seeded ties.
pub fn world(lands: &Arc<Vec<Land>>, s: &RealmState, c: &TurnConfig) -> WorldView {
    let geo = Geo::of(lands);
    let held = s.holdings.values().flat_map(|h| &h.lands);
    let towns = (1..).zip(held).map(|(id, l)| {
        let pop = (geo.land(*l).capacity / 2).max(4);
        towns::town(TownId::new(id), *l, pop, 2_000 * i64::from(pop), 950)
    });
    let towns = towns.collect();
    let (ties, fought, shocks, orders) = (vec![], vec![], vec![], vec![]);
    let mut w = WorldView { lands: lands.clone(), towns, ties, fought, shocks, orders, companies: vec![], deeds: vec![], gifts: vec![] };
    w.ties = towns::ties(&[], &w, s, c, &geo, -1);
    w
}
