//! Lost and marriage claims lapse after their people's memory, blood after three generations (strength 3 only once
//! pressed); claims on vanished titles or held by ended houses lapse. A realm holding half a de jure duchy gains a claim
//! on the rest of it, which lapses when that is no longer true.

use super::Ctx;
use crate::realm::event::Event;
use crate::realm::ids::{HoldingId, HouseId, LandId};
use crate::realm::index::Index;
use crate::realm::model::ClaimKind;
use std::collections::BTreeSet;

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
                ClaimKind::Lost | ClaimKind::Marriage | ClaimKind::Forged => age > ix.culture_of(c.house).claim_memory,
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
