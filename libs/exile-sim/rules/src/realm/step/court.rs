//! The last step: players in the realm records (docs/plans/ck3-layer.md). The game reports its companies each season;
//! this step gives each a house and each character a person in it, moves characters who changed company, hands a
//! house's titles on by its law (to its leader, or to a named heir or its eldest when the holder is gone), retires the
//! seats of characters who left the game (#2317), ends houses whose company disbanded, and charters a free barony on
//! wild land where a company's seat town stands. Then it reads the orders only players give: fabricate a claim, scheme
//! a murder, steal an heirloom, abduct an heir, each with the motives an NPC's plot needs, expose a plot on the house
//! that has signed, and swear an oath. It runs last, so in a world without players no other step's salt or ids move.

use super::ctx::{Ctx, sal};
use super::{claims, plots, tithe};
use crate::dice;
use crate::realm::event::{Cause, Event, Why};
use crate::realm::ids::{ArtifactId, CultureId, HoldingId, HouseId, LandId, PersonId, PlotId};
use crate::realm::index::Index;
use crate::realm::model::{CompanyHouse, Holding, House, Method, Motive, Person, Plot, PlotKind, Rank, Seat};
use crate::realm::world::{CompanyLaw, CompanyView, OrderKind};
use std::collections::{BTreeMap, BTreeSet};

/// A character comes into the records this many seasons past coming of age.
const SEATED_PAST_ADULT: i32 = 8;
/// A sworn realm's opinion of its new liege, as an NPC barony's oath gives (unrest).
const OATH_OPINION: i32 = 20;
/// A grantee's opinion of the liege who granted it land.
pub(super) const GRANT_OPINION: i32 = 50;

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let mut house: BTreeMap<String, HouseId> = BTreeMap::new();
    for c in ix.s.companies.values().filter(|c| ix.house(c.house).living()) {
        house.insert(c.company.clone(), c.house);
    }
    let mut seat: BTreeMap<String, PersonId> = ix.s.seats.values().map(|s| (s.character.clone(), s.person)).collect();
    let mut cultures: BTreeMap<HouseId, CultureId> = BTreeMap::new();
    let mut leader: BTreeMap<HouseId, PersonId> = BTreeMap::new();
    let mut seats: BTreeMap<HouseId, LandId> = BTreeMap::new();
    let mut pass = Passing::default();
    let mut raised: Vec<CompanyHouse> = vec![];
    for cv in &ix.w.companies {
        if cv.members.is_empty() || house.contains_key(&cv.company) {
            continue;
        }
        let id = x.new_id();
        let culture = culture(ix, cv);
        let banner_seed = dice::hash(x.c.seed, id, x.turn, x.step as i32);
        let h = House {
            id: HouseId::new(id),
            culture: culture.clone(),
            name_key: "company".into(),
            banner_seed,
            player: true,
            founded_turn: x.turn,
            ended_turn: 0,
        };
        let head = x.head(10, cv.seat.unwrap_or(LandId::NONE), &[], &[h.id.l()]);
        x.emit(head, Event::CompanyRaised { house: h.clone(), company: cv.company.clone() });
        house.insert(cv.company.clone(), h.id);
        cultures.insert(h.id, culture);
        raised.push(CompanyHouse { company: cv.company.clone(), house: h.id });
    }
    let mut done: BTreeSet<&str> = BTreeSet::new();
    for cv in &ix.w.companies {
        let Some(&to) = house.get(&cv.company) else { continue };
        pass.laws.insert(to, cv.law);
        if let Some(l) = cv.seat {
            seats.insert(to, l);
        }
        let at = cv.seat.unwrap_or(LandId::NONE);
        for m in &cv.members {
            if !done.insert(m.character.as_str()) {
                continue;
            }
            let p = match seat.get(&m.character) {
                None => {
                    let p = PersonId::new(x.new_id());
                    let person = Person {
                        id: p,
                        house: to,
                        given: String::new(),
                        ordinal: 1,
                        born_turn: x.turn - x.t.adult_turns - SEATED_PAST_ADULT,
                        died_turn: 0,
                        sex: m.sex,
                        mother: None,
                        father: None,
                        spouse: None,
                        traits: BTreeSet::new(),
                        deeds: vec![],
                        epithet_key: None,
                    };
                    let head = x.head(5, at, &[], &[p.l(), to.l()]);
                    let seat_row = Seat { character: m.character.clone(), person: p };
                    x.emit(head, Event::PlayerSeated { seat: seat_row, person });
                    seat.insert(m.character.clone(), p);
                    p
                }
                Some(&p) => {
                    let Some(was) = ix.person(p).filter(|q| q.alive()) else { continue };
                    if was.house != to {
                        let head = x.head(10, at, &[], &[p.l(), was.house.l(), to.l()]);
                        x.emit(head, Event::HouseJoined { person: p, from: was.house, to });
                    }
                    p
                }
            };
            pass.roster.entry(to).or_default().push(p);
            pass.now.insert(p, to);
            if cv.heir.as_deref() == Some(m.character.as_str()) {
                pass.heirs.insert(to, p);
            }
            if m.leader || !leader.contains_key(&to) {
                leader.insert(to, p);
            }
        }
    }
    let retiring: Vec<Seat> = match ix.w.companies.is_empty() {
        true => vec![],
        false => ix.s.seats.values().filter(|s| !done.contains(s.character.as_str())).cloned().collect(),
    };
    pass.gone = retiring.iter().map(|s| s.person).collect();
    pass.leader = leader.clone();
    titles(x, &pass);
    for seat in retiring {
        let head = x.head(10, LandId::NONE, &[], &[seat.person.l()]);
        x.emit(head, Event::SeatRetired { seat });
    }
    if !ix.w.companies.is_empty() {
        let reported: BTreeSet<&str> = ix.w.companies.iter().map(|c| c.company.as_str()).collect();
        for c in ix.s.companies.values() {
            if reported.contains(c.company.as_str()) || !ix.house(c.house).living() {
                continue;
            }
            let head = x.head(10, LandId::NONE, &[], &[c.house.l()]);
            x.emit(head, Event::HouseEnded { house: c.house });
        }
    }
    charters(x, &leader, &seats, &cultures, raised);
    orders(x, &leader, &seats);
}

