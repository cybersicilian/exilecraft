//! A full, fed realm (people at 80% of its lands' capacity, fed 900‰ or better) sends settlers to the free site on
//! unheld land beside it that its people want most. A land of its own whose town was razed or ravaged is settled again a
//! generation later, full realm or not, under the barony it still holds; no one builds on a ruin within living memory.
//! The founding is placed at the site's feature, and leaves a hamlet site there (and a mine when the feature is an ore
//! body). A younger child of the house holds the new barony. At most one per realm per season; never for a landless
//! people.

use super::{Ctx, heirs, tithe};
use crate::realm::calc::ground;
use crate::realm::event::Event;
use crate::realm::ids::{HoldingId, LandId, SiteId};
use crate::realm::index::Index;
use crate::realm::model::{Holding, Plan, Rank, Site, SiteKind};
use crate::realm::people::Culture;
use crate::realm::world::{FeatureKind, Land, SiteSlot, TownView};
use std::collections::BTreeSet;

/// Seasons a ruined land lies empty before its survivors go back: a generation, 20 years.
const GENERATION: i32 = 80;
/// Seasons a ruin is remembered, and left alone: 30 years, as long as the director's memory.
const MEMORY: i32 = 120;

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let mut taken: BTreeSet<LandId> = BTreeSet::new();
    let mut done = BTreeSet::new();
    for realm in ix.tops() {
        let Some(h) = ix.house_of(realm) else { continue };
        let cu = ix.culture_of(h);
        if !done.insert(h) || x.player(h) || !cu.landed {
            continue;
        }
        let lands = ix.lands(realm);
        let home = home(x, cu, &lands, &taken);
        if home.is_none() && !full(ix, &lands) {
            continue;
        }
        let Some((land, slot)) = home.or_else(|| away(x, cu, &lands, &taken)) else { continue };
        let held = ix.barony(land.id);
        let survivor = held.and_then(|b| ix.holder(b)).filter(|p| p.alive());
        let Some(founder) = survivor.or_else(|| heirs::cadet(ix, h, realm)).map(|p| p.id) else { continue };
        taken.insert(land.id);
        let barony = match held {
            Some(b) if b.holder == Some(founder) => b.clone(),
            Some(b) => b.clone().with_holder(Some(founder), 50),
            None => {
                let vassal = realm.rank != Rank::Barony;
                Holding {
                    id: HoldingId::new(x.new_id()),
                    rank: Rank::Barony,
                    lands: vec![land.id],
                    liege: vassal.then_some(realm.id),
                    holder: Some(founder),
                    culture: cu.id.clone(),
                    opinion: 50,
                    low_seasons: 0,
                    tithe_rate_permille: if vassal { tithe::rate_for(ix, realm, cu) } else { 0 },
                    legitimacy: 100,
                    chartered: false,
                    outgrow_seasons: 0,
                }
            }
        };
        let site = SiteId::new(x.new_id());
        let head = x.head(35, land.id, &[], &[founder.l(), barony.id.l()]).at_new(slot.feature, site);
        let cause = x.emit(head, Event::HamletFounded { land: land.id, site: slot.index, barony });
        let plan = |kind, slot_index| Plan::new(kind, land.id, slot_index, slot.feature, cu.id.clone(), Some(h));
        x.site(site, plan(SiteKind::Hamlet, Some(slot.index)), cause, 0, &[]);
        if slot.feature.is_some_and(|f| land.feature(f).kind == FeatureKind::Ore) {
            let mine = SiteId::new(x.new_id());
            x.site(mine, plan(SiteKind::Mine, None), cause, 0, &[]);
        }
    }
}

/// Whether a realm's people fill their lands, and are fed.
fn full(ix: &Index, lands: &[LandId]) -> bool {
    let towns: Vec<&TownView> = lands.iter().flat_map(|l| ix.towns(*l)).copied().collect();
    let people: i64 = towns.iter().map(|t| i64::from(t.population)).sum();
    let room: i64 = lands.iter().map(|l| i64::from(ix.geo.land(*l).capacity)).sum();
    let fed: i64 = towns.iter().map(|t| i64::from(t.fed_permille)).sum();
    people * 10 >= room * 8 && fed / (towns.len().max(1) as i64) >= 900
}

/// The site on unheld land beside the realm that its people want most.
fn away<'x>(
    x: &Ctx<'x, '_>,
    cu: &Culture,
    lands: &[LandId],
    taken: &BTreeSet<LandId>,
) -> Option<(&'x Land, &'x SiteSlot)> {
    let ix = x.ix;
    let free = |l: &&Land| !l.free_sites.is_empty() && ix.barony(l.id).is_none() && !taken.contains(&l.id);
    let beside = |l: &&Land| lands.iter().any(|m| ix.geo.adjacent(*m, l.id));
    ground::best_site(cu, ix.geo.lands().iter().filter(free).filter(beside), |l, s| open(x, l, s))
}

/// A land of the realm's own whose town is gone: a generation after it fell its survivors go back, before the realm
/// reaches for new land: to the very place it stood once no one living remembers the ruin, else to another free site.
fn home<'x>(
    x: &Ctx<'x, '_>,
    cu: &Culture,
    lands: &[LandId],
    taken: &BTreeSet<LandId>,
) -> Option<(&'x Land, &'x SiteSlot)> {
    let ix = x.ix;
    let grieved = |s: &&Site| s.settlement() && s.fell.as_ref().is_some_and(|f| x.turn - f.by.turn < GENERATION);
    let empty = |l: &LandId| {
        ix.towns(*l).is_empty() && !taken.contains(l) && !ix.sites().on(*l).iter().copied().any(|s| grieved(&s))
    };
    let own: Vec<&Land> = lands.iter().filter(|l| empty(l)).map(|l| ix.geo.land(*l)).collect();
    let again = |l: &Land, s: &SiteSlot| open(x, l, s) && stood(ix, l, s).next().is_some();
    let again = ground::best_site(cu, own.iter().copied(), again);
    again.or_else(|| ground::best_site(cu, own.iter().copied(), |l, s| open(x, l, s)))
}

/// Settlers build on no ruin within living memory, so a fresh one stays a place to find, and on no ruin a beast dens
/// in; a ruin everyone has forgotten is a site like any other.
fn open(x: &Ctx, l: &Land, s: &SiteSlot) -> bool {
    let ix = x.ix;
    let forgotten = |k: &Site| k.fell.as_ref().is_some_and(|f| x.turn - f.by.turn > MEMORY);
    let mut dens = ix.s.beasts.values().filter(|b| b.alive()).map(|b| ix.sites().get(b.lair));
    stood(ix, l, s).all(forgotten) && !dens.any(|k| k.land == l.id && k.slot == Some(s.index))
}

/// The settlements that ever stood at this site.
fn stood<'i>(ix: &'i Index, l: &Land, s: &SiteSlot) -> impl Iterator<Item = &'i Site> {
    let slot = Some(s.index);
    ix.sites().on(l.id).iter().copied().filter(move |k| k.settlement() && k.slot == slot)
}
