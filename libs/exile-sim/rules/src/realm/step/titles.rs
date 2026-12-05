//! A ruler whose realms hold half a de jure duchy or kingdom creates or usurps it (the old holder keeps a LOST claim); a
//! vassal that has long outgrown its unloved liege rises to independence a rank up; a higher title with no holder or no
//! vassals dissolves. One title change per house per season.

use super::ctx::{Ctx, sal};
use crate::realm::event::Event;
use crate::realm::ids::{HoldingId, HouseId, LandId};
use crate::realm::model::{ClaimKind, Holding, Rank};
use std::collections::BTreeSet;

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let mut touched: BTreeSet<HoldingId> = BTreeSet::new();
    for h in ix.s.holdings.values() {
        let empty = h.rank != Rank::Barony && (h.holder.is_none() || ix.vassals(h).is_empty());
        if empty && !h.chartered {
            touched.insert(h.id);
            let head = x.head(sal(50, h.rank), ix.seat(h), &[], &[h.id.l()]);
            x.emit(head, Event::Dissolved { holding: h.id });
        }
    }
    let mut acted = BTreeSet::new();
    for t in ix.tops() {
        if let Some(h) = ix.house_of(t)
            && acted.insert(h)
            && !touched.contains(&t.id)
        {
            claim_title(x, h, &mut touched);
        }
    }
    for v in ix.s.holdings.values() {
        let Some(l) = v.liege else { continue };
        if v.outgrow_seasons >= x.t.outgrow_turns && !touched.contains(&v.id) && !touched.contains(&l) {
            touched.insert(v.id);
            elevate(x, v, &mut touched);
        }
    }
}

/// A title no one has held long: its opinions and counters start afresh.
fn raised(id: HoldingId, rank: Rank, liege: Option<HoldingId>, of: &Holding, legitimacy: i32) -> Holding {
    Holding {
        id,
        rank,
        lands: vec![],
        liege,
        holder: of.holder,
        culture: of.culture.clone(),
        opinion: 30,
        low_seasons: 0,
        tithe_rate_permille: 0,
        legitimacy,
        chartered: false,
        outgrow_seasons: 0,
    }
}

fn claim_title(x: &mut Ctx, house: HouseId, touched: &mut BTreeSet<HoldingId>) {
    let ix = x.ix;
    let dj = &ix.s.de_jure;
    let realms = ix.realms(house);
    let mine: BTreeSet<LandId> = realms.iter().flat_map(|r| ix.lands(r).to_vec()).collect();
    let seat = realms[0];
    for title in dj.titles() {
        let lands = dj.lands(title);
        let held = lands.iter().filter(|l| mine.contains(l)).count();
        if touched.contains(&title) || held * 2 < lands.len() {
            continue;
        }
        let existing = ix.holding(title);
        let old = existing.and_then(|h| ix.house_of(h));
        if old == Some(house) {
            continue;
        }
        let rank = dj.rank_of(title);
        let below = realms.iter().filter(|r| r.rank < rank && !touched.contains(&r.id));
        let rehomed: Vec<HoldingId> =
            below.filter(|r| ix.lands(r).iter().any(|l| lands.contains(l))).map(|r| r.id).collect();
        if existing.map_or(rehomed.is_empty(), |h| h.chartered) {
            continue;
        }
        let over = realms.iter().find(|r| r.rank > rank).map(|r| r.id);
        let made = match existing {
            None => raised(title, rank, over, seat, 80),
            Some(h) => h.clone().with_holder(seat.holder, 60).with_liege(over, 30, 0),
        };
        touched.insert(title);
        touched.extend(&rehomed);
        let loud = sal(if existing.is_none() { 55 } else { 60 }, rank);
        let head = x.head(loud, ix.seat(seat), &[], &[house.l(), title.l()]);
        let from = existing.and_then(|h| h.holder);
        let cause = x.emit(head, Event::Usurped { title: made, from, rehomed });
        if let Some(o) = old {
            x.claim(o, title, ClaimKind::Lost, 2, Some(cause));
        }
        return;
    }
}

fn elevate(x: &mut Ctx, v: &Holding, touched: &mut BTreeSet<HoldingId>) {
    let ix = x.ix;
    let dj = &ix.s.de_jure;
    let up = match v.rank {
        Rank::Barony => dj.duchy_of(v.lands[0]),
        Rank::Duchy => dj.kingdom_of(v.id),
        Rank::Kingdom => None,
    };
    let free = up.filter(|id| ix.holding(*id).is_none() && !touched.contains(id));
    let created = free.map(|id| raised(id, v.rank.up(), None, v, 70));
    touched.extend(free);
    let shown = created.as_ref().map_or(v.rank, |c| c.rank);
    let head = x.head(sal(60, shown), ix.seat(v), &[], &[v.id.l()]);
    x.emit(head, Event::Elevated { holding: v.id, created });
}
