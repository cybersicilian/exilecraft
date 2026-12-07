//! The ledger as the director reads it: the realm state at the end of a history, the world it ran on and the events
//! it told, with the lookups casting needs. Read only; everything a questline names must resolve here.

use super::refs::Ref;
use crate::realm::calc::geo::Geo;
use crate::realm::config::TurnConfig;
use crate::realm::event::{Event, RealmEvent};
use crate::realm::ids::*;
use crate::realm::index::Index;
use crate::realm::model::{Artifact, Beast, Grudge, Holding, House, Lineage, Person, RealmState, Site, War};
use crate::realm::world::{Land, TownView, WorldView};
use std::collections::{BTreeMap, BTreeSet};

/// The history runs four turns (seasons) a year.
pub const TURNS_A_YEAR: i32 = 4;

pub struct StoryWorld<'a> {
    pub s: &'a RealmState,
    pub w: &'a WorldView,
    pub c: &'a TurnConfig,
    pub ix: Index<'a>,
    history: &'a [RealmEvent],
    events: BTreeMap<i64, &'a RealmEvent>,
    lands: BTreeMap<LandId, &'a Land>,
    towns: BTreeMap<TownId, &'a TownView>,
    holders: BTreeMap<ArtifactId, Vec<HouseId>>,
    last_move: BTreeMap<ArtifactId, &'a RealmEvent>,
    wrongs: Vec<Grudge>,
}

impl<'a> StoryWorld<'a> {
    /// `geo` is `Geo::of(&w.lands)`, kept by the caller as the realm turn keeps it.
    pub fn new(s: &'a RealmState, w: &'a WorldView, geo: &'a Geo, c: &'a TurnConfig, history: &'a [RealmEvent]) -> Self {
        let mut me = StoryWorld {
            s,
            w,
            c,
            ix: Index::new(s, w, geo, c),
            history,
            events: BTreeMap::new(),
            lands: w.lands.iter().map(|l| (l.id, l)).collect(),
            towns: w.towns.iter().map(|t| (t.id, t)).collect(),
            holders: BTreeMap::new(),
            last_move: BTreeMap::new(),
            wrongs: vec![],
        };
        let mut settled = BTreeSet::new();
        let mut sworn = vec![];
        for e in history {
            me.events.insert(e.head.id, e);
            match &e.what {
                Event::GrudgeSworn { grudge } => sworn.push(grudge),
                Event::GrudgeSettled { grudge } => {
                    settled.insert(*grudge);
                }
                Event::ArtifactMade { artifact, .. } => {
                    if let Some(h) = artifact.holder {
                        me.held(artifact.id, h);
                    }
                }
                Event::ArtifactMoved { artifact, to, .. } => {
                    me.last_move.insert(*artifact, e);
                    if let Some(h) = to {
                        me.held(*artifact, *h);
                    }
                }
                _ => {}
            }
        }
        for g in sworn {
            if !settled.contains(&g.id) {
                me.wrongs.push(s.grudges.get(&g.id).unwrap_or(g).clone());
            }
        }
        me
    }

    fn held(&mut self, a: ArtifactId, h: HouseId) {
        let l = self.holders.entry(a).or_default();
        if l.last() != Some(&h) {
            l.push(h);
        }
    }

