//! Unhappy vassals who share a grievance form a faction and demand a lower tithe; a refused faction, or a lone vassal
//! long discontent, may revolt, swearing to a friendlier rival or going free, and a strong liege answers with war. A
//! small free barony may swear to a strong friendly neighbour of its own people.

use super::ctx::{Ctx, sal};
use super::{tithe, wars};
use crate::realm::calc::power;
use crate::realm::event::Event;
use crate::realm::ids::{HoldingId, HouseId};
use crate::realm::index::Index;
use crate::realm::model::{Casus, GrudgeTag, Holding, Rank};
use crate::realm::people::TraitTag;
use crate::realm::world::OrderKind;
use std::collections::{BTreeMap, BTreeSet};

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let mut moved = BTreeSet::new();
    let mut busy = BTreeSet::new();
    for l in ix.s.holdings.values() {
        let Some(lh) = ix.house_of(l) else { continue };
        let vassals: Vec<&Holding> =
            ix.vassals(l).iter().copied().filter(|v| v.holder.is_some() && v.holder != l.holder).collect();
        let faction = faction(ix, &vassals, lh);
        let refused = faction.len() >= 2 && demand(x, l, lh, &faction);
        for v in vassals {
            let in_refused = refused && faction.iter().any(|f| f.id == v.id);
            if !in_refused && v.low_seasons < 2 {
                continue;
            }
            let rebels = if in_refused { strength(ix, &faction) } else { ix.power(v) };
            if x.roll(v.id.l(), 1) < power::revolt_chance(rebels, ix.power(l)) {
                moved.insert(v.id);
                revolt(x, v, l, lh, rebels, &mut busy);
            }
        }
    }
    fealty(x, &mut moved);
}

fn strength(ix: &Index, faction: &[&Holding]) -> i64 {
    faction.iter().map(|v| ix.power(v)).sum()
}

