//! Deaths (age, plague, flood, the Starfall), births, novices for landless orders, and folding the long dead.

use super::Ctx;
use crate::realm::calc::{ground, power};
use crate::realm::event::{Death, Event, Head, Loss};
use crate::realm::ids::{ArtifactId, HoldingId, HouseId, LandId, PersonId};
use crate::realm::index::Index;
use crate::realm::model::{Claim, House, Person, Plan, Sex, Site, SiteKind};
use crate::realm::people::{Culture, TraitTag};
use crate::realm::world::{DeedKind, PlayerDeed, ShockKind, NO_OTHER};
use std::collections::BTreeSet;

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let mut dying = player_deeds(x);
    starfall(x, &mut dying);
    for p in ix.s.people.values() {
        if p.alive() && !dying.contains(&p.id) && !ix.seated(p.id) {
            mortality(x, p, &mut dying);
        }
    }
    for mother in ix.s.people.values() {
        birth(x, mother, &dying);
    }
    for h in ix.s.houses.values() {
        novice(x, h, &dying);
    }
    let long_dead = |p: &&Person| !p.alive() && p.died_turn <= x.turn - x.t.lineage_after && !ix.titled(p.id);
    let folded: Vec<PersonId> = ix.s.people.values().filter(long_dead).map(|p| p.id).collect();
    if !folded.is_empty() {
        let head = x.head(0, LandId::NONE, &[], &[]);
        x.emit(head, Event::Drifted { holdings: vec![], heats: vec![], folded });
    }
}

/// Players' deeds read into the season (#1662, #3135), first thing, so the rest of the turn sees them as it sees any
/// death, move or claim; the twin of the Java `PlayerDeeds`. Returns the people slain, whom the rest of the step
/// counts as dying. Nothing here rolls a die, so a season without deeds turns exactly as before.
fn player_deeds(x: &mut Ctx) -> BTreeSet<PersonId> {
    let ix = x.ix;
    let mut slain = BTreeSet::new();
    let mut moved = BTreeSet::new();
    for d in &ix.w.deeds {
        match d.kind {
            DeedKind::Slain => slay(x, PersonId::new(d.subject), &mut slain),
            DeedKind::Returned | DeedKind::Kept | DeedKind::Laid => {
                if moved.insert(d.subject) {
                    carry(x, d);
                }
            }
            DeedKind::Backed => back(x, HouseId::new(d.subject), HoldingId::new(d.other)),
        }
    }
    slain
}

/// A figure slain by a player's hand dies by the sword, buried as any of their rank. Seated players never are.
fn slay(x: &mut Ctx, id: PersonId, slain: &mut BTreeSet<PersonId>) {
    let ix = x.ix;
    let Some(p) = ix.person(id) else { return };
    if !p.alive() || ix.seated(id) || !slain.insert(id) {
        return;
    }
    let holds = !ix.held_by(id).is_empty();
    let head = x.head(if holds { 45 } else { 20 }, home(ix, p.house), &[], &[id.l(), p.house.l()]);
    let head = if holds { crypt(x, p.house, head) } else { lodged(ix, p.house, head) };
    x.emit(head, Event::PersonDied { person: id, death: Death::War });
}

/// An heirloom returned to its house, kept by a player house (or by nobody), or laid to rest in a land.
fn carry(x: &mut Ctx, d: &PlayerDeed) {
    let ix = x.ix;
    let Some(a) = ix.s.artifacts.get(&ArtifactId::new(d.subject)) else { return };
    let laid = d.kind == DeedKind::Laid;
    let living = |house: i32| {
        let h = (house != NO_OTHER).then(|| ix.s.houses.get(&HouseId::new(house))).flatten();
        h.filter(|h| h.living()).map(|h| h.id)
    };
    let to = if laid { None } else { living(d.other) };
    let lost_at = (laid && ix.w.lands.iter().any(|l| l.id.v == d.other)).then(|| LandId::new(d.other));
    if (d.kind == DeedKind::Returned && to.is_none()) || (laid && lost_at.is_none()) {
        return;
    }
    if a.holder == to && lost_at.is_none() {
        return;
    }
    let how = if d.kind == DeedKind::Kept { Loss::Stolen } else { Loss::Surrendered };
    let at = lost_at.or_else(|| to.map(|h| home(ix, h))).unwrap_or(LandId::NONE);
    let by = to.map_or(i64::from(NO_OTHER), HouseId::l);
    let head = x.head(40, at, &[], &[a.id.l(), by]);
    x.emit(head, Event::ArtifactMoved { artifact: a.id, to, lost_at, how });
}