    pub fn history(&self) -> &'a [RealmEvent] {
        self.history
    }

    pub fn turn(&self) -> i32 {
        self.s.turn
    }

    pub fn seed(&self) -> i64 {
        self.c.seed
    }

    pub fn event(&self, id: i64) -> Option<&'a RealmEvent> {
        self.events.get(&id).copied()
    }

    pub fn land(&self, id: LandId) -> Option<&'a Land> {
        self.lands.get(&id).copied()
    }

    pub fn town(&self, id: TownId) -> Option<&'a TownView> {
        self.towns.get(&id).copied()
    }

    /// The houses that held an artifact, in order, from the events the history told.
    pub fn holders(&self, a: ArtifactId) -> &[HouseId] {
        self.holders.get(&a).map_or(&[], Vec::as_slice)
    }

    /// Every wrong the history swore that was never settled, as it stands now; a faded grudge is still remembered.
    pub fn wrongs(&self) -> &[Grudge] {
        &self.wrongs
    }

    /// The event that last moved an artifact.
    pub fn last_move(&self, a: ArtifactId) -> Option<&'a RealmEvent> {
        self.last_move.get(&a).copied()
    }

    pub fn house(&self, h: HouseId) -> Option<&'a House> {
        self.s.houses.get(&h)
    }

    pub fn living(&self, h: HouseId) -> bool {
        self.house(h).is_some_and(House::living)
    }

    /// A living house's living ruler.
    pub fn ruler(&self, h: HouseId) -> Option<&'a Person> {
        if !self.living(h) {
            return None;
        }
        self.ix.ruler(h).filter(|p| p.alive())
    }

    /// A person still in the realm's list (living or lately dead).
    pub fn person(&self, id: PersonId) -> Option<&'a Person> {
        self.ix.person(id)
    }

    pub fn lineage(&self, id: PersonId) -> Option<&'a Lineage> {
        self.s.lineages.get(&id)
    }

    pub fn house_of(&self, id: PersonId) -> Option<HouseId> {
        self.person(id).map(|p| p.house).or_else(|| self.lineage(id).map(|l| l.house))
    }

    pub fn alive(&self, id: PersonId) -> bool {
        self.person(id).is_some_and(Person::alive)
    }

    /// True when a turn falls within the last `years` of the history.
    pub fn within(&self, turn: i32, years: i32) -> bool {
        turn >= self.s.turn - years * TURNS_A_YEAR
    }

    /// How recent a turn is in this history, 0 (its first season) to 20 (its last).
    pub fn recency(&self, turn: i32) -> i32 {
        if self.s.turn <= 0 { 0 } else { (20 * turn / self.s.turn).clamp(0, 20) }
    }

    /// Where a house sits: its realm's seat, else nowhere.
    pub fn home(&self, h: HouseId) -> LandId {
        self.ix.realm(h).map_or(LandId::NONE, |r| self.ix.seat(r))
    }

    pub fn seat_town(&self, h: HouseId) -> Option<&'a TownView> {
        self.ix.realm(h).and_then(|r| self.ix.seat_town(r))
    }

    /// A house's seat as a land ref, when it is a land of the world.
    pub fn at_house(&self, h: HouseId) -> Option<Ref> {
        self.at_land(self.home(h))
    }

    pub fn at_land(&self, l: LandId) -> Option<Ref> {
        self.lands.contains_key(&l).then(|| Ref::land(l))
    }

    pub fn artifact(&self, id: ArtifactId) -> Option<&'a Artifact> {
        self.s.artifacts.get(&id)
    }

    pub fn war(&self, id: WarId) -> Option<&'a War> {
        self.s.wars.get(&id)
    }

    /// A place the history made, standing or fallen.
    pub fn site(&self, id: SiteId) -> Option<&'a Site> {
        self.s.sites.get(&id)
    }

    pub fn beast(&self, id: BeastId) -> Option<&'a Beast> {
        self.s.beasts.get(&id)
    }

    pub fn realm(&self, h: HouseId) -> Option<&'a Holding> {
        self.ix.realm(h)
    }

    /// True when the ledger holds what the ref points at.
    pub fn resolves(&self, r: &Ref) -> bool {
        match *r {
            Ref::PersonRef { id } => self.house_of(id).is_some(),
            Ref::HouseRef { id } => self.house(id).is_some(),
            Ref::HoldingRef { id } => self.ix.holding(id).is_some(),
            Ref::LandRef { id } => self.lands.contains_key(&id),
            Ref::TownRef { id } => self.towns.contains_key(&id),
            Ref::ArtifactRef { id } => self.artifact(id).is_some(),
            Ref::WarRef { id } => self.war(id).is_some(),
            Ref::SiteRef { id } => self.site(id).is_some(),
            Ref::BeastRef { id } => self.beast(id).is_some(),
        }
    }

    /// True for a living person, house or beast; anything else that resolves is there.
    pub fn alive_ref(&self, r: &Ref) -> bool {
        match *r {
            Ref::PersonRef { id } => self.alive(id),
            Ref::HouseRef { id } => self.living(id),
            Ref::BeastRef { id } => self.beast(id).is_some_and(Beast::alive),
            _ => self.resolves(r),
        }
    }

    /// The land a ref lies in, where it has one.
    pub fn land_of(&self, r: &Ref) -> Option<LandId> {
        let l = match *r {
            Ref::PersonRef { id } => self.house_of(id).map_or(LandId::NONE, |h| self.home(h)),
            Ref::HouseRef { id } => self.home(id),
            Ref::HoldingRef { id } => self.ix.holding(id).map_or(LandId::NONE, |h| self.ix.seat(h)),
            Ref::LandRef { id } => id,
            Ref::TownRef { id } => self.town(id).map_or(LandId::NONE, |t| t.land),
            Ref::ArtifactRef { id } => self.artifact(id).map_or(LandId::NONE, |a| {
                a.lost_at.unwrap_or_else(|| a.holder.map_or(LandId::NONE, |h| self.home(h)))
            }),
            Ref::WarRef { id } => self
                .war(id)
                .and_then(|x| self.ix.holding(x.goal))
                .map_or(LandId::NONE, |h| self.ix.seat(h)),
            Ref::SiteRef { id } => self.site(id).map_or(LandId::NONE, |s| s.land),
            Ref::BeastRef { id } => self.beast(id).map_or(LandId::NONE, |b| b.land),
        };
        self.lands.contains_key(&l).then_some(l)
    }

    /// The land a ref lies in, as a land ref.
    pub fn at(&self, r: &Ref) -> Option<Ref> {
        self.land_of(r).map(Ref::land)
    }
}
