//! Realms that stand well together and share a marriage or an enemy ally; alliances that sour break, and the betrayed
//! side swears a grudge. Grudges cool by their people's decay, never below 10 while the wronged lives.

use super::{Ctx, vitals};
use crate::realm::event::{Event, HeatDrift};
use crate::realm::ids::{HouseId, LandId};
use crate::realm::index::Index;
use crate::realm::model::{GrudgeTag, Pact, PactKind};
use std::collections::BTreeSet;

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let ruling: BTreeSet<HouseId> = ix.tops().iter().filter_map(|t| ix.house_of(t)).collect();
    let realms: Vec<HouseId> = ruling.into_iter().collect();
    for (i, a) in realms.iter().enumerate() {
        for b in &realms[i + 1..] {
            pair(x, *a, *b);
        }
    }
    let mut heats = vec![];
    for g in ix.s.grudges.values() {
        let mut heat = g.heat - ix.culture_of(g.holder).grudge_decay;
        if g.wronged.and_then(|w| ix.living(w)).is_some() {
            heat = heat.max(10);
        }
        if heat <= 0 || !ix.house(g.holder).living() {
            let head = x.head(5, LandId::NONE, &[g.cause], &[g.holder.l(), g.against.l()]);
            x.emit(head, Event::GrudgeFaded { grudge: g.id });
        } else if heat != g.heat {
            heats.push(HeatDrift { id: g.id, heat: heat.min(100) });
        }
    }
    if !heats.is_empty() {
        let head = x.head(0, LandId::NONE, &[], &[]);
        x.emit(head, Event::Drifted { holdings: vec![], heats, folded: vec![] });
    }
}

fn pair(x: &mut Ctx, a: HouseId, b: HouseId) {
    let ix = x.ix;
    let r = ix.tie(a, b);
    let allied = ix.allied(a, b);
    let at = vitals::home(ix, a);
    if allied && r < 20 {
        let (pa, pb) = (ix.realm_power(a), ix.realm_power(b));
        let a_breaks = pa > pb || (pa == pb && a < b);
        let (breaker, other) = if a_breaks { (a, b) } else { (b, a) };
        let head = x.head(40, at, &[], &[breaker.l(), other.l()]);
        let cause = x.emit(head, Event::PactBroken { breaker, other, kind: PactKind::Alliance });
        x.grudge(other, breaker, GrudgeTag::Betrayed, 70, ix.ruler_id(other), cause, at);
    } else if !allied && r >= 60 && !ix.at_war(a, b) {
        let married = married(ix, a, b);
        if married || ix.shared_enemy(a, b) {
            let pact = Pact::new(a, b, PactKind::Alliance, x.turn + x.t.alliance_turns, married);
            let head = x.head(25, at, &[], &[a.l(), b.l()]);
            x.emit(head, Event::PactMade { pact });
        }
    }
}

/// Whether a living couple joins the two houses.
fn married(ix: &Index, a: HouseId, b: HouseId) -> bool {
    ix.members(a).iter().filter_map(|p| p.spouse).filter_map(|s| ix.living(s)).any(|s| s.house == b)
}
