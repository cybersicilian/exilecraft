//! Stories that adapt (docs/exile-ai.md § When the cast dies, #1695), ported from the Java's `story.Adapt` and
//! `Adapted` (#2432). Nobody is essential: when someone in a questline dies, a war ends or an heirloom changes hands,
//! the questline is read against the world as it is now. A dead person's part passes to whoever carries it (the house's
//! ruler, else the eldest living child, else the spouse, else the house's eldest), as the realm passes grudges and
//! titles. Roads that needed the dead drop. What is left must pass [`checks`] again, or the questline closes with a
//! typed reason. Pure and deterministic; `tests/adapt.rs` holds it to the Java's golden adaptations.

use super::checks;
use super::intrigues::still_secret;
use super::model::{Cast, Deed, Ending, HookKind, Objective, Questline, Role, Stage, Undertaking};
use super::refs::Ref;
use super::world::StoryWorld;
use crate::realm::ids::PersonId;
use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, BTreeSet};

/// What became of an open questline: as planned, recast, or closed.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Fate {
    Stands,
    Recast,
    Closed,
}

/// Why a questline closed. Each is an epilogue text key: `story.closed.<name>`.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Closure {
    /// The patron died with no one to carry the ask, or the patron's house died out.
    PatronLineEnded,
    /// The figure an arc is about died; the arc ends with them.
    FigureDied,
    /// A successor already plays another part, or the plot an investigation chased came to light or died with its
    /// plotter.
    Settled,
    /// The war a war line is about has ended.
    WarEnded,
    /// The heirloom to be recovered is back with the patron's house.
    HeirloomHome,
    /// The beast a bounty is about is dead, slain by another hand (#1680).
    BeastSlain,
    /// After adapting, the questline no longer passes the checks (fewer than two roads by different verbs).
    TooFewRoads,
}

impl Closure {
    pub fn key(self) -> String {
        let name = serde_json::to_value(self).ok().and_then(|v| v.as_str().map(str::to_lowercase)).unwrap_or_default();
        format!("story.closed.{name}")
    }
}

/// A part passed on: `role` was `from`'s and is now `to`'s.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Recast {
    pub role: Role,
    pub from: Ref,
    pub to: Ref,
}

/// What became of an open questline once the world moved on. A recast questline has passed the checks again; a closed
/// one carries the questline as it was. `dropped` holds the text keys of the endings and undertakings that needed
/// someone now dead.
#[derive(Debug, Clone, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Adapted {
    pub questline: Questline,
    pub fate: Fate,
    pub recast: Vec<Recast>,
    pub dropped: Vec<String>,
    pub closure: Option<Closure>,
}

impl Adapted {
    fn stands(q: &Questline) -> Adapted {
        Adapted { questline: q.clone(), fate: Fate::Stands, recast: vec![], dropped: vec![], closure: None }
    }

    fn closed(q: &Questline, why: Closure, recast: Vec<Recast>, dropped: Vec<String>) -> Adapted {
        Adapted { questline: q.clone(), fate: Fate::Closed, recast, dropped, closure: Some(why) }
    }
}

/// Parts that pass to a successor when their holder dies. A witness, a figure and the fallen do not.
const PASSES: &[Role] = &[
    Role::Patron,
    Role::Target,
    Role::Rival,
    Role::Claimant,
    Role::Holder,
    Role::Heir,
    Role::Liege,
    Role::Attacker,
    Role::Defender,
];

pub fn all(open: &[Questline], now: &StoryWorld) -> Vec<Adapted> {
    open.iter().map(|q| adapt(q, now)).collect()
}

