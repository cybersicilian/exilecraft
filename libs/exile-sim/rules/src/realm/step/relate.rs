//! Realms that stand well together and share a marriage or an enemy ally; alliances that sour break, and the betrayed
//! side swears a grudge. Grudges cool by their people's decay, never below 10 while the wronged lives.
//!
//! Then the rest of diplomacy (docs/plans/realm-politics-deepening.md phases 4 to 6). Bordering realms at good standing
//! treat for open roads, and a pact gone sour is broken off (#1916). A realm three times a neighbour's power may ask
//! it for tribute: paid, the stronger protects the weaker; refused or stopped, the stronger holds a claim on it
//! (#1917). Gifts, players' and the realms' own, leave goodwill for two years (#1918). A player house is never asked
//! for tribute and sends no gift of the realm's choosing; it treats by its TREAT order and gives by its deeds.

use super::{Ctx, vitals};
use crate::realm::calc::diplomacy;
use crate::realm::event::{Event, HeatDrift};
use crate::realm::ids::{HouseId, LandId};
use crate::realm::index::Index;
use crate::realm::model::{ClaimKind, GrudgeTag, Pact, PactKind};
use crate::realm::people::TraitTag;
use crate::realm::world::OrderKind;
use std::collections::BTreeSet;

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let ruling: BTreeSet<HouseId> = ix.tops().iter().filter_map(|t| ix.house_of(t)).collect();
    let realms: Vec<HouseId> = ruling.into_iter().collect();
    for (i, a) in realms.iter().enumerate() {
        for b in &realms[i + 1..] {
            pair(x, *a, *b);
            treat(x, *a, *b);
            if !tribute(x, *a, *b) {
                send(x, *a, *b);
            }
        }
    }
    given(x);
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

/// The stronger of two realms, the lower id on a tie: the one that breaks a pact off.
fn stronger(ix: &Index, a: HouseId, b: HouseId) -> HouseId {
    let (pa, pb) = (ix.realm_power(a), ix.realm_power(b));
    if pa > pb || (pa == pb && a < b) { a } else { b }
}

/// Whether the player house `h` asks `other`'s realm for a trade pact this season.
fn asks(x: &Ctx, h: HouseId, other: HouseId) -> bool {
    let theirs = x.ix.realm(other).map(|t| t.id.v);
    x.player(h) && x.order(h, OrderKind::Treat).is_some_and(|o| Some(o.target) == theirs)
}

/// Trade pacts (#1916): two bordering realms at peace open their roads to each other at standing `TRADE_AT`; a player
/// house is never bound without asking, and its TREAT order is taken at `TRADE_ASKED_AT`. A pact whose realms fall
/// below `TRADE_BREAK` is broken off by the stronger, without a grudge: roads shut, nobody was betrayed. War breaks
/// them where it is declared.
fn treat(x: &mut Ctx, a: HouseId, b: HouseId) {
    let ix = x.ix;
    let r = ix.tie(a, b);
    let at = vitals::home(ix, a);
    if ix.pact(a, b, PactKind::Trade).is_some() {
        if r >= diplomacy::TRADE_BREAK || ix.at_war(a, b) {
            return;
        }
        let breaker = stronger(ix, a, b);
        let other = if breaker == a { b } else { a };
        let head = x.head(15, at, &[], &[breaker.l(), other.l()]);
        x.emit(head, Event::PactBroken { breaker, other, kind: PactKind::Trade });
        return;
    }
    if ix.at_war(a, b) || ix.embargoed(a, b) || !ix.borders(a, b) {
        return;
    }
    let agreed = match x.player(a) || x.player(b) {
        true => (asks(x, a, b) || asks(x, b, a)) && r >= diplomacy::TRADE_ASKED_AT,
        false => r >= diplomacy::TRADE_AT,
    };
    if agreed {
        let pact = Pact::new(a, b, PactKind::Trade, x.turn + diplomacy::TRADE_TURNS, false);
        let head = x.head(15, at, &[], &[a.l(), b.l()]);
        x.emit(head, Event::PactMade { pact });
    }
}

/// Tribute (#1917), and whether the two are bound by one. A tributary that falls out with its protector (standing
/// under `TRIBUTE_BREAK`) or outgrows it stops paying, and the protector holds a claim on its realm for it: a reason
/// for war. Between two free realms of different peoples (one people's baronies swear fealty instead), bordering and
/// at peace, the one `TRIBUTE_POWER` times the other's power may ask: the weaker pays at standing `TRIBUTE_ACCEPT_AT`
/// or better and is protected, else it refuses and the stronger holds the claim.
fn tribute(x: &mut Ctx, a: HouseId, b: HouseId) -> bool {
    let ix = x.ix;
    if let Some(held) = ix.pact(a, b, PactKind::Tribute) {
        let (Some(payer), Some(protector)) = (held.payer, held.protector()) else { return false };
        let at = vitals::home(ix, payer);
        let figures = [payer.l(), protector.l()];
        let (Some(paying), Some(guarding)) = (ix.realm(payer), ix.realm(protector)) else {
            // One of them holds no land now: nothing to pay or guard.
            let head = x.head(5, at, &[], &figures);
            x.emit(head, Event::PactBroken { breaker: payer, other: protector, kind: PactKind::Tribute });
            return false;
        };
        if ix.tie(a, b) >= diplomacy::TRIBUTE_BREAK && !diplomacy::outgrown(ix.power(paying), ix.power(guarding)) {
            return true;
        }
        let head = x.head(35, at, &[], &figures);
        let broke = x.emit(head, Event::PactBroken { breaker: payer, other: protector, kind: PactKind::Tribute });
        x.claim(protector, paying.id, ClaimKind::Tribute, 1, Some(broke));
        return false;
    }
    if x.player(a) || x.player(b) || !ix.borders(a, b) || ix.at_war(a, b) || ix.allied(a, b) {
        return false;
    }
    if ix.culture_of(a).id == ix.culture_of(b).id {
        return false;
    }
    let (Some(ra), Some(rb)) = (ix.realm(a), ix.realm(b)) else { return false };
    let (pa, pb) = (ix.power(ra), ix.power(rb));
    let a_strong = pa >= pb * diplomacy::TRIBUTE_POWER;
    if !a_strong && pb < pa * diplomacy::TRIBUTE_POWER {
        return false;
    }
    let (strong, weak, weak_realm) = if a_strong { (a, b, rb) } else { (b, a, ra) };
    if ix.power(weak_realm) <= 0 || ix.tribute_of(weak).is_some() || ix.tribute_of(strong).is_some() {
        return false;
    }
    if x.roll(weak.l(), 1) >= f64::from(diplomacy::TRIBUTE_ASK_PERMILLE) / 1000.0 {
        return false;
    }
    let at = vitals::home(ix, weak);
    if ix.tie(a, b) >= diplomacy::TRIBUTE_ACCEPT_AT {
        let pact = Pact::tribute(weak, strong, x.turn + diplomacy::TRIBUTE_TURNS);
        let head = x.head(30, at, &[], &[weak.l(), strong.l()]);
        x.emit(head, Event::PactMade { pact });
        return true;
    }
    if !ix.s.claims.contains_key(&(strong, weak_realm.id, ClaimKind::Tribute)) {
        x.claim(strong, weak_realm.id, ClaimKind::Tribute, 1, None);
    }
    false
}

