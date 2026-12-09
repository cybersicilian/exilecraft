//! One step's view of the season: the frozen state's index, the config, an id counter continuing from `next_id`, the
//! events earlier steps emitted this turn, and the step's own output.

use super::{Purses, Step};
use crate::dice;
use crate::realm::config::{TurnConfig, Tuning};
use crate::realm::event::{Cause, Event, Head, RealmEvent};
use crate::realm::ids::{GrudgeId, HoldingId, HouseId, LandId, PersonId, SiteId};
use crate::realm::index::Index;
use crate::realm::model::{Claim, ClaimKind, Grudge, GrudgeTag, Plan, Rank, Site};
use crate::realm::people::Culture;
use crate::realm::world::{OrderKind, PlayerOrder, TownView};
use std::collections::{BTreeMap, BTreeSet};

pub struct Ctx<'i, 'a> {
    pub ix: &'i Index<'a>,
    pub step: Step,
    pub turn: i32,
    pub c: &'a TurnConfig,
    pub t: &'a Tuning,
    pub prior: &'i [RealmEvent],
    purses: &'i mut Purses,
    out: Vec<RealmEvent>,
    named: BTreeMap<HouseId, Vec<(String, i32)>>,
    /// Sites this step made, which the frozen index has not seen.
    made: Vec<Site>,
    /// Sites [`Ctx::place`] reserved, keyed by the head that will make them.
    due: BTreeMap<i64, (SiteId, Plan)>,
    next: i64,
}

/// Salience for an event about a holding of this rank: base + 10·rank.
pub fn sal(base: i32, r: Rank) -> i32 {
    base + 10 * r as i32
}

impl<'i, 'a> Ctx<'i, 'a> {
    /// `next` is the first free id: the frozen state's, or past the ids earlier steps used on news alone. `purses` is
    /// the season's, shared by every step.
    pub fn new(ix: &'i Index<'a>, step: Step, prior: &'i [RealmEvent], next: i64, purses: &'i mut Purses) -> Self {
        Ctx {
            ix,
            step,
            turn: ix.turn(),
            c: ix.c,
            t: &ix.c.tuning,
            prior,
            purses,
            out: vec![],
            named: BTreeMap::new(),
            made: vec![],
            due: BTreeMap::new(),
            next: next.max(i64::from(ix.s.next_id)),
        }
    }

    /// The step's events and the first id it left unused.
    pub fn finish(self) -> (Vec<RealmEvent>, i64) {
        (self.out, self.next)
    }

    /// What a town can still pay this season.
    pub fn purse(&self, town: &TownView) -> i64 {
        self.purses.left(town)
    }

    pub fn new_id(&mut self) -> i32 {
        self.take_id() as i32
    }

    fn take_id(&mut self) -> i64 {
        self.next += 1;
        self.next - 1
    }

    /// A head at a land, naming the settlement there; steps that know a closer place re-place it. Nowhere names no
    /// site.
    pub fn head(&mut self, salience: i32, at: LandId, causes: &[Cause], figures: &[i64]) -> Head {
        Head {
            id: self.take_id(),
            turn: self.turn,
            causes: causes.to_vec(),
            at,
            figures: figures.to_vec(),
            salience,
            feature: None,
            site: self.dwelling(at).map(|s| s.id),
        }
    }

    /// Emits an event, and makes the site its head was placed at when that was not yet made.
    pub fn emit(&mut self, head: Head, what: Event) -> Cause {
        let cause = head.cause();
        self.purses.record(&what);
        let due = self.due.remove(&head.id);
        self.out.push(RealmEvent { what, head });
        if let Some((id, plan)) = due {
            self.site(id, plan, cause, 0, &[]);
        }
        cause
    }

    /// The step's events so far.
    pub fn events(&self) -> &[RealmEvent] {
        &self.out
    }

    /// Where the land's events happen, counting sites made earlier this step.
    pub fn dwelling(&self, land: LandId) -> Option<&Site> {
        if land == LandId::NONE {
            return None;
        }
        let new = self.made.iter().rev().find(|s| s.land == land && s.dwelling() == Some(0));
        new.or_else(|| self.ix.sites().dwelling(land))
    }

    /// The settlement that stands on a land.
    pub fn town(&self, land: LandId) -> Option<&Site> {
        self.dwelling(land).filter(|s| s.lived_in())
    }

    /// The site a plan names, counting ones made earlier this step.
    pub fn find(&self, p: &Plan) -> Option<&Site> {
        self.made.iter().find(|s| p.is(s)).or_else(|| self.ix.sites().find(p))
    }

    /// Makes the site `id` names (from [`Ctx::new_id`], so an event can name it before it exists), caused by the event
    /// that made it: quiet (salience 0) when that event is told, louder when the site is the deed itself.
    pub fn site(&mut self, id: SiteId, p: Plan, cause: Cause, salience: i32, figures: &[i64]) {
        let s = p.make(id, cause);
        let head = self.head(salience, p.land, &[cause], figures).at_site(&s);
        self.emit(head, Event::SiteMade { site: s.clone() });
        self.made.push(s);
    }