pub fn adapt(q: &Questline, w: &StoryWorld) -> Adapted {
    if let Some(why) = settled_by_world(q, w) {
        return Adapted::closed(q, why, vec![], vec![]);
    }
    let mut swap: BTreeMap<Ref, Ref> = BTreeMap::new();
    let mut recast = vec![];
    let mut playing: BTreeSet<Ref> =
        q.cast.iter().map(|c| c.reference).filter(|r| r.as_person().is_some_and(|p| w.alive(p))).collect();
    for k in &q.cast {
        let Some(p) = k.reference.as_person() else { continue };
        if w.alive(p) || k.role == Role::Fallen {
            continue;
        }
        if k.role == Role::Figure {
            return Adapted::closed(q, Closure::FigureDied, recast, vec![]);
        }
        if !PASSES.contains(&k.role) || swap.contains_key(&k.reference) {
            continue;
        }
        let Some(next) = successor(p, w) else {
            if k.role == Role::Patron {
                return Adapted::closed(q, Closure::PatronLineEnded, recast, vec![]);
            }
            continue;
        };
        let to = Ref::person(next);
        if !playing.insert(to) {
            return Adapted::closed(q, Closure::Settled, recast, vec![]);
        }
        swap.insert(k.reference, to);
        recast.push(Recast { role: k.role, from: k.reference, to });
    }
    if let Some(why) = heirloom(q, w, &mut swap, &mut recast, &mut playing) {
        return Adapted::closed(q, why, recast, vec![]);
    }
    let mut dropped = vec![];
    let r = drop_dead(swapped(q, &swap), w, &mut dropped);
    if recast.is_empty() && dropped.is_empty() {
        return if checks::check(q, w).is_empty() {
            Adapted::stands(q)
        } else {
            Adapted::closed(q, Closure::TooFewRoads, recast, dropped)
        };
    }
    if !checks::check(&r, w).is_empty() {
        return Adapted::closed(q, Closure::TooFewRoads, recast, dropped);
    }
    Adapted { questline: r, fate: Fate::Recast, recast, dropped, closure: None }
}

/// What the world settled on its own: a war that ended, a beast slain, a patron's house that died out, a plot that
/// came to light (or died with its plotter) before anyone ran it down.
fn settled_by_world(q: &Questline, w: &StoryWorld) -> Option<Closure> {
    if q.cast.iter().any(|c| matches!(c.reference, Ref::WarRef { .. }) && !w.resolves(&c.reference)) {
        return Some(Closure::WarEnded);
    }
    if q.role(Role::Beast).is_some_and(|b| !w.alive_ref(b)) {
        return Some(Closure::BeastSlain);
    }
    let patron_house = q.role(Role::Patron).and_then(Ref::as_person).and_then(|p| w.house_of(p));
    if patron_house.is_some_and(|h| !w.living(h)) {
        return Some(Closure::PatronLineEnded);
    }
    let k = q.hook.kind;
    if matches!(k, HookKind::PlotAfoot | HookKind::MurderUnsolved) && !still_secret(&q.hook, w) {
        return Some(Closure::Settled);
    }
    None
}

/// Who carries a dead person's part now: their house's ruler, else their eldest living child, else their living
/// spouse, else the eldest living member of their house. None when the line is gone.
pub fn successor(dead: PersonId, w: &StoryWorld) -> Option<PersonId> {
    let house = w.house_of(dead);
    if let Some(ruler) = house.and_then(|h| w.ruler(h)).map(|p| p.id).filter(|&x| x != dead) {
        return Some(ruler);
    }
    if let Some(child) = w.ix.children(dead).iter().find(|p| p.alive()) {
        return Some(child.id);
    }
    if let Some(spouse) = w.person(dead).and_then(|p| p.spouse).filter(|&s| w.alive(s)) {
        return Some(spouse);
    }
    let h = house?;
    w.s.people.values().filter(|p| p.alive() && p.house == h).min_by_key(|p| (p.born_turn, p.id.v)).map(|p| p.id)
}

