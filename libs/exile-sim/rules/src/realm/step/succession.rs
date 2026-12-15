//! Each title whose holder died passes by the dead holder's people's law (see `heirs`). Passed-over kin keep a claim; an
//! ambitious claimant strong enough contests with a war. A title with no heir goes to the liege, or a reeve's family
//! takes the seat; a higher title with no heir dissolves. A house with nobody left ends; its heirlooms stay in the hall
//! of whoever took its seat, else they are sealed in its vault, else lost.

use super::ctx::{Ctx, sal};
use super::heirs::{self, Pick};
use super::{tithe, vitals, wars};
use crate::realm::calc::ground;
use crate::realm::event::{Cause, Event, Head, Loss, Why};
use crate::realm::ids::{HoldingId, HouseId, LandId, PersonId};
use crate::realm::index::Index;
use crate::realm::model::{Casus, ClaimKind, GrudgeTag, Holding, House, Person, Plan, Rank, Sex, SiteKind};
use crate::realm::people::{SuccessionLaw, TraitTag};
use std::collections::BTreeSet;

#[derive(Default)]
struct Done {
    titles: BTreeSet<HoldingId>,
    dissolved: BTreeSet<HoldingId>,
    busy: BTreeSet<HouseId>,
}

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let mut done = Done::default();
    for h in ix.s.holdings.values() {
        let Some(holder) = h.holder else { continue };
        let dead = ix.person(holder);
        if done.titles.contains(&h.id) || dead.is_some_and(Person::alive) {
            continue;
        }
        match dead {
            Some(d) if ix.culture_of(d.house).law == SuccessionLaw::Partition => partition(x, d, &mut done),
            Some(d) => {
                done.titles.insert(h.id);
                let primary = ix.primary(d.id).is_some_and(|p| p.id == h.id);
                pass(x, h, d, primary, &mut done);
            }
            None => {
                done.titles.insert(h.id);
                vacant(x, h, None, &mut done);
            }
        }
    }
    end_houses(x);
}

/// One title, by law.
fn pass(x: &mut Ctx, h: &Holding, d: &Person, primary: bool, done: &mut Done) {
    match heirs::pick(x.ix, h, d) {
        Some(pick) => succeed(x, h, d, pick, primary, done),
        None => vacant(x, h, Some(d), done),
    }
}

/// The eldest child takes the primary title; the rest go round the younger ones, sworn to the eldest.
fn partition(x: &mut Ctx, d: &Person, done: &mut Done) {
    let ix = x.ix;
    let mut held = ix.held_by(d.id).to_vec();
    held.sort_by_key(|h| h.precedence());
    done.titles.extend(held.iter().map(|h| h.id));
    let primary = held[0];
    let kids = heirs::eligible(ix, ix.children(d.id));
    let Some((eldest, younger)) = kids.split_first() else {
        for h in &held {
            pass(x, h, d, h.id == primary.id, done);
        }
        return;
    };
    succeed(x, primary, d, Pick::by_law(eldest), true, done);
    for (i, h) in held[1..].iter().enumerate() {
        let heir = if younger.is_empty() { eldest } else { younger[i % younger.len()] };
        let demesne = ix.liege(h).and_then(|l| l.holder).is_none_or(|p| p == d.id);
        if heir.id != eldest.id && demesne && h.rank < primary.rank {
            let rate = tithe::rate_for(ix, primary, ix.culture(&h.culture));
            let head = x.head(sal(40, h.rank), ix.seat(h), &[], &[heir.id.l(), h.id.l()]);
            x.emit(head, Event::TitleSplit { holding: h.id, heir: heir.id, liege: primary.id, opinion: 10, rate });
        } else {
            succeed(x, h, d, Pick::by_law(heir), false, done);
        }
    }
}

