//! Finds the leads the ledger offers from its feuds and titles: every wrong the history swore and never settled whose
//! parties still live, every claim, usurped title and vassals' rising that still stands, and every war still fought.
//! The history is read whole: a grudge that has cooled in the realm's politics is still a killer who lives.
//! [`super::legacies`], [`super::places`] and [`super::intrigues`] find the rest.

use super::director::Config;
use super::model::{ArcShape, Archetype, Cast, Hook, HookKind, Lead, Role};
use super::refs::Ref;
use super::world::StoryWorld;
use crate::realm::event::{Cause, Event, RealmEvent};
use crate::realm::ids::{HoldingId, HouseId};
use crate::realm::model::{Casus, ClaimKind, Grudge, GrudgeTag, Holding, Person};
use crate::realm::people::TraitTag;
use std::collections::BTreeMap;

/// Roles filled in role order; an empty option leaves the role out.
#[derive(Default)]
pub(super) struct Casting(BTreeMap<Role, Ref>);

impl Casting {
    pub fn put(mut self, r: Role, x: Ref) -> Self {
        self.0.insert(r, x);
        self
    }

    pub fn opt(mut self, r: Role, x: Option<Ref>) -> Self {
        if let Some(v) = x {
            self.0.insert(r, v);
        }
        self
    }

    pub fn has(&self, r: Role) -> bool {
        self.0.contains_key(&r)
    }

    pub fn list(self) -> Vec<Cast> {
        self.0.into_iter().map(|(role, reference)| Cast { role, reference }).collect()
    }
}

/// The first of the greatest, as Java's `Stream.max` keeps it.
pub(super) fn first_max_by<T, I: IntoIterator<Item = T>>(it: I, mut cmp: impl FnMut(&T, &T) -> std::cmp::Ordering) -> Option<T> {
    it.into_iter().fold(None, |best, x| match best {
        Some(b) if cmp(&x, &b) != std::cmp::Ordering::Greater => Some(b),
        _ => Some(x),
    })
}

pub(super) fn find(w: &StoryWorld, cfg: &Config) -> Vec<Lead> {
    let mut out = vec![];
    wrongs(w, cfg, &mut out);
    claims(w, &mut out);
    usurpations(w, &mut out);
    risings(w, &mut out);
    wars(w, &mut out);
    super::legacies::find(w, cfg, &mut out);
    super::places::find(w, cfg, &mut out);
    super::intrigues::find(w, cfg, &mut out);
    out
}

pub(super) fn r(p: &Person) -> Ref {
    Ref::person(p.id)
}

pub(super) fn seat_town(w: &StoryWorld, h: HouseId) -> Option<Ref> {
    w.seat_town(h).map(|t| Ref::town(t.id))
}

fn pair(a: HouseId, b: HouseId) -> String {
    format!("{}:{}", a.v, b.v)
}

pub(super) fn hook(kind: HookKind, c: Cause) -> Hook {
    Hook { kind, event: c.event_id, turn: c.turn }
}

/// The living holder of a title.
pub(super) fn holder<'a>(w: &StoryWorld<'a>, h: &Holding) -> Option<&'a Person> {
    h.holder.and_then(|p| w.person(p)).filter(|p| p.alive())
}

/// The living holder of the title above this one.
pub(super) fn liege_of<'a>(w: &StoryWorld<'a>, h: &Holding) -> Option<&'a Person> {
    h.liege.and_then(|l| w.ix.holding(l)).and_then(|l| holder(w, l))
}

/// The liege of a house's realm, as a ref.
pub(super) fn realm_liege(w: &StoryWorld, h: HouseId) -> Option<Ref> {
    w.realm(h).and_then(|x| liege_of(w, x)).map(r)
}

fn wrongs(w: &StoryWorld, cfg: &Config, out: &mut Vec<Lead>) {
    for g in w.wrongs() {
        if g.holder == g.against {
            continue;
        }
        let (Some(patron), Some(foe)) = (w.ruler(g.holder), w.ruler(g.against)) else { continue };
        let weight = w.recency(g.since_turn) + g.heat / 4;
        match g.tag {
            GrudgeTag::KinSlain => kin_slain(w, g, patron, foe, 40 + weight, out),
            GrudgeTag::Sacked => sacked(w, cfg, g, patron, foe, 35 + weight, out),
            GrudgeTag::Betrayed => betrayed(w, g, patron, foe, 40 + weight, out),
            GrudgeTag::DisputedHeir => {
                let hd = w.event(g.cause.event_id).and_then(|e| match e.what {
                    Event::Contested { holding, .. } => w.ix.holding(holding),
                    _ => None,
                });
                let shapes = vec![ArcShape::Succession, ArcShape::Betrayal];
                succession(w, hook(HookKind::HeirDisputed, g.cause), patron, hd, shapes, 35 + weight, out);
            }
            GrudgeTag::Taxed | GrudgeTag::BledInWar => unrest(w, g, patron, 20 + weight, out),
        }
    }
}

