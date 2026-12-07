//! Read-only lookups over one frozen state and world: who holds what, who is whose vassal and child, which towns lie
//! where, and realm power (memoised). Every list is in id order.

use super::calc::geo::Geo;
use super::calc::power;
use super::calc::sites::Sites;
use super::config::TurnConfig;
use super::ids::{CultureId, HoldingId, HouseId, LandId, PersonId};
use super::model::{Holding, House, Lineage, Person, RealmState};
use super::people::Culture;
use super::relations::Relations;
use super::world::{TownView, WorldView};
use std::cell::{OnceCell, RefCell};
use std::collections::{BTreeMap, BTreeSet};
use std::rc::Rc;

type Memo<K, V> = RefCell<BTreeMap<K, V>>;

pub struct Index<'a> {
    pub s: &'a RealmState,
    pub w: &'a WorldView,
    pub geo: &'a Geo,
    pub c: &'a TurnConfig,
    vassals: BTreeMap<HoldingId, Vec<&'a Holding>>,
    held_by: BTreeMap<PersonId, Vec<&'a Holding>>,
    barony: BTreeMap<LandId, &'a Holding>,
    children: BTreeMap<PersonId, Vec<&'a Person>>,
    towns: BTreeMap<LandId, Vec<&'a TownView>>,
    members: BTreeMap<HouseId, Vec<&'a Person>>,
    seated: BTreeSet<PersonId>,
    tops: Vec<&'a Holding>,
    realms: OnceCell<BTreeMap<HouseId, Vec<&'a Holding>>>,
    relations: OnceCell<Relations>,
    sites: OnceCell<Sites<'a>>,
    power: Memo<HoldingId, i64>,
    own: Memo<HoldingId, i64>,
    lands: Memo<HoldingId, Rc<[LandId]>>,
    seats: Memo<HoldingId, LandId>,
    realm_house: Memo<LandId, Option<HouseId>>,
}

/// The remembered value, or the one computed now. `make` may itself remember others.
fn memo<K: Ord + Copy, V: Clone>(m: &Memo<K, V>, k: K, make: impl FnOnce() -> V) -> V {
    if let Some(v) = m.borrow().get(&k) {
        return v.clone();
    }
    let v = make();
    m.borrow_mut().insert(k, v.clone());
    v
}

impl<'a> Index<'a> {
    pub fn new(s: &'a RealmState, w: &'a WorldView, geo: &'a Geo, c: &'a TurnConfig) -> Self {
        let mut vassals: BTreeMap<HoldingId, Vec<&Holding>> = BTreeMap::new();
        let mut held_by: BTreeMap<PersonId, Vec<&Holding>> = BTreeMap::new();
        let mut barony = BTreeMap::new();
        for h in s.holdings.values() {
            if let Some(l) = h.liege {
                vassals.entry(l).or_default().push(h);
            }
            if let Some(p) = h.holder {
                held_by.entry(p).or_default().push(h);
            }
            barony.extend(h.lands.iter().map(|l| (*l, h)));
        }
        let mut children: BTreeMap<PersonId, Vec<&Person>> = BTreeMap::new();
        let mut members: BTreeMap<HouseId, Vec<&Person>> = BTreeMap::new();
        for p in s.people.values() {
            if p.alive() {
                members.entry(p.house).or_default().push(p);
            }
            for parent in [p.mother, p.father].into_iter().flatten() {
                children.entry(parent).or_default().push(p);
            }
        }
        for l in children.values_mut() {
            l.sort_by_key(|p| p.eldest());
        }
        let mut towns: BTreeMap<LandId, Vec<&TownView>> = BTreeMap::new();
        for t in &w.towns {
            towns.entry(t.land).or_default().push(t);
        }
        Index {
            s,
            w,
            geo,
            c,
            vassals,
            held_by,
            barony,
            children,
            towns,
            members,
            seated: s.seats.values().map(|x| x.person).collect(),
            tops: s.holdings.values().filter(|h| h.liege.is_none()).collect(),
            realms: OnceCell::new(),
            relations: OnceCell::new(),
            sites: OnceCell::new(),
            power: Memo::default(),
            own: Memo::default(),
            lands: Memo::default(),
            seats: Memo::default(),
            realm_house: Memo::default(),
        }
    }

    /// Whether a player's character stands for this person (docs/plans/ck3-layer.md).
    pub fn seated(&self, p: PersonId) -> bool {
        self.seated.contains(&p)
    }

    pub(super) fn relations(&self) -> &Relations {
        self.relations.get_or_init(|| Relations::new(self))
    }