fn succeed(x: &mut Ctx, h: &Holding, d: &Person, pick: Pick, primary: bool, done: &mut Done) {
    let ix = x.ix;
    let heir = pick.heir;
    let head = x.head(sal(35, h.rank), ix.seat(h), &[], &[heir.id.l(), d.id.l(), h.id.l()]);
    let what = Event::HeirSucceeded {
        holding: h.id,
        from: Some(d.id),
        from_house: d.house,
        heir: heir.id,
        heir_house: heir.house,
        legitimacy: if pick.law { 100 } else { 40 },
        via_marriage: pick.via_marriage,
        house_head: primary,
    };
    let cause = x.emit(head, what);
    if heir.house != d.house && ix.members(d.house).iter().any(|p| ix.adult(p)) {
        x.claim(d.house, h.id, ClaimKind::Blood, 2, Some(cause));
    }
    contest(x, h, heir, cause, &mut done.busy);
}

/// Only an independent title is contested by war: its top after the fold is itself, held by the heir's house, so the
/// war is never moot. A claim on a vassal title waits for `wars` to press it against the realm's house.
fn contest(x: &mut Ctx, h: &Holding, heir: &Person, cause: Cause, busy: &mut BTreeSet<HouseId>) {
    let ix = x.ix;
    if h.liege.is_some() || busy.contains(&heir.house) {
        return;
    }
    let backing = ix.power(ix.top(h));
    let mut best: Option<(i64, HouseId)> = None;
    for c in ix.s.claims.values() {
        if c.on != h.id || c.house == heir.house || busy.contains(&c.house) {
            continue;
        }
        // A claimant whose own ruler is dead is itself mid-succession and may not hold its realm after the fold.
        let Some(ruler) = ix.ruler(c.house).filter(|r| r.alive() && r.has(TraitTag::Ambitious)) else { continue };
        let Some(realm) = ix.realm(ruler.house) else { continue };
        let tied = x.player(c.house) || ix.war_of(c.house).is_some() || ix.allied(c.house, heir.house);
        let power = ix.power(realm);
        if !tied && power * 10 >= backing * 8 && best.is_none_or(|(p, _)| power > p) {
            best = Some((power, c.house));
        }
    }
    let Some((_, claimant)) = best else { return };
    busy.extend([claimant, heir.house]);
    let seat = ix.seat(h);
    let head = x.head(sal(50, h.rank), seat, &[cause], &[claimant.l(), heir.id.l(), h.id.l()]);
    let cause = x.emit(head, Event::Contested { holding: h.id, claimant, heir: heir.id });
    x.grudge(claimant, heir.house, GrudgeTag::DisputedHeir, 40, ix.ruler_id(claimant), cause, seat);
    wars::declare(x, claimant, heir.house, h, Casus::Contest, Some(cause));
}

fn vacant(x: &mut Ctx, h: &Holding, d: Option<&Person>, done: &mut Done) {
    let ix = x.ix;
    let seat = ix.seat(h);
    let liege_holder = ix.liege(h).and_then(|l| l.holder).filter(|p| ix.living(*p).is_some());
    let dead = d.map_or(-1, |d| d.id.l());
    let cause = if liege_holder.is_some() {
        let head = x.head(sal(40, h.rank), seat, &[], &[dead, h.id.l()]);
        let what = Event::HoldingChangedHands {
            holding: h.id,
            holder: liege_holder,
            liege: h.liege,
            opinion: 0,
            rate: h.tithe_rate_permille,
            legitimacy: 60,
            why: Why::LiegeTook,
        };
        x.emit(head, what)
    } else if h.rank == Rank::Barony {
        escheat(x, h, seat, &done.dissolved)
    } else {
        done.dissolved.insert(h.id);
        let head = x.head(sal(50, h.rank), seat, &[], &[h.id.l()]);
        x.emit(head, Event::Dissolved { holding: h.id })
    };
    let Some(d) = d else { return };
    let widowed = d.spouse.and_then(|s| ix.person(s)).map(|s| s.house);
    if let Some(house) = widowed.filter(|o| *o != d.house && ix.house(*o).living()) {
        x.claim(house, h.id, ClaimKind::Marriage, 1, Some(cause));
    }
}