/// The killer if the siege behind a death names a living one of the other house, else its ruler.
fn slayer<'a>(w: &StoryWorld<'a>, siege: Option<&RealmEvent>, of: HouseId, otherwise: &'a Person) -> &'a Person {
    siege
        .and_then(victor)
        .and_then(|v| w.person(v))
        .filter(|p| p.alive() && p.house == of)
        .unwrap_or(otherwise)
}

/// A settled siege's victor.
pub(super) fn victor(e: &RealmEvent) -> Option<crate::realm::ids::PersonId> {
    match e.what {
        Event::SiegeSettled { victor, .. } => victor,
        _ => None,
    }
}

fn is_siege(e: &RealmEvent) -> bool {
    matches!(e.what, Event::SiegeSettled { .. })
}

/// The siege an event is, or the first siege among its causes.
pub(super) fn siege_of<'a>(w: &StoryWorld<'a>, e: &'a RealmEvent) -> Option<&'a RealmEvent> {
    if is_siege(e) {
        return Some(e);
    }
    e.head.causes.iter().filter_map(|c| w.event(c.event_id)).find(|x| is_siege(x))
}

fn kin_slain<'a>(w: &StoryWorld<'a>, g: &Grudge, patron: &Person, foe: &'a Person, weight: i32, out: &mut Vec<Lead>) {
    let d = w.event(g.cause.event_id).filter(|e| matches!(e.what, Event::PersonDied { .. }));
    let target = slayer(w, d.and_then(|x| siege_of(w, x)), g.against, foe);
    let fallen = d.and_then(|x| match x.what {
        Event::PersonDied { person, .. } => Some(Ref::person(person)),
        _ => None,
    });
    let k = Casting::default()
        .put(Role::Patron, r(patron))
        .put(Role::Target, r(target))
        .opt(Role::Fallen, fallen)
        .opt(Role::Place, d.and_then(|x| w.at_land(x.head.at)).or_else(|| w.at_house(g.against)))
        .opt(Role::Home, seat_town(w, g.holder));
    if !k.has(Role::Place) {
        return;
    }
    let remorse = target.has(TraitTag::Just) || target.has(TraitTag::Humble) || target.has(TraitTag::Pious);
    let shapes = if remorse { vec![ArcShape::Vengeance, ArcShape::Redemption] } else { vec![ArcShape::Vengeance] };
    out.push(Lead {
        hook: hook(HookKind::KinSlain, g.cause),
        archetype: Archetype::Vengeance,
        subject: format!("feud:{}", pair(g.holder, g.against)),
        cast: k.list(),
        shapes,
        weight,
    });
}

/// A town sacked within memory that still stands asks the board for relief; else it is a matter of vengeance.
fn sacked<'a>(w: &StoryWorld<'a>, cfg: &Config, g: &Grudge, patron: &Person, foe: &'a Person, weight: i32, out: &mut Vec<Lead>) {
    let ss = w.event(g.cause.event_id).filter(|e| is_siege(e));
    let target = slayer(w, ss, g.against, foe);
    let hk = hook(HookKind::TownSacked, g.cause);
    let town = ss.filter(|s| w.within(s.head.turn, cfg.memory_years)).and_then(|s| match s.what {
        Event::SiegeSettled { town, .. } => w.town(town).map(|t| Ref::town(t.id)),
        _ => None,
    });
    let place = ss.and_then(|s| w.at_land(s.head.at));
    if let Some(town) = town {
        let liege = w
            .realm(g.holder)
            .and_then(|x| liege_of(w, x))
            .filter(|p| p.house != g.against)
            .map(r);
        let k = Casting::default()
            .put(Role::Patron, r(patron))
            .put(Role::Target, r(target))
            .put(Role::Town, town)
            .opt(Role::Place, place)
            .opt(Role::Home, seat_town(w, g.holder))
            .opt(Role::Liege, liege);
        if !k.has(Role::Place) {
            return;
        }
        out.push(Lead {
            hook: hk,
            archetype: Archetype::Board,
            subject: format!("town:{}", town.v()),
            cast: k.list(),
            shapes: vec![ArcShape::Restoration],
            weight,
        });
        return;
    }
    let k = Casting::default()
        .put(Role::Patron, r(patron))
        .put(Role::Target, r(target))
        .opt(Role::Place, place.or_else(|| w.at_house(g.against)))
        .opt(Role::Home, seat_town(w, g.holder));
    if !k.has(Role::Place) {
        return;
    }
    out.push(Lead {
        hook: hk,
        archetype: Archetype::Vengeance,
        subject: format!("feud:{}", pair(g.holder, g.against)),
        cast: k.list(),
        shapes: vec![ArcShape::Vengeance],
        weight,
    });
}

