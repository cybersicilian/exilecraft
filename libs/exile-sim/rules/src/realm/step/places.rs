//! The places a season of trade and exile leaves. Two settlements on neighbouring lands whose towns trade are joined by a
//! road over the crossing between them, a bridge where that crossing is one; a sea lane makes none. A realm's
//! settlements are joined too, by roads that feed the seat above them (#1949): a barony's lands to its seat, the
//! baronies' seats to their liege's, by the feeder tree over hops on land, with a road at every crossing on the way. A
//! house driven from every land, which built a town, camps beside the last town it built; the camp is struck when it
//! holds land again or dies out.

use super::Ctx;
use crate::realm::calc::feeder::{self, Group};
use crate::realm::event::Event;
use crate::realm::ids::{LandId, TownId};
use crate::realm::index::Index;
use crate::realm::model::{Holding, How, Plan, SiteKind};
use crate::realm::world::{Crossing, TieView, TownView};
use std::collections::{BTreeMap, BTreeSet};

/// The tie at which two towns' trade wears a road: kin realms settle at 50, allies at 45.
const ROAD_TIE: i32 = 45;

pub fn run(x: &mut Ctx) {
    roads(x);
    realm_roads(x);
    camps(x);
}

fn roads(x: &mut Ctx) {
    let ix = x.ix;
    let towns: BTreeMap<TownId, &TownView> = ix.w.towns.iter().map(|t| (t.id, t)).collect();
    let mut ties: Vec<&TieView> = ix.w.ties.iter().filter(|t| t.standing >= ROAD_TIE).collect();
    ties.sort_by_key(|t| (t.a, t.b));
    for t in ties {
        let (Some(a), Some(b)) = (towns.get(&t.a), towns.get(&t.b)) else { continue };
        let (lo, hi) = (a.land.min(b.land), a.land.max(b.land));
        let Some(link) = ix.geo.land(lo).link(hi).filter(|l| lo != hi && l.crossing != Crossing::Sea) else { continue };
        let (Some(from), Some(_)) = (x.town(lo), x.town(hi)) else { continue };
        let kind = if link.crossing == Crossing::Bridge { SiteKind::Bridge } else { SiteKind::Road };
        let builder = ix.barony(lo).map_or(&from.builder, |b| &b.culture).clone();
        let road = Plan { to: Some(hi), ..Plan::new(kind, lo, None, link.feature, builder, None) };
        if x.find(&road).is_none() {
            x.deed(road, 10, &[a.id.l(), b.id.l()]);
        }
    }
}

/// Each independent realm's roads, realms in id order: along every feed of its tree, a road over each crossing on the
/// way over land, unless one is there. Lands only the sea joins get none.
fn realm_roads(x: &mut Ctx) {
    let ix = x.ix;
    let mut placed = BTreeSet::new();
    for &top in ix.tops() {
        let Some(realm) = realm(x, top, &mut placed) else { continue };
        for f in feeder::feeds(std::slice::from_ref(&realm.group), |a, b| f64::from(ix.geo.road_hops(a, b))) {
            for w in ix.geo.way(f.from, f.to).windows(2) {
                let (lo, hi) = (w[0].min(w[1]), w[0].max(w[1]));
                // A survey can leave a link one way only, and the way may have walked it from the higher land: read it
                // either way round (it panicked a world's history at season 504, 2026-12-08).
                let Some(link) = ix.geo.land(lo).link(hi).or_else(|| ix.geo.land(hi).link(lo)) else { continue };
                let kind = if link.crossing == Crossing::Bridge { SiteKind::Bridge } else { SiteKind::Road };
                let builder = ix.barony(lo).map_or(&top.culture, |b| &b.culture).clone();
                let road = Plan { to: Some(hi), ..Plan::new(kind, lo, None, link.feature, builder, None) };
                if x.find(&road).is_none() {
                    x.deed(road, 10, &[top.id.l()]);
                }
            }
        }
    }
}

/// A holding's settled lands as a group under its capital land, with the people of that land.
struct Realm {
    group: Group<LandId>,
    people: i32,
}

/// A holding's group: its own lands with a standing settlement (each land once, in id order) and its vassals' groups
/// (in id order), under the seat when a settlement stands there, else the capital of the vassal holding the seat, else
/// its most-peopled land or vassal capital (the lower land between equals). None when it has no settlement.
fn realm(x: &Ctx, h: &Holding, placed: &mut BTreeSet<LandId>) -> Option<Realm> {
    let ix = x.ix;
    let mut lands = h.lands.clone();
    lands.sort();
    let mut own = Vec::new();
    for l in lands {
        if x.town(l).is_some() && placed.insert(l) {
            own.push(l);
        }
    }
    let mut vassals: Vec<&Holding> = ix.vassals(h).to_vec();
    vassals.sort_by_key(|v| v.id);
    let mut parts: Vec<(Realm, &Holding)> = Vec::new();
    for v in vassals {
        if let Some(r) = realm(x, v, placed) {
            parts.push((r, v));
        }
    }
    if own.is_empty() && parts.is_empty() {
        return None;
    }
    let seat = ix.seat(h);
    let mut capital: Option<LandId> = None;
    let mut people = -1;
    if own.contains(&seat) {
        capital = Some(seat);
        people = land_people(ix, seat);
    } else if let Some((r, _)) = parts.iter().find(|(_, v)| ix.lands(v).contains(&seat)) {
        capital = Some(r.group.capital);
        people = r.people;
    }
    if capital.is_none() {
        for &l in &own {
            let p = land_people(ix, l);
            if p > people || (p == people && capital.is_none_or(|c| l < c)) {
                capital = Some(l);
                people = p;
            }
        }
        for (r, _) in &parts {
            let l = r.group.capital;
            if r.people > people || (r.people == people && capital.is_none_or(|c| l < c)) {
                capital = Some(l);
                people = r.people;
            }
        }
    }
    let capital = capital.expect("a holding with a settlement has a capital");
    let groups = parts.into_iter().map(|(r, _)| r.group).collect();
    Some(Realm { group: Group { capital, places: own, parts: groups }, people })
}

fn land_people(ix: &Index, land: LandId) -> i32 {
    ix.towns(land).iter().map(|t| t.population).sum()
}

fn camps(x: &mut Ctx) {
    let ix = x.ix;
    for h in ix.s.houses.values() {
        let exiled = h.living()
            && ix.culture_of(h.id).landed
            && ix.realm(h.id).is_none()
            && !ix.members(h.id).is_empty();
        match ix.sites().of(h.id, SiteKind::Camp) {
            Some(camp) if !exiled => {
                let head = x.head(5, camp.land, &[], &[h.id.l()]).at_site(camp);
                x.emit(head, Event::SiteFell { site: camp.id, how: How::Abandoned });
            }
            None if exiled => {
                if let Some(town) = ix.sites().built_by(h.id).iter().rev().find(|s| s.settlement()) {
                    let camp = Plan::new(SiteKind::Camp, town.land, None, None, h.culture.clone(), Some(h.id));
                    x.deed(camp, 15, &[h.id.l()]);
                }
            }
            _ => {}
        }
    }
}