/// A reeve's family takes a masterless seat.
fn escheat(x: &mut Ctx, h: &Holding, seat: LandId, dissolved: &BTreeSet<HoldingId>) -> Cause {
    let subject = h.id.l();
    let id = raise(x, h, seat);
    let head = x.head(sal(40, h.rank), seat, &[], &[id.l(), subject]);
    let what = Event::HoldingChangedHands {
        holding: h.id,
        holder: Some(id),
        liege: h.liege.filter(|l| !dissolved.contains(l)),
        opinion: h.opinion,
        rate: h.tithe_rate_permille,
        legitimacy: 40,
        why: Why::Escheat,
    };
    x.emit(head, what)
}

/// A reeve's family is raised to a house for the barony `h`: the founder, a spouse and a child, so the house does not
/// end with its founder (#1562). The caller hands the barony over.
pub(super) fn raise(x: &mut Ctx, h: &Holding, seat: LandId) -> PersonId {
    let ix = x.ix;
    let subject = h.id.l();
    let cu = ix.culture(&h.culture);
    let pick = x.pick(subject, 3, 1 << 16) as i32;
    let name_key = cu.names.house_key(pick, &house_keys(x));
    let house = House {
        id: HouseId::new(x.new_id()),
        culture: cu.id.clone(),
        name_key,
        banner_seed: x.roll(subject, 4).to_bits() as i64,
        player: false,
        founded_turn: x.turn,
        ended_turn: 0,
    };
    let sex = if x.roll(subject, 5) < 0.5 { Sex::Female } else { Sex::Male };
    let id = PersonId::new(x.new_id());
    let sid = PersonId::new(x.new_id());
    let cid = PersonId::new(x.new_id());
    let (given, _) = x.name(cu, house.id, id.l(), &[]);
    let founder = Person {
        id,
        house: house.id,
        given,
        ordinal: 1,
        born_turn: x.turn - x.t.adult_turns - x.pick(subject, 6, 40) as i32,
        died_turn: 0,
        sex,
        mother: None,
        father: None,
        spouse: Some(sid),
        traits: BTreeSet::from([vitals::rolled(x, cu, subject)]),
        deeds: vec![],
        epithet_key: None,
    };
    let wife = sex == Sex::Male;
    let (given, _) = x.name(cu, house.id, sid.l(), &[]);
    let spouse = Person {
        id: sid,
        house: house.id,
        given,
        ordinal: 1,
        born_turn: x.turn - x.t.adult_turns - x.pick(sid.l(), 6, 40) as i32,
        died_turn: 0,
        sex: if wife { Sex::Female } else { Sex::Male },
        mother: None,
        father: None,
        spouse: Some(id),
        traits: BTreeSet::from([vitals::rolled(x, cu, sid.l())]),
        deeds: vec![],
        epithet_key: None,
    };
    let (mother, father) = if wife { (sid, id) } else { (id, sid) };
    let (given, _) = x.name(cu, house.id, cid.l(), &[]);
    let child = Person {
        id: cid,
        house: house.id,
        given,
        ordinal: 1,
        born_turn: x.turn - 4 - x.pick(cid.l(), 6, 40) as i32,
        died_turn: 0,
        sex: if x.roll(cid.l(), 5) < 0.5 { Sex::Female } else { Sex::Male },
        mother: Some(mother),
        father: Some(father),
        spouse: None,
        traits: BTreeSet::from([vitals::rolled(x, cu, cid.l())]),
        deeds: vec![],
        epithet_key: None,
    };
    let house_id = house.id;
    let head = x.head(40, seat, &[], &[house_id.l(), id.l()]);
    x.emit(head, Event::HouseRaised { house, founder });
    let head = x.head(5, seat, &[], &[sid.l(), house_id.l()]);
    x.emit(head, Event::PersonBorn { person: spouse });
    let head = x.head(5, seat, &[], &[cid.l(), mother.l(), father.l()]);
    x.emit(head, Event::PersonBorn { person: child });
    id
}

/// The houses raised so far this step, with their founders.
fn raised<'x>(x: &'x Ctx) -> impl Iterator<Item = (&'x House, &'x Person)> {
    x.events().iter().filter_map(|e| match &e.what {
        Event::HouseRaised { house, founder } => Some((house, founder)),
        _ => None,
    })
}

