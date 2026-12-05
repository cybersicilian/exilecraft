//! Each vassal's opinion of its liege moves part of the way to a target built from the tithe, kinship, distance, the
//! liege's wars, famine help, legitimacy and grudges. Drift is state, not news: it rides in one quiet event.

use super::Ctx;
use crate::realm::event::{Event, HoldingDrift};
use crate::realm::ids::LandId;
use crate::realm::index::Index;
use crate::realm::model::{ClaimKind, Holding, Person};
use crate::realm::people::TraitTag;

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let mut holdings = vec![];
    for v in ix.s.holdings.values() {
        let Some(l) = ix.liege(v) else { continue };
        if l.holder == v.holder {
            continue;
        }
        let (Some(vp), Some(lp)) = (ix.holder(v), ix.holder(l)) else { continue };
        let gap = target(ix, v, l, vp, lp) - v.opinion;
        let opinion = (v.opinion + gap * x.t.opinion_pct / 100).clamp(-100, 100);
        let low_seasons = if opinion <= x.t.low_opinion { v.low_seasons + 1 } else { 0 };
        let outgrown = ix.own(v) * 2 > ix.own(l) * 3 && opinion < 0;
        let outgrow_seasons = if outgrown { v.outgrow_seasons + 1 } else { 0 };
        if (opinion, low_seasons, outgrow_seasons) != (v.opinion, v.low_seasons, v.outgrow_seasons) {
            holdings.push(HoldingDrift { id: v.id, opinion, low_seasons, outgrow_seasons });
        }
    }
    if !holdings.is_empty() {
        let head = x.head(0, LandId::NONE, &[], &[]);
        x.emit(head, Event::Drifted { holdings, heats: vec![], folded: vec![] });
    }
}

/// The opinion this vassal drifts toward.
fn target(ix: &Index, v: &Holding, l: &Holding, vp: &Person, lp: &Person) -> i32 {
    let vc = ix.culture(&v.culture);
    let (vh, lh) = (vp.house, lp.house);
    let fair = vc.fair_tithe.max(1);
    let mut t = vc.baseline;
    t += 12 * TraitTag::affinity(&vp.traits, &lp.traits);
    t -= 60 * (v.tithe_rate_permille - fair).max(0) / fair;
    if ix.s.claims.values().any(|c| c.house == vh && c.on == l.id) {
        t -= 25;
    }
    if kin(ix, vp, lp) {
        t += 20;
    }
    t -= 4 * (ix.geo.hops(ix.seat(l), ix.seat(v)) - 2).max(0);
    let direct = ix.vassals(l).iter().filter(|h| h.holder != l.holder).count() as i32;
    t -= 5 * (direct - 3 - i32::from(lp.has(TraitTag::Just))).max(0);
    let recent = || ix.s.claims.values().filter(|c| c.kind == ClaimKind::Lost && c.since_turn >= ix.turn() - 4);
    if recent().any(|c| ix.holding(c.on).and_then(|on| ix.house_of(on)) == Some(lh)) {
        t += 15;
    }
    if recent().any(|c| c.house == lh) {
        t -= 20;
    }
    if ix.seat_town(v).is_some_and(|s| s.fed_permille < 600) {
        let aided = ix.seat_town(l).is_some_and(|s| s.stock_days >= 8);
        t += if aided { 25 } else { -30 };
    }
    t -= (100 - l.legitimacy) * 3 / 10;
    t -= ix.heat(vh, lh) / 10;
    t.clamp(-100, 100)
}

/// Close kin (parent, child, sibling, spouse) or married into each other's house; a distant cousin is not.
fn kin(ix: &Index, a: &Person, b: &Person) -> bool {
    let spouse_house = |p: &Person| p.spouse.and_then(|s| ix.person(s)).map(|s| s.house);
    a.spouse == Some(b.id)
        || [a.father, a.mother].contains(&Some(b.id))
        || [b.father, b.mother].contains(&Some(a.id))
        || (a.father.is_some() && a.father == b.father)
        || spouse_house(a) == Some(b.house)
        || spouse_house(b) == Some(a.house)
}