/// The culture of the realm the seat stands in, else the first landed people's.
fn culture(ix: &Index, cv: &CompanyView) -> CultureId {
    if let Some(b) = cv.seat.and_then(|l| ix.barony(l)) {
        return b.culture.clone();
    }
    let all = &ix.c.cultures;
    let pick = all.values().find(|c| c.landed).or_else(|| all.values().next()).expect("a people");
    pick.id.clone()
}

/// This season's players' houses as reported: each house's leader, law, named heir (a member), seated members in report
/// order, and where each seated person now stands; `gone` are the seats retiring (#2317).
#[derive(Default)]
struct Passing {
    leader: BTreeMap<HouseId, PersonId>,
    laws: BTreeMap<HouseId, CompanyLaw>,
    heirs: BTreeMap<HouseId, PersonId>,
    roster: BTreeMap<HouseId, Vec<PersonId>>,
    now: BTreeMap<PersonId, HouseId>,
    gone: BTreeSet<PersonId>,
}

impl Passing {
    /// Who takes a title `from` holds, by the law of the house the holder was in: under Leader the leader (whenever
    /// the lead changes); under Heir and Eldest, only once the holder is gone (retired, dead or in another house), the
    /// named heir or the member longest in the records, else the leader.
    fn next(&self, ix: &Index, from: &Person) -> Option<PersonId> {
        let h = from.house;
        let law = self.laws.get(&h).copied().unwrap_or_default();
        let lead = self.leader.get(&h).copied();
        if law == CompanyLaw::Leader {
            return lead;
        }
        let left = self.gone.contains(&from.id) || !from.alive() || self.now.get(&from.id) != Some(&h);
        if !left {
            return None;
        }
        let pick = match law {
            CompanyLaw::Heir => self.heirs.get(&h).copied(),
            _ => self.roster.get(&h).into_iter().flatten().filter_map(|p| ix.person(*p)).filter(|p| p.alive())
                .min_by_key(|p| (p.born_turn, p.id)).map(|p| p.id),
        };
        pick.filter(|p| *p != from.id).or(lead)
    }
}