/// The strongest group of unhappy vassals sharing a grudge tag (an over-fair tithe counts as TAXED).
fn faction<'a>(ix: &Index<'a>, vassals: &[&'a Holding], lh: HouseId) -> Vec<&'a Holding> {
    let mut by: BTreeMap<GrudgeTag, Vec<&Holding>> = BTreeMap::new();
    for v in vassals {
        let Some(vh) = ix.house_of(v).filter(|_| v.opinion <= ix.c.tuning.faction_opinion) else { continue };
        let sworn = ix.s.grudges.values().filter(|g| g.holder == vh && g.against == lh);
        let mut tags: BTreeSet<GrudgeTag> = sworn.map(|g| g.tag).collect();
        if v.tithe_rate_permille > ix.culture(&v.culture).fair_tithe {
            tags.insert(GrudgeTag::Taxed);
        }
        for t in tags {
            by.entry(t).or_default().push(v);
        }
    }
    let mut best: Option<(i64, Vec<&Holding>)> = None;
    for group in by.into_values() {
        let p = strength(ix, &group);
        if best.as_ref().is_none_or(|(b, _)| p > *b) {
            best = Some((p, group));
        }
    }
    best.map(|(_, group)| group).unwrap_or_default()
}

/// Whether the demand was made and refused.
fn demand(x: &mut Ctx, l: &Holding, lh: HouseId, faction: &[&Holding]) -> bool {
    let ix = x.ix;
    let f = strength(ix, faction);
    let own = ix.own(l).max(1);
    if f * 2 < own {
        return false;
    }
    let members: Vec<HoldingId> = faction.iter().map(|v| v.id).collect();
    let seat = ix.seat(l);
    let power = f.min(i64::from(i32::MAX)) as i32;
    let head = x.head(sal(25, l.rank), seat, &[], &[l.id.l()]);
    let formed = Event::FactionFormed { liege: l.id, members: members.clone(), tag: GrudgeTag::Taxed, power };
    let formed = x.emit(head, formed);
    let proud = ix.holder(l).is_some_and(|p| p.has(TraitTag::Proud));
    let grant = match x.player(lh) {
        true => x.order(lh, OrderKind::Grant).is_some(),
        false => f * 10 >= own * 8 || (!proud && f * 100 >= own * 35),
    };
    let head = x.head(sal(30, l.rank), seat, &[formed], &[l.id.l()]);
    if grant {
        x.emit(head, Event::DemandGranted { liege: l.id, members });
        return false;
    }
    let refused = x.emit(head, Event::DemandRefused { liege: l.id, members });
    for v in faction {
        if let Some(vh) = ix.house_of(v) {
            x.grudge(vh, lh, GrudgeTag::Taxed, 40, v.holder, refused, ix.seat(v));
        }
    }
    true
}

fn revolt(x: &mut Ctx, v: &Holding, l: &Holding, lh: HouseId, rebels: i64, busy: &mut BTreeSet<HouseId>) {
    let ix = x.ix;
    let Some(vh) = ix.house_of(v) else { return };
    let mut to: Option<(i32, &Holding, HouseId)> = None;
    for t in ix.tops() {
        let Some(th) = ix.house_of(t).filter(|th| *th != lh && *th != vh) else { continue };
        if t.rank <= v.rank || ix.top(l).id == t.id {
            continue;
        }
        let mine = ix.lands(v);
        let near = ix.lands(t).iter().any(|a| mine.iter().any(|b| ix.geo.hops(*a, *b) <= 1));
        let tie = ix.tie(vh, th);
        if near && tie > to.map_or(19, |(best, _, _)| best) {
            to = Some((tie, t, th));
        }
    }
    let rate = to.map_or(0, |(_, t, _)| tithe::rate_for(ix, t, ix.culture(&v.culture)));
    let head = x.head(sal(55, v.rank), ix.seat(v), &[], &[vh.l(), v.id.l(), l.id.l()]);
    let what = Event::Revolted { rebel: v.id, old_liege: l.id, new_liege: to.map(|(_, t, _)| t.id), rate };
    let cause = x.emit(head, what);
    // After the fold the rebel's top is the new liege's realm (its holder is untouched this step), or itself.
    let foe = to.map_or(vh, |(_, _, th)| th);
    let at_peace = |h| !busy.contains(&h) && ix.war_of(h).is_none();
    if at_peace(lh) && at_peace(foe) && !x.player(lh) && ix.power(ix.top(l)) * 2 >= rebels * 3 {
        busy.extend([lh, foe]);
        wars::declare(x, lh, foe, v, Casus::Revolt, Some(cause));
    }
}

fn fealty(x: &mut Ctx, moved: &mut BTreeSet<HoldingId>) {
    let ix = x.ix;
    for b in ix.tops() {
        if b.rank != Rank::Barony || moved.contains(&b.id) {
            continue;
        }
        let Some(bh) = ix.house_of(b).filter(|h| !x.player(*h) && ix.war_of(*h).is_none()) else { continue };
        for n in ix.tops() {
            let Some(nh) = ix.house_of(n).filter(|h| *h != bh) else { continue };
            if n.rank == Rank::Barony || n.culture != b.culture || ix.power(b) * 10 >= ix.power(n) * 3 {
                continue;
            }
            let next = ix.lands(n).iter().any(|a| ix.geo.adjacent(*a, b.lands[0]));
            if !next || ix.tie(bh, nh) <= 30 {
                continue;
            }
            if x.chance(b.id.l(), 2, x.t.fealty_permille) {
                let head = x.head(sal(35, b.rank), ix.seat(b), &[], &[bh.l(), b.id.l(), n.id.l()]);
                let rate = tithe::rate_for(ix, n, ix.culture(&b.culture));
                x.emit(head, Event::SworeFealty { vassal: b.id, liege: n.id, opinion: 20, rate });
                moved.insert(b.id);
            }
            break;
        }
    }
}