/// A claim players backed gains a degree, up to the strongest; a house with no claim there has nothing to back.
fn back(x: &mut Ctx, house: HouseId, on: HoldingId) {
    let ix = x.ix;
    let Some(h) = ix.holding(on) else { return };
    let mut best: Option<&Claim> = None;
    for c in ix.s.claims.values().filter(|c| c.house == house && c.on == on) {
        if best.is_none_or(|b| c.strength > b.strength) {
            best = Some(c);
        }
    }
    let Some(c) = best.filter(|c| c.strength < 3) else { return };
    let head = x.head(25, ix.seat(h), &[], &[house.l(), on.l()]);
    x.emit(head, Event::ClaimGained { claim: Claim { strength: c.strength + 1, ..c.clone() } });
}

fn starfall(x: &mut Ctx, dying: &mut BTreeSet<PersonId>) {
    let ix = x.ix;
    for h in ix.s.holdings.values().filter(|h| !h.lands.is_empty()) {
        let Some(p) = h.holder else { continue };
        if ix.seated(p) {
            continue;
        }
        let seat = ix.seat(h);
        for sh in &ix.w.shocks {
            if sh.kind != ShockKind::Starfall || !sh.covers(seat) {
                continue;
            }
            if x.chance(h.id.l(), 7, sh.severity) && dying.insert(p) {
                let Some(dead) = ix.person(p) else { continue };
                let head = x.head(60, seat, &[], &[p.l(), h.id.l()]);
                let head = crypt(x, dead.house, head);
                x.emit(head, Event::PersonDied { person: p, death: Death::Starfall });
            }
        }
    }
}

fn mortality(x: &mut Ctx, p: &Person, dying: &mut BTreeSet<PersonId>) {
    let ix = x.ix;
    let q = power::death_chance(p.age(x.turn));
    let home = home(ix, p.house);
    let falling = |kind| {
        let here = ix.w.shocks.iter().filter(|s| s.kind == kind && s.covers(home));
        here.map(|s| s.severity).sum::<i32>()
    };
    let plague = falling(ShockKind::Plague);
    let flood = falling(ShockKind::Flood);
    let r = x.roll(p.id.l(), 1);
    if r >= q + f64::from(plague + flood) / 1000.0 {
        return;
    }
    dying.insert(p.id);
    let death = match r {
        _ if r < q => Death::Age,
        _ if r < q + f64::from(plague) / 1000.0 => Death::Plague,
        _ => Death::Flood,
    };
    let holds = ix.titled(p.id);
    let head = x.head(if holds { 40 } else { 10 }, home, &[], &[p.id.l(), p.house.l()]);
    let head = laid_to_rest(x, p, head);
    x.emit(head, Event::PersonDied { person: p.id, death });
}

/// A death's head: in the crypt for a title-holder, else where the house lives.
pub fn laid_to_rest(x: &mut Ctx, p: &Person, head: Head) -> Head {
    match x.ix.titled(p.id) {
        true => crypt(x, p.house, head),
        false => lodged(x.ix, p.house, head),
    }
}

fn birth(x: &mut Ctx, m: &Person, dying: &BTreeSet<PersonId>) {
    let ix = x.ix;
    if !m.alive() || m.sex != Sex::Female || dying.contains(&m.id) || !(72..=168).contains(&m.age(x.turn)) {
        return;
    }
    let Some(f) = m.spouse.and_then(|s| ix.living(s)).filter(|f| !dying.contains(&f.id)) else { return };
    let house = child_house(ix, m, f);
    let cu = ix.culture_of(house);
    let kids = ix.children(m.id).iter().filter(|k| k.father == Some(f.id)).count();
    if kids as i32 >= cu.max_children {
        return;
    }
    let fed = ix.home_town(house).map_or(900, |t| t.fed_permille);
    if x.roll(m.id.l(), 2) * 1_000_000.0 >= f64::from(cu.fertility) * f64::from(fed) {
        return;
    }
    let mut traits = BTreeSet::new();
    traits.extend(inherited(x, m, 3));
    traits.extend(inherited(x, f, 4));
    traits.insert(rolled(x, cu, m.id.l()));
    let sex = coin(x, m.id.l(), 6);
    let id = PersonId::new(x.new_id());
    let regnal = regnal(x, house, m, f);
    let (given, ordinal) = x.name(cu, house, id.l(), &regnal);
    let child = Person {
        id,
        house,
        given,
        ordinal,
        born_turn: x.turn,
        died_turn: 0,
        sex,
        mother: Some(m.id),
        father: Some(f.id),
        spouse: None,
        traits,
        deeds: vec![],
        epithet_key: None,
    };
    let head = x.head(5, home(ix, house), &[], &[id.l(), m.id.l(), f.id.l()]);
    let head = lodged(ix, house, head);
    x.emit(head, Event::PersonBorn { person: child });
}