/// A title held by a player's character passes by the house's law (`Passing::next`).
fn titles(x: &mut Ctx, law: &Passing) {
    let ix = x.ix;
    for h in ix.s.holdings.values() {
        let Some(holder) = h.holder.filter(|p| ix.seated(*p)) else { continue };
        let Some(from) = ix.person(holder) else { continue };
        let Some(to) = law.next(ix, from) else { continue };
        if to == from.id {
            continue;
        }
        let head = x.head(sal(20, h.rank), ix.seat(h), &[], &[to.l(), h.id.l()]);
        x.emit(
            head,
            Event::HeirSucceeded {
                holding: h.id,
                from: Some(from.id),
                from_house: from.house,
                heir: to,
                heir_house: from.house,
                legitimacy: h.legitimacy,
                via_marriage: false,
                house_head: false,
            },
        );
    }
}

/// Wild land under a company's seat town becomes a free barony its leader holds.
fn charters(
    x: &mut Ctx,
    leader: &BTreeMap<HouseId, PersonId>,
    seats: &BTreeMap<HouseId, LandId>,
    cultures: &BTreeMap<HouseId, CultureId>,
    raised: Vec<CompanyHouse>,
) {
    let ix = x.ix;
    let mut links: BTreeMap<String, CompanyHouse> = ix.s.companies.clone();
    links.extend(raised.into_iter().map(|c| (c.company.clone(), c)));
    let mut taken = BTreeSet::new();
    for c in links.values() {
        let (Some(&land), Some(&p)) = (seats.get(&c.house), leader.get(&c.house)) else { continue };
        if ix.barony(land).is_some() || !taken.insert(land) || !ix.w.lands.iter().any(|l| l.id == land) {
            continue;
        }
        let culture = cultures.get(&c.house).cloned().unwrap_or_else(|| ix.house(c.house).culture.clone());
        let barony = Holding {
            id: HoldingId::new(x.new_id()),
            rank: Rank::Barony,
            lands: vec![land],
            liege: None,
            holder: Some(p),
            culture,
            opinion: 0,
            low_seasons: 0,
            tithe_rate_permille: 0,
            legitimacy: 100,
            chartered: true,
            outgrow_seasons: 0,
        };
        let head = x.head(sal(30, Rank::Barony), land, &[], &[p.l(), c.house.l()]);
        x.emit(head, Event::Chartered { barony });
    }
}

// --- orders only players give ---

fn orders(x: &mut Ctx, leader: &BTreeMap<HouseId, PersonId>, seats: &BTreeMap<HouseId, LandId>) {
    let ix = x.ix;
    let mut once = BTreeSet::new();
    for o in &ix.w.orders {
        let h = ix.s.houses.get(&o.house);
        if !h.is_some_and(|h| h.living() && h.player) || !once.insert((o.house, o.kind as i32)) {
            continue;
        }
        match o.kind {
            OrderKind::Fabricate => fabricate(x, o.house, HoldingId::new(o.target), seats.get(&o.house).copied()),
            OrderKind::Scheme => scheme(x, o.house, plotter(ix, o.house, leader), PersonId::new(o.target)),
            OrderKind::Steal => steal(x, o.house, plotter(ix, o.house, leader), ArtifactId::new(o.target)),
            OrderKind::Swear => swear(x, o.house, HoldingId::new(o.target), seats.get(&o.house).copied(), leader),
            OrderKind::Abduct => abduct(x, o.house, plotter(ix, o.house, leader), PersonId::new(o.target)),
            OrderKind::Expose => expose(x, o.house, PlotId::new(o.target)),
            _ => {}
        }
    }
}

fn plotter<'a>(ix: &Index<'a>, h: HouseId, leader: &BTreeMap<HouseId, PersonId>) -> Option<&'a Person> {
    let who = match leader.get(&h) {
        Some(p) => ix.person(*p),
        None => ix.ruler(h),
    };
    who.filter(|q| q.alive() && !ix.s.plots.values().any(|pl| pl.plotter == q.id && !pl.struck()))
}

/// A forged claim on a holding in reach of the house's seat, by the rule every house follows (`claims::forge`).
fn fabricate(x: &mut Ctx, h: HouseId, on: HoldingId, company_seat: Option<LandId>) {
    let ix = x.ix;
    let Some(g) = ix.holding(on) else { return };
    let Some(home) = ix.realm(h).map(|r| ix.seat(r)).or(company_seat) else { return };
    if claims::forgeable(x, h, g, home) {
        claims::forge(x, h, g);
    }
}

