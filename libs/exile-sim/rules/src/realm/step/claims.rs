//! Lost and marriage claims lapse after their people's memory, blood after three generations (strength 3 only once
//! pressed); claims on vanished titles or held by ended houses lapse. A realm holding half a de jure duchy gains a claim
//! on the rest of it, which lapses when that is no longer true. A crafty or ambitious ruler now and then forges a claim
//! on a neighbour's barony in reach, by the same rule a player's fabricate follows (#2312).

use super::Ctx;
use crate::realm::event::Event;
use crate::realm::ids::{HoldingId, HouseId, LandId};
use crate::realm::index::Index;
use crate::realm::model::{Claim, ClaimKind, GrudgeTag, Holding, Rank};
use crate::realm::people::TraitTag;
use std::collections::BTreeSet;

/// Seasons a house waits between forged claims.
const FORGE_GAP: i32 = 4;
/// Chance a forgery is found out and the wronged house swears a grudge, permille.
const FORGE_FOUND_PERMILLE: i32 = 250;
/// How hot a forgery's grudge runs.
const FORGE_HEAT: i32 = 40;
/// Chance a crafty or ambitious ruler forges a claim in a season, permille.
const FORGE_PERMILLE: i32 = 40;

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let de_jure = de_jure(ix);
    let mut have = BTreeSet::new();
    for c in ix.s.claims.values() {
        let on = ix.holding(c.on);
        let age = x.turn - c.since_turn;
        if c.kind == ClaimKind::DeJure {
            have.insert((c.house, c.on));
        }
        let lapse = match on {
            Some(on) if ix.house(c.house).living() && ix.house_of(on) != Some(c.house) => match c.kind {
                ClaimKind::Lost | ClaimKind::Marriage | ClaimKind::Forged | ClaimKind::Tribute => age > ix.culture_of(c.house).claim_memory,
                ClaimKind::Blood => c.strength < 3 && age > x.t.blood_lapse,
                ClaimKind::DeJure => !de_jure.contains(&(c.house, c.on)),
            },
            _ => true,
        };
        if lapse {
            let at = on.map_or(LandId::NONE, |h| ix.seat(h));
            let head = x.head(5, at, &[c.cause], &[c.house.l(), c.on.l()]);
            x.emit(head, Event::ClaimLapsed { house: c.house, on: c.on, kind: c.kind });
        }
    }
    for (house, on) in de_jure.difference(&have) {
        x.claim(*house, *on, ClaimKind::DeJure, 1, None);
    }
    forgeries(x, &de_jure);
}

/// Each realm whose ruler is crafty or ambitious and no player leads may, by the dice, forge a claim on a barony of
/// another realm within reach of its seat, one it has no claim on (nor gains a de jure one on this season).
fn forgeries(x: &mut Ctx, de_jure: &BTreeSet<(HouseId, HoldingId)>) {
    let ix = x.ix;
    for t in ix.tops() {
        let Some(r) = ix.holder(t) else { continue };
        let h = r.house;
        if x.player(h) || ix.realm(h).is_none_or(|m| m.id != t.id) {
            continue;
        }
        if !r.has(TraitTag::Crafty) && !r.has(TraitTag::Ambitious) {
            continue;
        }
        if !x.chance(h.l(), 2, FORGE_PERMILLE) {
            continue;
        }
        let home = ix.seat(t);
        let within: Vec<&Holding> =
            ix.s.holdings
                .values()
                .filter(|g| g.rank == Rank::Barony && !de_jure.contains(&(h, g.id)) && forgeable(x, h, g, home))
                .collect();
        if !within.is_empty() {
            let g = within[x.pick(h.l(), 3, within.len())];
            forge(x, h, g);
        }
    }
}

/// Whether `h` may forge a claim on `g` from `home`: a holding of another realm within reach, on which the house holds
/// no claim, and no forgery of its own in the last `FORGE_GAP` seasons.
pub(super) fn forgeable(x: &Ctx, h: HouseId, g: &Holding, home: LandId) -> bool {
    let ix = x.ix;
    if ix.house_of(ix.top(g)) == Some(h) || ix.house_of(g) == Some(h) {
        return false;
    }
    let recent = |c: &Claim| c.kind == ClaimKind::Forged && c.since_turn > x.turn - FORGE_GAP;
    if ix.s.claims.values().filter(|c| c.house == h).any(|c| c.on == g.id || recent(c)) {
        return false;
    }
    ix.geo.hops(home, ix.seat(g)) <= x.t.reach_hops
}

/// A forged claim; found out (by the dice), the holder's house swears a grudge.
pub(super) fn forge(x: &mut Ctx, h: HouseId, g: &Holding) {
    let ix = x.ix;
    let made = x.claim(h, g.id, ClaimKind::Forged, 1, None);
    if let Some(wronged) = ix.house_of(g)
        && x.chance(g.id.l(), 1, FORGE_FOUND_PERMILLE)
    {
        x.grudge(wronged, h, GrudgeTag::Betrayed, FORGE_HEAT, None, made, ix.seat(g));
    }
}

/// (house, barony) pairs where the house's realm holds half a de jure duchy and another realm holds the barony.
fn de_jure(ix: &Index) -> BTreeSet<(HouseId, HoldingId)> {
    let mut out = BTreeSet::new();
    for t in ix.tops() {
        let Some(h) = ix.house_of(t) else { continue };
        let mine = ix.lands(t);
        let holds = |l: &LandId| mine.binary_search(l).is_ok();
        for duchy in ix.s.de_jure.duchies.values() {
            if duchy.iter().filter(|l| holds(l)).count() * 2 < duchy.len() {
                continue;
            }
            let rest = duchy.iter().filter(|l| !holds(l)).filter_map(|l| ix.barony(*l));
            out.extend(rest.filter(|b| ix.house_of(ix.top(b)) != Some(h)).map(|b| (h, b.id)));
        }
    }
    out
}