/// A third house's ruler, an ally of `of`'s where there is one, by the dice.
pub(super) fn third<'a>(w: &StoryWorld<'a>, of: HouseId, other: HouseId, players: bool, step: i32, subject: i32) -> Option<&'a Person> {
    let (mut allies, mut others) = (vec![], vec![]);
    for h in w.s.houses.values() {
        if h.id == of || h.id == other || (!players && h.player) {
            continue;
        }
        let Some(ruler) = w.ruler(h.id) else { continue };
        let allied = w.s.pacts.values().any(|p| (p.a == h.id && p.b == of) || (p.a == of && p.b == h.id));
        if allied { allies.push(ruler) } else { others.push(ruler) }
    }
    let pool = if allies.is_empty() { others } else { allies };
    if pool.is_empty() {
        return None;
    }
    let n = pool.len() as i32;
    Some(pool[crate::dice::pick(w.seed(), 0, step, i64::from(subject), 0, n) as usize])
}

/// A broken pact: who knew is a third house's ruler, an ally of the breaker's where there is one.
fn betrayed(w: &StoryWorld, g: &Grudge, patron: &Person, foe: &Person, weight: i32, out: &mut Vec<Lead>) {
    let Some(witness) = third(w, g.against, g.holder, true, 9101, g.id.v) else { return };
    let k = Casting::default()
        .put(Role::Patron, r(patron))
        .put(Role::Target, r(foe))
        .put(Role::Witness, r(witness))
        .opt(Role::Place, w.at_house(g.against))
        .opt(Role::Home, seat_town(w, g.holder));
    if !k.has(Role::Place) {
        return;
    }
    let (a, b) = if g.holder < g.against { (g.holder, g.against) } else { (g.against, g.holder) };
    out.push(Lead {
        hook: hook(HookKind::PactBroken, g.cause),
        archetype: Archetype::Investigation,
        subject: format!("pact:{}", pair(a, b)),
        cast: k.list(),
        shapes: vec![ArcShape::Investigation, ArcShape::Betrayal],
        weight,
    });
}

/// Vassals against a hard liege, while the liege is still theirs.
fn unrest(w: &StoryWorld, g: &Grudge, patron: &Person, weight: i32, out: &mut Vec<Lead>) {
    let Some(realm) = w.realm(g.holder) else { return };
    let Some(liege) = liege_of(w, realm).filter(|p| p.house == g.against) else { return };
    rising(w, hook(HookKind::HardLiege, g.cause), patron, liege, realm, weight, out);
}

fn rising(w: &StoryWorld, hk: Hook, patron: &Person, liege: &Person, vassal: &Holding, weight: i32, out: &mut Vec<Lead>) {
    let k = Casting::default()
        .put(Role::Patron, r(patron))
        .put(Role::Target, r(liege))
        .opt(Role::Town, seat_town(w, liege.house))
        .opt(Role::Place, w.at_house(liege.house))
        .opt(Role::Home, w.ix.seat_town(vassal).map(|t| Ref::town(t.id)));
    if !k.has(Role::Town) || !k.has(Role::Place) {
        return;
    }
    out.push(Lead {
        hook: hk,
        archetype: Archetype::Unrest,
        subject: format!("liege:{}", patron.house.v),
        cast: k.list(),
        shapes: vec![ArcShape::Restoration, ArcShape::Betrayal],
        weight,
    });
}

/// A vassals' faction the history formed, while its liege and a member still stand as liege and vassal.
fn risings(w: &StoryWorld, out: &mut Vec<Lead>) {
    let mut latest: BTreeMap<HoldingId, &RealmEvent> = BTreeMap::new();
    for e in w.history() {
        if let Event::FactionFormed { liege, .. } = e.what {
            latest.insert(liege, e);
        }
    }
    let mut formed: Vec<&RealmEvent> = latest.into_values().collect();
    formed.sort_by_key(|e| e.head.id);
    for f in formed {
        let Event::FactionFormed { liege, members, .. } = &f.what else { continue };
        let Some(lord) = w.ix.holding(*liege).and_then(|l| holder(w, l)) else { continue };
        for m in members {
            let Some(v) = w.ix.holding(*m) else { continue };
            if v.liege != Some(*liege) {
                continue;
            }
            let Some(p) = holder(w, v).filter(|x| x.house != lord.house) else { continue };
            let hk = Hook { kind: HookKind::HardLiege, event: f.head.id, turn: f.head.turn };
            rising(w, hk, p, lord, v, 25 + w.recency(f.head.turn), out);
            break;
        }
    }
}