/// A titled couple sometimes names a child for a dead parent or grandparent of the child's own house (a regnal name).
fn regnal(x: &Ctx, house: HouseId, m: &Person, f: &Person) -> Vec<String> {
    let ix = x.ix;
    let titled = ix.titled(m.id) || ix.titled(f.id);
    if !titled || !x.chance(m.id.l(), 10, x.t.regnal_permille) {
        return vec![];
    }
    let elders = [f.father, f.mother, m.father, m.mother].into_iter().flatten().filter_map(|e| ix.person(e));
    let mut out: Vec<String> = elders.filter(|e| !e.alive() && e.house == house).map(|e| e.given.clone()).collect();
    if !out.is_empty() {
        let k = x.pick(m.id.l(), 11, out.len());
        out.rotate_left(k);
    }
    out
}

/// A landless order takes in a novice when it runs short of adults.
fn novice(x: &mut Ctx, h: &House, dying: &BTreeSet<PersonId>) {
    let ix = x.ix;
    let cu = ix.culture(&h.culture);
    if cu.landed || !h.living() {
        return;
    }
    let adults = ix.members(h.id).iter().filter(|p| ix.adult(p) && !dying.contains(&p.id)).count();
    if adults >= 3 || adults == 0 {
        return;
    }
    let traits = BTreeSet::from([rolled(x, cu, h.id.l())]);
    let sex = coin(x, h.id.l(), 9);
    let id = PersonId::new(x.new_id());
    let (given, ordinal) = x.name(cu, h.id, id.l(), &[]);
    let person = Person {
        id,
        house: h.id,
        given,
        ordinal,
        born_turn: x.turn - x.t.adult_turns,
        died_turn: 0,
        sex,
        mother: None,
        father: None,
        spouse: None,
        traits,
        deeds: vec![],
        epithet_key: None,
    };
    let head = x.head(5, home(ix, h.id), &[], &[id.l(), h.id.l()]);
    let head = lodged(ix, h.id, head);
    x.emit(head, Event::PersonBorn { person });
}

/// Children join the parent whose house holds land; if both or neither do, the father's.
fn child_house(ix: &Index, m: &Person, f: &Person) -> HouseId {
    match ix.realm(m.house).is_some() && ix.realm(f.house).is_none() {
        true => m.house,
        false => f.house,
    }
}

fn inherited(x: &Ctx, parent: &Person, salt: i32) -> Option<TraitTag> {
    if parent.traits.is_empty() {
        return None;
    }
    parent.traits.iter().nth(x.pick(parent.id.l(), salt, parent.traits.len())).copied()
}

pub fn coin(x: &Ctx, subject: i64, salt: i32) -> Sex {
    match x.roll(subject, salt) < 0.5 {
        true => Sex::Female,
        false => Sex::Male,
    }
}

/// A leaning by the people's weights, or any when it has none.
pub fn rolled(x: &Ctx, cu: &Culture, subject: i64) -> TraitTag {
    let total = cu.total_weight();
    let by_weight = if total > 0 { cu.trait_at(x.pick(subject, 5, total as usize) as i32) } else { None };
    by_weight.unwrap_or_else(|| TraitTag::ALL[x.pick(subject, 5, TraitTag::ALL.len())])
}

/// A title-holder is buried in the house's crypt on the land they died in (a cave there if it has one), dug by the
/// first death that needs it.
pub fn crypt(x: &mut Ctx, house: HouseId, h: Head) -> Head {
    if h.at == LandId::NONE {
        return h;
    }
    let cave = ground::cave(x.ix.geo.land(h.at));
    let builder = x.ix.house(house).culture.clone();
    x.place(Plan::new(SiteKind::Tomb, h.at, None, cave, builder, Some(house)), h)
}

/// Where a house lives: its realm's seat, else its order's house or its exiles' camp, else nowhere.
pub fn home(ix: &Index, house: HouseId) -> LandId {
    let seat = ix.realm(house).map(|r| ix.seat(r));
    seat.or_else(|| lodging(ix, house).map(|s| s.land)).unwrap_or(LandId::NONE)
}

/// A landless house's own place: its order's house, else its exiles' camp.
fn lodging<'a>(ix: &Index<'a>, house: HouseId) -> Option<&'a Site> {
    if ix.realm(house).is_some() {
        return None;
    }
    ix.sites().of(house, SiteKind::OrderHouse).or_else(|| ix.sites().of(house, SiteKind::Camp))
}

/// A head for an event of a house's own life: at its lodging when it has one, else where `home` put it.
pub fn lodged(ix: &Index, house: HouseId, h: Head) -> Head {
    match lodging(ix, house) {
        Some(s) => h.at_site(s),
        None => h,
    }
}
