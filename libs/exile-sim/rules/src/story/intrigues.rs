//! Leads from plots (realms.md R1b, #1697), the Investigation's source. A murder plot still afoot is one for its
//! intended victim; a murder that struck unseen one for the victim's house; a plot found within memory by talk, a taken
//! letter or a confession one too (a plotter caught in the act needs no investigating). A third house's ruler, an ally
//! of the plotter's where there is one, knows something. Plots on players' houses are the play side's, never a lead.

use super::director::Config;
use super::hooks::{Casting, hook, r, seat_town, third};
use super::model::{ArcShape, Archetype, Hook, HookKind, Lead, Role};
use super::refs::Ref;
use super::world::StoryWorld;
use crate::realm::event::{Event, RealmEvent};
use crate::realm::ids::PlotId;
use crate::realm::model::{Exposure, Plot, PlotKind};
use std::collections::BTreeMap;

const SALT: i32 = 9301;

pub(super) fn find(w: &StoryWorld, cfg: &Config, out: &mut Vec<Lead>) {
    let mut hatched: BTreeMap<PlotId, (&Plot, &RealmEvent)> = BTreeMap::new();
    let mut struck: BTreeMap<PlotId, &RealmEvent> = BTreeMap::new();
    let mut found: BTreeMap<PlotId, (&RealmEvent, Exposure)> = BTreeMap::new();
    for e in w.history() {
        match &e.what {
            Event::PlotHatched { plot } => {
                hatched.insert(plot.id, (plot, e));
            }
            Event::PlotStruck { plot } => {
                struck.insert(*plot, e);
            }
            Event::PlotFound { plot, how } => {
                found.insert(*plot, (e, *how));
            }
            _ => {}
        }
    }
    for p in w.s.plots.values() {
        let hit = p.struck();
        let cause = if hit { struck.get(&p.id).copied() } else { hatched.get(&p.id).map(|h| h.1) };
        if let Some(cause) = cause {
            let (kind, base) = if hit { (HookKind::MurderUnsolved, 45) } else { (HookKind::PlotAfoot, 40) };
            lead(w, p, hit, cause, kind, base, out);
        }
    }
    for (id, (f, how)) in found {
        let Some((p, _)) = hatched.get(&id) else { continue };
        if how == Exposure::Caught || !w.within(f.head.turn, cfg.memory_years) {
            continue;
        }
        lead(w, p, struck.contains_key(&id), f, HookKind::PlotFound, 35, out);
    }
}

fn lead(w: &StoryWorld, p: &Plot, hit: bool, cause: &RealmEvent, kind: HookKind, base: i32, out: &mut Vec<Lead>) {
    let Some(against) = w.house(p.against) else { return };
    if p.kind != PlotKind::Murder || against.player {
        return;
    }
    let plotter = w.person(p.plotter).filter(|x| x.alive());
    let patron = if hit {
        w.ruler(p.against).filter(|x| x.id != p.plotter)
    } else {
        p.victim.and_then(|v| w.person(v)).filter(|x| x.alive())
    };
    let (Some(plotter), Some(patron)) = (plotter, patron) else { return };
    if patron.house == plotter.house {
        return;
    }
    let Some(witness) = third(w, p.house, p.against, false, SALT, p.id.v) else { return };
    let mut k = Casting::default()
        .put(Role::Patron, r(patron))
        .put(Role::Target, r(plotter))
        .put(Role::Witness, r(witness))
        .opt(Role::Place, w.at_house(p.house))
        .opt(Role::Home, seat_town(w, p.against));
    if hit {
        k = k.opt(Role::Fallen, p.victim.map(Ref::person));
    }
    if !k.has(Role::Place) {
        return;
    }
    out.push(Lead {
        hook: hook(kind, cause.cause()),
        archetype: Archetype::Investigation,
        subject: format!("plot:{}", p.id.v),
        cast: k.list(),
        shapes: vec![ArcShape::Investigation, ArcShape::Betrayal],
        weight: base + w.recency(cause.head.turn),
    });
}

/// Whether the plot a hook cites is still afoot in the realm: not yet come to light, and its plotter not dead with it.
pub(super) fn still_secret(h: &Hook, w: &StoryWorld) -> bool {
    let id = w.event(h.event).and_then(|e| match &e.what {
        Event::PlotHatched { plot } => Some(plot.id),
        Event::PlotStruck { plot } => Some(*plot),
        _ => None,
    });
    id.is_some_and(|id| w.s.plots.contains_key(&id))
}