/// A house's claim on a title another house holds.
pub(super) fn succession(
    w: &StoryWorld,
    hk: Hook,
    patron: &Person,
    hd: Option<&Holding>,
    shapes: Vec<ArcShape>,
    weight: i32,
    out: &mut Vec<Lead>,
) {
    let Some(hd) = hd else { return };
    let Some(holder) = holder(w, hd).filter(|p| p.house != patron.house) else { return };
    let liege = liege_of(w, hd).filter(|p| p.house != patron.house && p.id != holder.id);
    let k = Casting::default()
        .put(Role::Patron, r(patron))
        .put(Role::Holder, r(holder))
        .put(Role::Goal, Ref::holding(hd.id))
        .opt(Role::Town, w.ix.seat_town(hd).map(|t| Ref::town(t.id)))
        .opt(Role::Place, w.at_land(w.ix.seat(hd)))
        .opt(Role::Liege, liege.map(r));
    if !k.has(Role::Place) {
        return;
    }
    out.push(Lead {
        hook: hk,
        archetype: Archetype::Succession,
        subject: format!("title:{}:{}", hd.id.v, patron.house.v),
        cast: k.list(),
        shapes,
        weight,
    });
}

fn claims(w: &StoryWorld, out: &mut Vec<Lead>) {
    for c in w.s.claims.values() {
        let Some(patron) = w.ruler(c.house) else { continue };
        let shapes = match c.kind {
            ClaimKind::Lost => vec![ArcShape::ExileAndReturn, ArcShape::Succession],
            ClaimKind::Blood => vec![ArcShape::Succession, ArcShape::Inheritance],
            ClaimKind::Marriage => vec![ArcShape::Succession, ArcShape::Betrayal],
            ClaimKind::DeJure => vec![ArcShape::Restoration, ArcShape::Succession],
            ClaimKind::Forged => vec![ArcShape::Betrayal, ArcShape::Succession],
            ClaimKind::Tribute => vec![ArcShape::Betrayal, ArcShape::Restoration],
        };
        let weight = 20 + 10 * c.strength + w.recency(c.since_turn);
        succession(w, hook(HookKind::Claim, c.cause), patron, w.ix.holding(c.on), shapes, weight, out);
    }
}

/// A title taken from its holder, while the deposed house lives and another holds it.
fn usurpations(w: &StoryWorld, out: &mut Vec<Lead>) {
    for e in w.history() {
        let Event::Usurped { title, from: Some(from), .. } = &e.what else { continue };
        let Some(patron) = w.house_of(*from).and_then(|h| w.ruler(h)) else { continue };
        let hk = Hook { kind: HookKind::Usurped, event: e.head.id, turn: e.head.turn };
        let shapes = vec![ArcShape::ExileAndReturn, ArcShape::Betrayal];
        succession(w, hk, patron, w.ix.holding(title.id), shapes, 35 + w.recency(e.head.turn), out);
    }
}

fn wars(w: &StoryWorld, out: &mut Vec<Lead>) {
    for x in w.s.wars.values() {
        let (Some(att), Some(def), Some(goal)) = (w.ruler(x.attacker), w.ruler(x.defender), w.ix.holding(x.goal))
        else {
            continue;
        };
        let k = Casting::default()
            .put(Role::Patron, r(def))
            .put(Role::Attacker, r(att))
            .put(Role::Defender, r(def))
            .put(Role::Goal, Ref::holding(goal.id))
            .put(Role::War, Ref::war(x.id))
            .opt(Role::Town, w.ix.seat_town(goal).map(|t| Ref::town(t.id)))
            .opt(Role::Place, w.at_land(w.ix.seat(goal)));
        if !k.has(Role::Town) || !k.has(Role::Place) {
            continue;
        }
        let shapes = match x.casus {
            Casus::Claim | Casus::Contest => vec![ArcShape::Succession],
            Casus::Revolt => vec![ArcShape::Betrayal, ArcShape::Restoration],
            Casus::Conquest | Casus::Hostility => vec![ArcShape::Vengeance, ArcShape::Restoration],
        };
        out.push(Lead {
            hook: Hook { kind: HookKind::War, event: x.cause.event_id, turn: x.start_turn },
            archetype: Archetype::WarLine,
            subject: format!("war:{}", x.id.v),
            cast: k.list(),
            shapes,
            weight: 70 + x.score.abs() / 5,
        });
    }
}