    pub fn sites(&self) -> &Sites<'a> {
        self.sites.get_or_init(|| Sites::new(&self.s.sites))
    }

    // Plain lookups.

    pub fn turn(&self) -> i32 {
        self.s.turn
    }

    pub fn holding(&self, id: HoldingId) -> Option<&'a Holding> {
        self.s.holdings.get(&id)
    }

    /// A holding's liege.
    pub fn liege(&self, h: &Holding) -> Option<&'a Holding> {
        h.liege.and_then(|l| self.holding(l))
    }

    /// A living or recently dead person; None once folded into the lineage.
    pub fn person(&self, id: PersonId) -> Option<&'a Person> {
        self.s.people.get(&id)
    }

    /// A living person.
    pub fn living(&self, id: PersonId) -> Option<&'a Person> {
        self.person(id).filter(|p| p.alive())
    }

    /// The person who holds a title, living or not.
    pub fn holder(&self, h: &Holding) -> Option<&'a Person> {
        h.holder.and_then(|p| self.person(p))
    }

    /// A house; none is ever removed.
    pub fn house(&self, id: HouseId) -> &'a House {
        &self.s.houses[&id]
    }

    pub fn culture(&self, id: &CultureId) -> &'a Culture {
        self.c.culture(id)
    }

    pub fn culture_of(&self, h: HouseId) -> &'a Culture {
        self.culture(&self.house(h).culture)
    }

    pub fn vassals(&self, h: &Holding) -> &[&'a Holding] {
        self.vassals.get(&h.id).map_or(&[], Vec::as_slice)
    }

    pub fn held_by(&self, p: PersonId) -> &[&'a Holding] {
        self.held_by.get(&p).map_or(&[], Vec::as_slice)
    }

    /// Whether a person holds any title.
    pub fn titled(&self, p: PersonId) -> bool {
        !self.held_by(p).is_empty()
    }

    /// The highest title a person holds.
    pub fn primary(&self, p: PersonId) -> Option<&'a Holding> {
        self.held_by(p).iter().copied().min_by_key(|h| h.precedence())
    }

    pub fn barony(&self, land: LandId) -> Option<&'a Holding> {
        self.barony.get(&land).copied()
    }

    /// Eldest first.
    pub fn children(&self, p: PersonId) -> &[&'a Person] {
        self.children.get(&p).map_or(&[], Vec::as_slice)
    }

    pub fn towns(&self, land: LandId) -> &[&'a TownView] {
        self.towns.get(&land).map_or(&[], Vec::as_slice)
    }

    /// A house's living members.
    pub fn members(&self, h: HouseId) -> &[&'a Person] {
        self.members.get(&h).map_or(&[], Vec::as_slice)
    }

    pub fn adult(&self, p: &Person) -> bool {
        p.age(self.turn()) >= self.c.tuning.adult_turns
    }

    /// A house's living adults who hold no title.
    pub fn untitled(&self, h: HouseId) -> impl Iterator<Item = &'a Person> + '_ {
        self.members(h).iter().copied().filter(|p| self.adult(p) && !self.titled(p.id))
    }

    pub fn house_of(&self, h: &Holding) -> Option<HouseId> {
        self.holder(h).map(|p| p.house)
    }

    pub fn top<'b>(&self, h: &'b Holding) -> &'b Holding
    where
        'a: 'b,
    {
        let mut x = h;
        while let Some(l) = x.liege {
            x = &self.s.holdings[&l];
        }
        x
    }

    /// Independent holdings.
    pub fn tops(&self) -> &[&'a Holding] {
        &self.tops
    }

    /// A house's independent holdings, highest rank first.
    pub fn realms(&self, house: HouseId) -> &[&'a Holding] {
        let realms = self.realms.get_or_init(|| {
            let mut m: BTreeMap<HouseId, Vec<&Holding>> = BTreeMap::new();
            for t in &self.tops {
                if let Some(h) = self.house_of(t) {
                    m.entry(h).or_default().push(t);
                }
            }
            for l in m.values_mut() {
                l.sort_by_key(|h| h.precedence());
            }
            m
        });
        realms.get(&house).map_or(&[], Vec::as_slice)
    }

    pub fn realm(&self, house: HouseId) -> Option<&'a Holding> {
        self.realms(house).first().copied()
    }

    /// The house whose realm this land lies in.
    pub fn realm_house(&self, land: LandId) -> Option<HouseId> {
        memo(&self.realm_house, land, || self.barony(land).and_then(|b| self.house_of(self.top(b))))
    }

    /// Every land under a holding, sorted.
    pub fn lands(&self, h: &Holding) -> Rc<[LandId]> {
        memo(&self.lands, h.id, || {
            let mut out = h.lands.clone();
            for v in self.vassals(h) {
                out.extend_from_slice(&self.lands(v));
            }
            out.sort();
            out.into()
        })
    }

    /// The seat: the most peopled land among those its holder holds directly, else among all its lands.
    pub fn seat(&self, h: &Holding) -> LandId {
        match h.lands.first() {
            Some(l) => *l,
            None => memo(&self.seats, h.id, || self.find_seat(h)),
        }
    }

    fn find_seat(&self, h: &Holding) -> LandId {
        let mut best = LandId::NONE;
        let mut best_pop = -1;
        let mut best_own = false;
        for l in self.lands(h).iter() {
            let own = self.barony(*l).and_then(|b| b.holder) == h.holder;
            let pop = self.towns(*l).iter().map(|t| t.population).sum();
            if (own && !best_own) || (own == best_own && pop > best_pop) {
                best = *l;
                best_pop = pop;
                best_own = own;
            }
        }
        best
    }

    pub fn seat_town(&self, h: &Holding) -> Option<&'a TownView> {
        self.towns(self.seat(h)).iter().copied().max_by_key(|t| (t.population, std::cmp::Reverse(t.id)))
    }

    /// The town at the seat of a house's realm.
    pub fn home_town(&self, house: HouseId) -> Option<&'a TownView> {
        self.realm(house).and_then(|r| self.seat_town(r))
    }

    fn levied(&self, land: LandId, cu: &Culture) -> i64 {
        self.towns(land).iter().map(|t| power::levy(t, cu)).sum()
    }

    /// P_r = Σ own towns' levy + Σ vassals λ·e(h)·P_v. A title its holder also holds is loyal (λ = 1) but still far.
    pub fn power(&self, h: &Holding) -> i64 {
        memo(&self.power, h.id, || {
            let cu = self.culture(&h.culture);
            let own: i64 = h.lands.iter().map(|l| self.levied(*l, cu)).sum();
            let seat = self.seat(h);
            let sworn = self.vassals(h).iter().map(|v| {
                let opinion = if v.holder == h.holder { 100 } else { v.opinion };
                power::vassal_share(self.power(v), opinion, self.geo.hops(seat, self.seat(v)))
            });
            own + sworn.sum::<i64>()
        })
    }

    /// A house's realm's power; 0 for the landless.
    pub fn realm_power(&self, house: HouseId) -> i64 {
        self.realm(house).map_or(0, |r| self.power(r))
    }

    /// P_own: the towns its holder holds directly, down the demesne.
    pub fn own(&self, h: &Holding) -> i64 {
        memo(&self.own, h.id, || {
            let cu = self.culture(&h.culture);
            let here: i64 = h.lands.iter().map(|l| self.levied(*l, cu)).sum();
            let demesne = self.vassals(h).iter().filter(|v| v.holder == h.holder);
            here + demesne.map(|v| self.own(v)).sum::<i64>()
        })
    }

    /// Full levy of every town under a holding (no loyalty discount): what a war starts with.
    pub fn levy(&self, h: &Holding) -> i64 {
        let each = |l: &LandId| {
            let cu = self.culture(self.barony(*l).map_or(&h.culture, |b| &b.culture));
            self.levied(*l, cu)
        };
        self.lands(h).iter().map(each).sum()
    }

    /// A house's realm's full levy; 0 for the landless.
    pub fn realm_levy(&self, house: HouseId) -> i64 {
        self.realm(house).map_or(0, |r| self.levy(r))
    }

    /// A person's known parents, father first; a lineage keeps one.
    fn parents(&self, id: PersonId) -> Vec<PersonId> {
        match self.person(id) {
            Some(p) => [p.father, p.mother].into_iter().flatten().collect(),
            None => self.s.lineages.get(&id).and_then(|l: &Lineage| l.parent).into_iter().collect(),
        }
    }

    /// Too close to wed: one house, parent and child, grandparent and grandchild, or children of a shared parent.
    pub fn close_kin(&self, a: &Person, b: &Person) -> bool {
        if a.house == b.house {
            return true;
        }
        let (pa, pb) = (self.parents(a.id), self.parents(b.id));
        if pa.contains(&b.id) || pb.contains(&a.id) || pa.iter().any(|p| pb.contains(p)) {
            return true;
        }
        pa.iter().any(|p| self.parents(*p).contains(&b.id)) || pb.iter().any(|p| self.parents(*p).contains(&a.id))
    }

    /// The house's ruler: the holder of its realm, else its eldest living adult.
    pub fn ruler(&self, h: HouseId) -> Option<&'a Person> {
        self.realm(h).and_then(|r| self.holder(r)).or_else(|| {
            self.members(h).iter().copied().filter(|p| self.adult(p)).min_by_key(|p| p.eldest())
        })
    }

    /// The ruler's id.
    pub fn ruler_id(&self, h: HouseId) -> Option<PersonId> {
        self.ruler(h).map(|p| p.id)
    }
}