/// Every house name in use, ended houses and those raised earlier this step included.
fn house_keys<'x>(x: &'x Ctx) -> BTreeSet<&'x str> {
    let known = x.ix.s.houses.values();
    known.chain(raised(x).map(|(h, _)| h)).map(|h| h.name_key.as_str()).collect()
}

fn end_houses(x: &mut Ctx) {
    let ix = x.ix;
    let raised: BTreeSet<HouseId> = raised(x).map(|(h, _)| h.id).collect();
    let empty = |h: &&House| h.living() && !h.player && ix.members(h.id).is_empty();
    let ending: Vec<&House> = ix.s.houses.values().filter(empty).collect();
    let gone: BTreeSet<HouseId> = ending.iter().map(|h| h.id).collect();
    for h in ending {
        let home = vitals::home(ix, h.id);
        let head = x.head(45, home, &[], &[h.id.l()]);
        let end = x.emit(head, Event::HouseEnded { house: h.id });
        let mut seats: Vec<&Holding> = ix.s.holdings.values().filter(|s| ix.house_of(s) == Some(h.id)).collect();
        seats.sort_by_key(|s| s.precedence());
        let seat_heir = seats.into_iter().find_map(|s| seat_taken_by(x, s.id)).or_else(|| kin_house(ix, h));
        let lives = |k: &HouseId| !gone.contains(k) && (raised.contains(k) || ix.house(*k).living());
        let seat_heir = seat_heir.filter(lives);
        let hoard = hoard(ix, h, home);
        let sealed = hoard != LandId::NONE && seat_heir.is_none();
        for a in ix.s.artifacts.values().filter(|a| a.holder == Some(h.id)) {
            let mut head = x.head(40, if sealed { hoard } else { home }, &[end], &[a.id.l()]);
            if sealed {
                head = vault(x, h, hoard, head);
            }
            let lost_at = sealed.then_some(hoard);
            x.emit(head, Event::ArtifactMoved { artifact: a.id, to: seat_heir, lost_at, how: Loss::Extinction });
        }
    }
}

/// Where a house that dies out keeps its hoard: its home, else where it last lived or buried its dead (the last town it
/// built or crypt it dug; the town may be another's now, or a ruin).
fn hoard(ix: &Index, h: &House, home: LandId) -> LandId {
    if home != LandId::NONE {
        return home;
    }
    let mut built = ix.sites().built_by(h.id).iter().rev();
    built.find(|s| s.settlement() || s.kind == SiteKind::Tomb).map_or(LandId::NONE, |s| s.land)
}

/// A house that dies out with no heir seals its heirlooms in a vault on its hoard's land (in a cave there if any).
fn vault(x: &mut Ctx, h: &House, land: LandId, head: Head) -> Head {
    let cave = ground::cave(x.ix.geo.land(land));
    x.place(Plan::new(SiteKind::Vault, land, None, cave, h.culture.clone(), Some(h.id)), head)
}

/// The house that took an ended house's seat this step: its liege, or a reeve's family.
fn seat_taken_by(x: &Ctx, seat: HoldingId) -> Option<HouseId> {
    for e in x.events().iter().rev() {
        match &e.what {
            Event::HeirSucceeded { holding, heir_house, .. } if *holding == seat => return Some(*heir_house),
            Event::HoldingChangedHands { holding, holder, .. } if *holding == seat => {
                return holder.and_then(|p| house_of(x, p));
            }
            _ => {}
        }
    }
    None
}

/// The house an ended house's latest members married into or were born of.
fn kin_house(ix: &Index, ended: &House) -> Option<HouseId> {
    let line = ix.s.people.values().rev().filter(|p| p.house == ended.id);
    let kin = line.flat_map(|p| [p.spouse, p.mother, p.father]).flatten().filter_map(|k| ix.person(k));
    kin.map(|k| k.house).find(|o| *o != ended.id && ix.house(*o).living())
}

fn house_of(x: &Ctx, p: PersonId) -> Option<HouseId> {
    let known = x.ix.person(p).map(|k| k.house);
    known.or_else(|| raised(x).find(|(_, f)| f.id == p).map(|(h, _)| h.id))
}