/// An oath (C3, #2311): a house with a free realm swears it to a greater realm within reach of its seat; a landless house
/// swears to the realm its seat town stands in, and that realm's ruler, if no player, grants it the barony under the
/// town when the ruler holds that barony directly and it is not the realm's seat. A liege takes any oath from a house it
/// is not at war with.
fn swear(x: &mut Ctx, h: HouseId, to: HoldingId, company_seat: Option<LandId>, leader: &BTreeMap<HouseId, PersonId>) {
    let ix = x.ix;
    let Some(n) = ix.holding(to).filter(|n| n.liege.is_none()) else { return };
    let Some(nh) = ix.house_of(n).filter(|nh| *nh != h && !ix.at_war(h, *nh)) else { return };
    if let Some(b) = ix.realm(h) {
        if b.rank >= n.rank || ix.geo.hops(ix.seat(b), ix.seat(n)) > x.t.reach_hops {
            return;
        }
        let head = x.head(sal(35, b.rank), ix.seat(b), &[], &[h.l(), b.id.l(), n.id.l()]);
        let rate = tithe::rate_for(ix, n, ix.culture(&b.culture));
        x.emit(head, Event::SworeFealty { vassal: b.id, liege: n.id, opinion: OATH_OPINION, rate });
        return;
    }
    let (Some(&p), Some(g)) = (leader.get(&h), company_seat.and_then(|l| ix.barony(l))) else { return };
    if x.player(nh) || g.liege.is_none() || ix.top(g).id != n.id {
        return;
    }
    if g.holder != n.holder || g.lands.contains(&ix.seat(n)) {
        return;
    }
    let head = x.head(sal(30, g.rank), ix.seat(g), &[], &[p.l(), g.id.l()]);
    let rate = tithe::rate_for(ix, n, ix.culture(&g.culture));
    let why = Why::Granted;
    let event = Event::HoldingChangedHands {
        holding: g.id,
        holder: Some(p),
        liege: g.liege,
        opinion: GRANT_OPINION,
        rate,
        legitimacy: 100,
        why,
    };
    x.emit(head, event);
}

/// A murder plot, for a claim the house holds on one of the victim's titles or a hot grudge on the victim's house.
fn scheme(x: &mut Ctx, h: HouseId, plotter: Option<&Person>, victim: PersonId) {
    let ix = x.ix;
    let (Some(plotter), Some(v)) = (plotter, ix.person(victim)) else { return };
    if !v.alive() || v.house == h || !ix.house(v.house).living() {
        return;
    }
    if ix.s.plots.values().any(|p| p.victim == Some(victim)) {
        return;
    }
    let held = ix.held_by(victim);
    let claim = ix.s.claims.values().find(|c| c.house == h && held.iter().any(|t| t.id == c.on));
    let (motive, why) = match claim {
        Some(c) => (Motive::Claim, c.cause),
        None => match hot(ix, h, v.house) {
            Some(cause) => (Motive::Grudge, cause),
            None => return,
        },
    };
    let ways = [Method::Blades, Method::Poison, Method::Knife];
    let method = ways[x.pick(h.l(), 2, ways.len())];
    hatch(x, plotter, h, v.house, PlotKind::Murder, method, motive, (Some(victim), None), why);
}

/// A theft of an heirloom the house's forebear made, or one held by a house it bears a hot grudge.
fn steal(x: &mut Ctx, h: HouseId, plotter: Option<&Person>, prize: ArtifactId) {
    let ix = x.ix;
    let (Some(plotter), Some(a)) = (plotter, ix.s.artifacts.get(&prize)) else { return };
    let Some(from) = a.holder.filter(|f| *f != h) else { return };
    if !ix.house(from).living() || ix.s.plots.values().any(|p| p.prize == Some(prize)) {
        return;
    }
    let forebear = match ix.person(a.maker) {
        Some(m) => m.house == h,
        None => ix.s.lineages.get(&a.maker).is_some_and(|l| l.house == h),
    };
    let why = match forebear {
        true => Some(a.life.first().copied().unwrap_or(Cause::GENESIS)),
        false => hot(ix, h, from),
    };
    let Some(why) = why else { return };
    let motive = if forebear { Motive::Heirloom } else { Motive::Grudge };
    hatch(x, plotter, h, from, PlotKind::Theft, Method::Hand, motive, (None, Some(prize)), why);
}