/// A recovery follows its heirloom: back with the patron's house, it closes; held by another house now, the rival is
/// that house's ruler.
fn heirloom(
    q: &Questline,
    w: &StoryWorld,
    swap: &mut BTreeMap<Ref, Ref>,
    recast: &mut Vec<Recast>,
    playing: &mut BTreeSet<Ref>,
) -> Option<Closure> {
    if !matches!(q.hook.kind, HookKind::HeirloomLost | HookKind::HeirloomTaken) {
        return None;
    }
    let passed = |r: &Ref| *swap.get(r).unwrap_or(r);
    let holder = q
        .role(Role::Prize)
        .and_then(|r| match *r {
            Ref::ArtifactRef { id } => w.artifact(id),
            _ => None,
        })
        .and_then(|a| a.holder);
    let patron = q.role(Role::Patron).map(passed).and_then(|r| r.as_person()).and_then(|p| w.house_of(p));
    if holder.is_some() && holder == patron {
        return Some(Closure::HeirloomHome);
    }
    let (Some(holder), Some(rival)) = (holder, q.role(Role::Rival).map(passed)) else { return None };
    let rp = rival.as_person()?;
    if w.house_of(rp) == Some(holder) {
        return None;
    }
    let now = w.ruler(holder)?;
    let to = Ref::person(now.id);
    if !playing.insert(to) {
        return Some(Closure::Settled);
    }
    let from = *q.role(Role::Rival).expect("a rival");
    swap.insert(from, to);
    recast.retain(|x| x.role != Role::Rival);
    recast.push(Recast { role: Role::Rival, from, to });
    None
}

/// The questline with every part passed on: in the cast, the objectives and the deeds.
fn swapped(q: &Questline, m: &BTreeMap<Ref, Ref>) -> Questline {
    if m.is_empty() {
        return q.clone();
    }
    let f = |r: &Ref| *m.get(r).unwrap_or(r);
    let o = |x: &Objective| Objective { target: f(&x.target), with: x.with.as_ref().map(f), ..x.clone() };
    let d = |x: &Deed| Deed { kind: x.kind, subject: f(&x.subject), object: x.object.as_ref().map(f) };
    let e = |e: &Ending| Ending {
        objectives: e.objectives.iter().map(o).collect(),
        deeds: e.deeds.iter().map(d).collect(),
        ..e.clone()
    };
    Questline {
        cast: q.cast.iter().map(|c| Cast { role: c.role, reference: f(&c.reference) }).collect(),
        undertakings: q
            .undertakings
            .iter()
            .map(|u| Undertaking {
                stages: u.stages.iter().map(|s| Stage { objectives: s.objectives.iter().map(o).collect() }).collect(),
                choice: u.choice.iter().map(e).collect(),
                ..u.clone()
            })
            .collect(),
        endings: q.endings.iter().map(e).collect(),
        ..q.clone()
    }
}

/// Drops the endings, choices and stages that need someone dead (a witness to talk to, a claimant to escort).
fn drop_dead(q: Questline, w: &StoryWorld, dropped: &mut Vec<String>) -> Questline {
    let dead = |r: &Ref| r.as_person().is_some_and(|p| !w.alive(p));
    let needs_dead = |o: &Objective| dead(&o.target) || o.with.as_ref().is_some_and(dead);
    let mut gone: Vec<String> = vec![];
    let mut note = |key: &str| {
        if !gone.iter().any(|g| g == key) {
            gone.push(key.to_string());
        }
    };
    let mut endings = vec![];
    for e in &q.endings {
        if e.objectives.iter().any(needs_dead) {
            note(&e.key);
        } else {
            endings.push(e.clone());
        }
    }
    let mut undertakings = vec![];
    for u in &q.undertakings {
        let stages: Vec<Stage> =
            u.stages.iter().filter(|s| !s.objectives.iter().any(needs_dead)).cloned().collect();
        if stages.len() < u.stages.len() {
            note(&u.key);
        }
        let mut choice = vec![];
        for e in &u.choice {
            if e.objectives.iter().any(needs_dead) {
                note(&e.key);
            } else {
                choice.push(e.clone());
            }
        }
        if !stages.is_empty() {
            undertakings.push(Undertaking { stages, choice, ..u.clone() });
        }
    }
    dropped.extend(gone.iter().cloned());
    if gone.is_empty() {
        return q;
    }
    Questline { undertakings, endings, ..q }
}
