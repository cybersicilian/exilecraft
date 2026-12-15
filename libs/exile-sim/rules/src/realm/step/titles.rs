//! A ruler whose realms hold half a de jure duchy or kingdom creates or usurps it (the old holder keeps a LOST claim); a
//! vassal that has long outgrown its unloved liege rises to independence a rank up; a higher title with no holder or no
//! vassals dissolves. One title change per house per season. Each spring a duke or king who holds more baronies himself
//! than his rank keeps grants the farthest to a reeve's family (the demesne limit, #1562).

use super::ctx::{Ctx, sal};
use super::{court, succession, tithe};
use crate::realm::event::{Event, Why};
use crate::realm::ids::{HoldingId, HouseId, LandId};
use crate::realm::model::{ClaimKind, Holding, Rank};
use std::collections::BTreeSet;

/// The demesne limit (Ian, 2026-12-14, #1562): the baronies a duke and a king keep in their own hand. Without it a
/// conqueror held every barony himself, no vassal was left to revolt and some histories ended as one realm.
const DUKE_KEEPS: usize = 3;
const KING_KEEPS: usize = 5;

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
    if x.turn.rem_euclid(4) == 0 {
        demesne(x, &mut touched);
    }
}

/// The demesne limit: a duke or king holding more baronies himself than his rank keeps grants one each spring, the
/// farthest from his seat (the higher id on a tie), to a reeve's family raised there, sworn to the liege the barony had
/// (to his own first title if it had none). Never the barony his seat stands in, never a player's (a player grants
/// their own), and nothing while a title of his changes this season.
fn demesne(x: &mut Ctx, touched: &mut BTreeSet<HoldingId>) {
    let ix = x.ix;
    let mut seen = BTreeSet::new();
    for t in ix.s.holdings.values() {
        let Some(p) = t.holder.filter(|_| t.rank != Rank::Barony) else { continue };
        if !seen.insert(p) {
            continue;
        }
        let Some(ruler) = ix.person(p) else { continue };
        if !ruler.alive() || x.player(ruler.house) {
            continue;
        }
        let held = ix.held_by(p);
        let Some(first) = held.iter().copied().min_by_key(|h| (std::cmp::Reverse(h.rank), h.id)) else { continue };
        if held.iter().any(|h| h.rank != Rank::Barony && touched.contains(&h.id)) {
            continue;
        }
        let keeps = if first.rank == Rank::Kingdom { KING_KEEPS } else { DUKE_KEEPS };
        let own: Vec<&Holding> = held.iter().copied().filter(|b| b.rank == Rank::Barony).collect();
        if own.len() <= keeps {
            continue;
        }
        let seat = ix.seat(first);
        let free = own.iter().copied().filter(|b| !touched.contains(&b.id) && !b.lands.contains(&seat));
        let Some(far) = free.max_by_key(|b| (ix.geo.hops(seat, ix.seat(b)), b.id)) else { continue };
        touched.insert(far.id);
        let at = ix.seat(far);
        let reeve = succession::raise(x, far, at);
        let head = x.head(sal(30, far.rank), at, &[], &[reeve.l(), far.id.l()]);
        let event = Event::HoldingChangedHands {
            holding: far.id,
            holder: Some(reeve),
            liege: far.liege.or(Some(first.id)),
            opinion: court::GRANT_OPINION,
            rate: tithe::rate_for(ix, first, ix.culture(&far.culture)),
            legitimacy: 100,
            why: Why::Granted,
        };
        x.emit(head, event);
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