/// An heir taken to be raised as a ward in the house (#2315): a living child of a titled person of an NPC house,
/// holding nothing and seated by no player, for a claim the house holds on one of the parent's titles (father's first)
/// or a hot grudge on the heir's house. Struck, the heir joins the house; found, a hot grudge follows.
fn abduct(x: &mut Ctx, h: HouseId, plotter: Option<&Person>, heir: PersonId) {
    let ix = x.ix;
    let (Some(plotter), Some(v)) = (plotter, ix.person(heir)) else { return };
    if !v.alive() || v.house == h || ix.seated(heir) {
        return;
    }
    let from = ix.house(v.house);
    if !from.living() || from.player || ix.titled(heir) {
        return;
    }
    if ix.s.plots.values().any(|p| p.victim == Some(heir)) {
        return;
    }
    let parents: Vec<HoldingId> =
        [v.father, v.mother].into_iter().flatten().flat_map(|q| ix.held_by(q)).map(|t| t.id).collect();
    if parents.is_empty() {
        return;
    }
    let claim = ix.s.claims.values().find(|c| c.house == h && parents.contains(&c.on));
    let (motive, why) = match claim {
        Some(c) => (Motive::Claim, c.cause),
        None => match hot(ix, h, v.house) {
            Some(cause) => (Motive::Grudge, cause),
            None => return,
        },
    };
    let ways = [Method::Blades, Method::Knife];
    let method = ways[x.pick(h.l(), 3, ways.len())];
    hatch(x, plotter, h, v.house, PlotKind::Abduct, method, motive, (Some(heir), None), why);
}

/// A plot on the house that has signed, followed up (#2315): the sign is the motive, and the deed brings the plot to
/// light as finding it would, with the grudge that follows. Not one already found, abandoned or struck this season.
fn expose(x: &mut Ctx, h: HouseId, id: PlotId) {
    let ix = x.ix;
    let Some(p) = ix.s.plots.get(&id) else { return };
    let Some(sign) = p.sign.filter(|_| p.against == h && !p.struck()) else { return };
    let over = x.prior.iter().any(|e| match e.what {
        Event::PlotFound { plot, .. } | Event::PlotAbandoned { plot } | Event::PlotStruck { plot } => plot == id,
        _ => false,
    });
    if !over {
        plots::found(x, p, sign.exposure());
    }
}

/// The cause of the hottest grudge the house bears `against` (the eldest among equals), if hot enough for a plot.
fn hot(ix: &Index, h: HouseId, against: HouseId) -> Option<Cause> {
    let mut best: Option<(i32, Cause)> = None;
    for g in ix.s.grudges.values().filter(|g| g.holder == h && g.against == against && g.heat >= plots::GRUDGE_HEAT) {
        if best.is_none_or(|(heat, _)| g.heat > heat) {
            best = Some((g.heat, g.cause));
        }
    }
    best.map(|(_, c)| c)
}

#[allow(clippy::too_many_arguments)]
fn hatch(
    x: &mut Ctx,
    plotter: &Person,
    h: HouseId,
    against: HouseId,
    kind: PlotKind,
    method: Method,
    motive: Motive,
    (victim, prize): (Option<PersonId>, Option<ArtifactId>),
    why: Cause,
) {
    let ripe = x.turn + plots::RIPE_MIN + x.pick(plotter.id.l(), 6, plots::RIPE_SPREAD) as i32;
    let plot = Plot {
        id: PlotId::new(x.new_id()),
        kind,
        method,
        motive,
        plotter: plotter.id,
        house: h,
        against,
        victim,
        prize,
        start_turn: x.turn,
        ripe_turn: ripe,
        sign: None,
        sign_turn: 0,
        struck_turn: 0,
        cause: why,
    };
    let head = x.head(0, plots::home(x.ix, against), &[why], &[plotter.id.l(), against.l()]);
    x.emit(head, Event::PlotHatched { plot });
}