/// A realm's own gift (#1918): on cool terms with a bordering realm at least as strong, a ruler who is not greedy may
/// send a share of the seat's purse to mend them. The coin moves seat to seat, and goodwill follows.
fn send(x: &mut Ctx, a: HouseId, b: HouseId) {
    let ix = x.ix;
    if x.player(a) || x.player(b) || !ix.borders(a, b) || ix.at_war(a, b) {
        return;
    }
    if ix.pact(a, b, PactKind::Goodwill).is_some() {
        return;
    }
    let r = ix.tie(a, b);
    if r >= diplomacy::GIFT_BELOW || r < diplomacy::GIFT_ABOVE {
        return;
    }
    let to = stronger(ix, a, b);
    let from = if to == a { b } else { a };
    if ix.ruler(from).is_none_or(|p| p.has(TraitTag::Greedy)) {
        return;
    }
    if x.roll(from.l(), 2) >= f64::from(diplomacy::GIFT_SEND_PERMILLE) / 1000.0 {
        return;
    }
    let (Some(giving), Some(taking)) = (ix.realm(from), ix.realm(to)) else { return };
    let (Some(purse), Some(seat)) = (ix.seat_town(giving), ix.seat_town(taking)) else { return };
    if purse.id == seat.id {
        return;
    }
    let copper = x.purse(purse) * diplomacy::GIFT_PURSE / 1000;
    if !diplomacy::noticed(copper, seat.income_copper) {
        return;
    }
    let head = x.head(0, purse.land, &[], &[giving.id.l(), taking.id.l()]);
    let moved = Event::TitheMoved { from: giving.id, to: taking.id, from_town: purse.id, to_town: seat.id, copper };
    let sent = x.emit(head, moved);
    let pact = Pact::new(from, to, PactKind::Goodwill, x.turn + diplomacy::GOODWILL_TURNS, false);
    let head = x.head(15, seat.land, &[sent], &[from.l(), to.l()]);
    x.emit(head, Event::PactMade { pact });
}

/// The gifts given in the world since the last turn (#1918): each pair of houses whose gifts together are noticed by
/// the receiving seat is on better terms for `GOODWILL_TURNS` seasons; a gift given while goodwill lasts renews it.
/// The coin moved in the game already. A gift of less than nothing is one that was sent and never came, its envoy
/// robbed on the road: it counts for nothing, and when nothing the seat notices came beside it, the seat takes back
/// the goodwill that stood between the two.
fn given(x: &mut Ctx) {
    let ix = x.ix;
    let mut gifts: Vec<_> = ix.w.gifts.iter().collect();
    gifts.sort();
    let mut last = None;
    for g in &gifts {
        if last == Some((g.from, g.to)) {
            continue;
        }
        last = Some((g.from, g.to));
        let known = |h: HouseId| ix.s.houses.get(&h).is_some_and(|house| house.living());
        if g.from == g.to || !known(g.from) || !known(g.to) || ix.at_war(g.from, g.to) {
            continue;
        }
        let pair = || gifts.iter().filter(|o| o.from == g.from && o.to == g.to);
        let copper: i64 = pair().map(|o| o.copper.max(0)).sum();
        let Some(seat) = ix.realm(g.to).and_then(|r| ix.seat_town(r)) else { continue };
        if !diplomacy::noticed(copper, seat.income_copper) {
            // The gift never came (its envoy was robbed), and nothing else did: the seat takes its goodwill back.
            if pair().any(|o| o.copper < 0) && ix.pact(g.from, g.to, PactKind::Goodwill).is_some() {
                let head = x.head(15, seat.land, &[], &[g.to.l(), g.from.l()]);
                x.emit(head, Event::PactBroken { breaker: g.to, other: g.from, kind: PactKind::Goodwill });
            }
            continue;
        }
        let pact = Pact::new(g.from, g.to, PactKind::Goodwill, x.turn + diplomacy::GOODWILL_TURNS, false);
        let head = x.head(15, seat.land, &[], &[g.from.l(), g.to.l()]);
        x.emit(head, Event::PactMade { pact });
    }
}