    /// Makes a site that is the deed itself (a road laid, a camp pitched): its making is the event that made it.
    pub fn deed(&mut self, p: Plan, salience: i32, figures: &[i64]) {
        let head = self.head(salience, p.land, &[], figures);
        let s = p.make(SiteId::new(self.new_id()), head.cause());
        self.emit(head.at_site(&s), Event::SiteMade { site: s.clone() });
        self.made.push(s);
    }

    /// Places a head at the site the plan names: the one there, or a new one whose id is reserved now and which is
    /// made when the event carrying this head is emitted.
    pub fn place(&mut self, p: Plan, h: Head) -> Head {
        if let Some(there) = self.find(&p) {
            return h.at_site(there);
        }
        let id = SiteId::new(self.new_id());
        let h = h.at_new(p.feature, id);
        self.due.insert(h.id, (id, p));
        h
    }

    pub fn roll(&self, subject: i64, salt: i32) -> f64 {
        dice::roll(self.c.seed, self.turn, self.step as i32, subject, salt)
    }

    /// Whether a roll in a thousand comes up under `permille`.
    pub fn chance(&self, subject: i64, salt: i32, permille: i32) -> bool {
        self.roll(subject, salt) * 1000.0 < f64::from(permille)
    }

    pub fn pick(&self, subject: i64, salt: i32, n: usize) -> usize {
        dice::pick(self.c.seed, self.turn, self.step as i32, subject, salt, n as i32) as usize
    }

    /// A given name for someone born or raised into `house` this step, and which bearer of it in the house this is:
    /// never one a living member bears (nor one given earlier this step). A `regnal` name is taken first when one is
    /// free; else a seeded name the house has never borne; else the next bearer of an old one.
    pub fn name(&mut self, cu: &Culture, house: HouseId, subject: i64, regnal: &[String]) -> (String, i32) {
        let pick = self.pick(subject, 8, cu.names.given.len().max(1));
        let s = self.ix.s;
        let here = self.named.entry(house).or_default();
        let mut living: BTreeSet<&str> = self.ix.members(house).iter().map(|p| p.given.as_str()).collect();
        let mut borne: BTreeMap<&str, i32> = BTreeMap::new();
        let people = s.people.values().filter(|p| p.house == house).map(|p| (p.given.as_str(), p.ordinal));
        let long_dead = s.lineages.values().filter(|l| l.house == house).map(|l| (l.given.as_str(), l.ordinal));
        for (given, ordinal) in people.chain(long_dead).chain(here.iter().map(|(g, o)| (g.as_str(), *o))) {
            let n = borne.entry(given).or_insert(ordinal);
            *n = ordinal.max(*n);
        }
        living.extend(here.iter().map(|(g, _)| g.as_str()));
        let given = match regnal.iter().find(|r| !living.contains(r.as_str())) {
            Some(r) => r.clone(),
            None => cu.names.given_free(pick as i32, &living, |g| borne.contains_key(g)).to_string(),
        };
        let name = (given.clone(), borne.get(given.as_str()).copied().unwrap_or(0) + 1);
        here.push(name.clone());
        name
    }

    pub fn player(&self, h: HouseId) -> bool {
        self.ix.house(h).player
    }

    pub fn order(&self, h: HouseId, kind: OrderKind) -> Option<&'a PlayerOrder> {
        self.ix.w.orders.iter().find(|o| o.house == h && o.kind == kind)
    }

    #[allow(clippy::too_many_arguments)]
    pub fn grudge(
        &mut self,
        holder: HouseId,
        against: HouseId,
        tag: GrudgeTag,
        heat: i32,
        wronged: Option<PersonId>,
        cause: Cause,
        at: LandId,
    ) {
        let id = GrudgeId::new(self.new_id());
        let grudge = Grudge { id, holder, against, tag, heat, wronged, since_turn: self.turn, cause };
        let head = self.head(20, at, &[cause], &[holder.l(), against.l()]);
        self.emit(head, Event::GrudgeSworn { grudge });
    }

    /// A claim citing `cause`, or (None) citing the very event that records it.
    pub fn claim(&mut self, house: HouseId, on: HoldingId, kind: ClaimKind, strength: i32, cause: Option<Cause>) -> Cause {
        let at = self.ix.holding(on).map_or(LandId::NONE, |h| self.ix.seat(h));
        let head = self.head(10, at, cause.as_slice(), &[house.l(), on.l()]);
        let cause = cause.unwrap_or(head.cause());
        let claim = Claim { house, on, kind, strength, since_turn: self.turn, cause };
        self.emit(head, Event::ClaimGained { claim })
    }
}
