//! The leads the site ledger gives (#1680, docs/exile-ai.md § Places in the story). A lead whose fact happened at a
//! place the history made is pinned to it ([`Role::Site`]): the field a parent fell on, the ruin or field an heirloom
//! was lost in, else the tomb of the heirloom's maker. A town razed or ravaged within memory is a board job for the
//! nearest living town, which took its people. A beast that still raids is a bounty for the house it last wronged.

use super::director::Config;
use super::hooks::{Casting, r, realm_liege, seat_town};
use super::legacies::lord_of;
use super::model::{ArcShape, Archetype, Cast, Hook, HookKind, Lead, Role};
use super::refs::Ref;
use super::world::StoryWorld;
use crate::realm::event::{Death, Event};
use crate::realm::ids::{HouseId, PersonId};
use crate::realm::model::{How, Site, SiteKind};
use std::collections::{BTreeMap, BTreeSet};

/// What a place adds to a lead's weight: the history left something to stand in.
pub const PLACE_WEIGHT: i32 = 5;

pub(super) fn find(w: &StoryWorld, cfg: &Config, out: &mut Vec<Lead>) {
    pin(w, out);
    ruins(w, cfg, out);
    lairs(w, out);
}

/// A site worth going to: not a standing town, but a ruin, a field, a tomb.
pub fn storied(s: &Site) -> bool {
    match s.kind {
        SiteKind::Seat | SiteKind::Hamlet => !s.standing(),
        SiteKind::Battlefield
        | SiteKind::Tomb
        | SiteKind::Watchtower
        | SiteKind::Vault
        | SiteKind::Shrine
        | SiteKind::Camp
        | SiteKind::Lair => true,
        SiteKind::Mine | SiteKind::OrderHouse | SiteKind::Road | SiteKind::Bridge => false,
    }
}

fn pin(w: &StoryWorld, out: &mut [Lead]) {
    let mut tombs: BTreeMap<PersonId, &Site> = BTreeMap::new();
    for e in w.history() {
        if let Event::PersonDied { person, .. } = e.what
            && let Some(s) = e.head.site.and_then(|s| w.site(s)).filter(|s| s.kind == SiteKind::Tomb)
        {
            tombs.insert(person, s);
        }
    }
    for l in out.iter_mut() {
        if l.has(Role::Site) {
            continue;
        }
        let mut at = w.event(l.hook.event).and_then(|e| e.head.site).and_then(|s| w.site(s)).filter(|s| storied(s));
        if at.is_none() && l.archetype == Archetype::Recovery {
            at = l
                .role(Role::Prize)
                .and_then(|p| match *p {
                    Ref::ArtifactRef { id } => w.artifact(id),
                    _ => None,
                })
                .and_then(|a| tombs.get(&a.maker).copied());
        }
        let Some(site) = at else { continue };
        l.cast.push(Cast { role: Role::Site, reference: Ref::site(site.id) });
        l.weight += PLACE_WEIGHT;
    }
}

/// A town razed or ravaged within memory: its survivors went to the nearest living town, whose lord asks.
fn ruins(w: &StoryWorld, cfg: &Config, out: &mut Vec<Lead>) {
    for s in w.s.sites.values() {
        let Some(f) = s.fell.as_ref().filter(|_| s.settlement()) else { continue };
        if (f.how != How::Razed && f.how != How::Ravaged) || !w.within(f.by.turn, cfg.memory_years) {
            continue;
        }
        let town = w
            .w
            .towns
            .iter()
            .filter(|t| lord_of(w, t.land).is_some())
            .min_by_key(|t| (w.ix.geo.hops(s.land, t.land), t.id));
        let Some(town) = town else { continue };
        let lord = lord_of(w, town.land).expect("a lord");
        let razer = w
            .event(f.by.event_id)
            .filter(|e| matches!(e.what, Event::SiteFell { .. }))
            .and_then(|e| e.head.causes.first())
            .and_then(|c| w.event(c.event_id))
            .filter(|e| matches!(e.what, Event::SiegeSettled { .. }))
            .and_then(|e| w.ruler(HouseId::new(e.figure(0))))
            .filter(|p| p.house != lord.house);
        let k = Casting::default()
            .put(Role::Patron, r(lord))
            .put(Role::Town, Ref::town(town.id))
            .put(Role::Site, Ref::site(s.id))
            .opt(Role::Place, w.at_land(s.land))
            .opt(Role::Home, seat_town(w, lord.house).filter(|t| t.v() != town.id.v))
            .opt(Role::Liege, realm_liege(w, lord.house))
            .opt(Role::Target, razer.map(r));
        if !k.has(Role::Place) {
            continue;
        }
        out.push(Lead {
            hook: Hook { kind: HookKind::TownRuined, event: f.by.event_id, turn: f.by.turn },
            archetype: Archetype::Board,
            subject: format!("ruin:{}", s.id.v),
            cast: k.list(),
            shapes: vec![ArcShape::Restoration],
            weight: 30 + PLACE_WEIGHT + w.recency(f.by.turn),
        });
    }
}

/// A beast that still lives and has raided a house whose ruler lives: the latest such raid's house asks, for the town
/// it fell on (or its own seat when that town is gone); its kin the beast killed are the fallen.
fn lairs(w: &StoryWorld, out: &mut Vec<Lead>) {
    for b in w.s.beasts.values() {
        if !b.alive() {
            continue;
        }
        let mut last = None;
        let mut raids = BTreeSet::new();
        for e in w.history() {
            let Event::BeastRaided { beast, town, wronged, .. } = e.what else { continue };
            if beast != b.id {
                continue;
            }
            raids.insert(e.head.id);
            if wronged.and_then(|h| w.ruler(h)).is_some() {
                last = Some((e, town, wronged.expect("wronged")));
            }
        }
        let Some((raid, raided, h)) = last else { continue };
        let lord = w.ruler(h).expect("a ruler");
        let town = w.town(raided).map(|t| Ref::town(t.id)).or_else(|| seat_town(w, h));
        let fallen = w
            .history()
            .iter()
            .filter(|e| match e.what {
                Event::PersonDied { person, death: Death::Beast } => {
                    w.house_of(person) == Some(h)
                        && (e.head.site == Some(b.lair) || e.head.causes.iter().any(|c| raids.contains(&c.event_id)))
                }
                _ => false,
            })
            .last()
            .and_then(|e| match e.what {
                Event::PersonDied { person, .. } => Some(Ref::person(person)),
                _ => None,
            });
        let k = Casting::default()
            .put(Role::Patron, r(lord))
            .put(Role::Beast, Ref::beast(b.id))
            .put(Role::Site, Ref::site(b.lair))
            .opt(Role::Place, w.at_land(b.land))
            .opt(Role::Town, town)
            .opt(Role::Fallen, fallen)
            .opt(Role::Home, seat_town(w, h).filter(|t| town.is_none_or(|x| x.v() != t.v())))
            .opt(Role::Liege, realm_liege(w, h));
        if !k.has(Role::Place) || !k.has(Role::Town) {
            continue;
        }
        out.push(Lead {
            hook: Hook { kind: HookKind::BeastRaided, event: raid.head.id, turn: raid.head.turn },
            archetype: Archetype::Bounty,
            subject: format!("beast:{}", b.id.v),
            cast: k.list(),
            shapes: vec![ArcShape::Vengeance, ArcShape::Restoration],
            weight: 40 + PLACE_WEIGHT + w.recency(raid.head.turn),
        });
    }
}
