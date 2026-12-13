//! Wars under way besiege one town each (see `siege`) or make peace (see `peace`); then rulers with a claim, a hated
//! neighbour or a conquering people weigh a declaration:
//! s = aggression·(1 + AMBITIOUS)·P_a/(P_a + P_d + allies_d) − 0.5 + 0.15·claim − 0.1·PIOUS, declared above 0.2.
//! A tributary's protector counts among the defender's allies and answers for it (#1917); a declaration shuts the
//! roads: trade pacts between either side's houses and the other's leader are broken off (#1916).

use super::ctx::{Ctx, sal};
use super::{peace, vitals};
use crate::realm::calc::{geo, ground, power};
use crate::realm::event::{Cause, Event};
use crate::realm::ids::{HoldingId, HouseId, WarId};
use crate::realm::index::Index;
use crate::realm::model::{Casus, Claim, Holding, PactKind, War};
use crate::realm::people::TraitTag;
use crate::realm::world::OrderKind;
use std::collections::BTreeSet;

struct Goal<'a> {
    goal: &'a Holding,
    defender: HouseId,
    casus: Casus,
    strength: i32,
    cause: Option<Cause>,
}

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let mut busy: BTreeSet<HouseId> = BTreeSet::new();
    for w in ix.s.wars.values() {
        busy.extend([w.attacker, w.defender]);
        busy.extend(w.allies_a.iter().chain(&w.allies_d));
        peace::progress(x, w);
    }
    let mut seen = BTreeSet::new();
    for t in ix.tops() {
        if let Some(h) = ix.house_of(t)
            && seen.insert(h)
            && !busy.contains(&h)
        {
            consider(x, h, t, &mut busy);
        }
    }
}

fn consider(x: &mut Ctx, h: HouseId, realm: &Holding, busy: &mut BTreeSet<HouseId>) {
    let ix = x.ix;
    let cu = ix.culture_of(h);
    if !cu.landed || cu.aggression <= 0 || x.order(h, OrderKind::HoldPeace).is_some() {
        return;
    }
    if x.player(h) {
        let goal = x.order(h, OrderKind::Declare).and_then(|o| ix.holding(HoldingId::new(o.target)));
        if let Some(g) = goal.and_then(|g| pressed(x, h, realm, g)) {
            declare(x, h, g.defender, g.goal, g.casus, g.cause);
        }
        return;
    }
    let Some(ruler) = ix.holder(realm) else { return };
    let purse = ix.seat_town(realm).map_or(0, |t| t.treasury_copper);
    if purse * 1_000_000 < ix.levy(realm) * 400 {
        return;
    }
    let pa0 = ix.power(realm);
    let seat = ix.seat(realm);
    let mut best: Option<(f64, Goal)> = None;
    for g in goals(ix, h, realm) {
        if busy.contains(&g.defender) || !open(ix, h, g.defender) || hops(ix, realm, g.goal) > x.t.reach_hops {
            continue;
        }
        let pa = pa0 * power::reach(ix.geo.hops(seat, ix.seat(g.goal))) / 1000;
        let pd = ix.realm_power(g.defender);
        let allies: i64 = defenders_of(ix, g.defender, h, &[]).into_iter().map(|a| ix.realm_power(a)).sum();
        let boldness = if ruler.has(TraitTag::Ambitious) { 2.0 } else { 1.0 };
        let qualm = if ruler.has(TraitTag::Pious) { 0.1 } else { 0.0 };
        let share = f64::from(cu.aggression) / 1000.0 * boldness * pa as f64 / ((pa + pd + allies) as f64).max(1.0);
        let s = share - 0.5 + 0.15 * f64::from(g.strength) - qualm;
        let bar = best.as_ref().map_or(f64::from(x.t.declare_permille) / 1000.0, |(b, _)| *b);
        if s > bar {
            best = Some((s, g));
        }
    }
    if let Some((_, g)) = best {
        busy.extend([h, g.defender]);
        declare(x, h, g.defender, g.goal, g.casus, g.cause);
    }
}

/// Everything a house might go to war for: its claims, then its neighbours' weakest borders.
fn goals<'a>(ix: &Index<'a>, h: HouseId, realm: &Holding) -> Vec<Goal<'a>> {
    let cu = ix.culture_of(h);
    let mut goals = vec![];
    for c in ix.s.claims.values().filter(|c| c.house == h) {
        let Some(goal) = ix.holding(c.on) else { continue };
        let Some(defender) = ix.house_of(ix.top(goal)).filter(|d| *d != h) else { continue };
        goals.push(Goal { goal, defender, casus: Casus::Claim, strength: c.strength, cause: Some(c.cause) });
    }
    for other in ix.tops() {
        let Some(defender) = ix.house_of(other).filter(|d| *d != h) else { continue };
        let Some(goal) = weakest_border(ix, realm, other) else { continue };
        let casus = match () {
            _ if cu.conquest => Casus::Conquest,
            _ if ix.tie(h, defender) <= -40 => Casus::Hostility,
            _ => continue,
        };
        goals.push(Goal { goal, defender, casus, strength: 0, cause: None });
    }
    goals
}

/// What a player house's declaration presses (docs/plans/ck3-layer.md): what any house's would, a claim on the goal (its
/// strongest), else, in reach, a conquering people's or a hated neighbour's land. Without one there is no war.
fn pressed<'a>(x: &Ctx<'_, 'a>, h: HouseId, realm: &Holding, g: &'a Holding) -> Option<Goal<'a>> {
    let ix = x.ix;
    let defender = ix.house_of(ix.top(g)).filter(|d| *d != h)?;
    let mut best: Option<&Claim> = None;
    for c in ix.s.claims.values().filter(|c| c.house == h && c.on == g.id) {
        if best.is_none_or(|b| c.strength > b.strength) {
            best = Some(c);
        }
    }
    if let Some(c) = best {
        return Some(Goal { goal: g, defender, casus: Casus::Claim, strength: c.strength, cause: Some(c.cause) });
    }
    if hops(ix, realm, g) > x.t.reach_hops {
        return None;
    }
    let casus = match () {
        _ if ix.culture_of(h).conquest => Casus::Conquest,
        _ if ix.tie(h, defender) <= -40 => Casus::Hostility,
        _ => return None,
    };
    Some(Goal { goal: g, defender, casus, strength: 0, cause: None })
}

/// Neither the same house, nor allied, nor under truce, nor tributary and protector.
fn open(ix: &Index, a: HouseId, b: HouseId) -> bool {
    a != b && !ix.allied(a, b) && ix.pact(a, b, PactKind::Truce).is_none() && ix.pact(a, b, PactKind::Tribute).is_none()
}

fn hops(ix: &Index, realm: &Holding, goal: &Holding) -> i32 {
    let mine = ix.lands(realm);
    let each = ix.lands(goal).iter().flat_map(|b| mine.iter().map(|a| ix.geo.hops(*a, *b))).min();
    each.unwrap_or(geo::FAR)
}

/// The neighbour's border barony that is weakest as the attacker would meet it, across its crossing.
fn weakest_border<'a>(ix: &Index<'a>, realm: &Holding, other: &Holding) -> Option<&'a Holding> {
    let mine = ix.lands(realm);
    let mut best: Option<(i64, &Holding)> = None;
    for l in ix.lands(other).iter().filter(|l| mine.iter().any(|m| ix.geo.adjacent(*m, **l))) {
        let Some(b) = ix.barony(*l) else { continue };
        let p = ix.power(b) * ground::crossing_defence(ground::way_in(ix.geo, *l, &mine)) / 1000;
        if best.is_none_or(|(weakest, _)| p < weakest) {
            best = Some((p, b));
        }
    }
    best.map(|(_, b)| b)
}

/// Houses allied to `h` and free to join a war against `enemy`.
fn allies_of(ix: &Index, h: HouseId, enemy: HouseId) -> Vec<HouseId> {
    let allies = ix.s.pacts.values().filter(|p| p.kind == PactKind::Alliance).filter_map(|p| p.other(h));
    let free = |o: &HouseId| *o != enemy && !ix.allied(*o, enemy) && ix.war_of(*o).is_none() && ix.realm(*o).is_some();
    allies.filter(free).collect()
}

/// Who answers for a defender: its allies free to join, less any bound to the attacker's side, and the protector it
/// pays tribute to (#1917), who comes unless it is the enemy, bound to the attacker's side or at war already.
fn defenders_of(ix: &Index, d: HouseId, a: HouseId, allies_a: &[HouseId]) -> Vec<HouseId> {
    let mut out = allies_of(ix, d, a);
    let free = |p: &HouseId| *p != a && !ix.allied(*p, a) && ix.war_of(*p).is_none() && ix.realm(*p).is_some();
    if let Some(p) = ix.protector(d).filter(|p| free(p) && !out.contains(p)) {
        out.push(p);
    }
    out.retain(|o| !allies_a.contains(o) && !allies_a.iter().any(|y| ix.allied(*o, *y)));
    out
}

/// The embargo a war brings (#1916): the trade pacts `leader` and every house allied to it hold with the other side's
/// leader are broken off, by the one that shuts its roads. Allies who stay out of the fight shut theirs too; no grudge
/// is sworn for it. A realm that fights on the far side is at war with them, which shuts the road by itself. The two
/// leaders' own pact is one pact: `own` says whether this side is the one to break it (the attacker's).
fn shut(x: &mut Ctx, declared: Cause, leader: HouseId, joined: &[HouseId], enemy: HouseId, own: bool) {
    let ix = x.ix;
    let mut side = vec![leader];
    side.extend(joined.iter().copied().filter(|h| *h != leader));
    let allied = ix.s.pacts.values().filter(|p| p.kind == PactKind::Alliance).filter_map(|p| p.other(leader));
    for o in allied {
        if o != enemy && !side.contains(&o) {
            side.push(o);
        }
    }
    for h in side {
        if (h == leader && !own) || ix.pact(h, enemy, PactKind::Trade).is_none() {
            continue;
        }
        let head = x.head(10, vitals::home(ix, h), &[declared], &[h.l(), enemy.l()]);
        x.emit(head, Event::PactBroken { breaker: h, other: enemy, kind: PactKind::Trade });
    }
}

/// Declares a war if the two houses are open to one; with no `cause` the declaration is its own. The attacker's allies
/// answer first; a defender's ally bound to any of them stays home, so no two houses on opposite sides are ever allied.
pub fn declare(x: &mut Ctx, a: HouseId, d: HouseId, goal: &Holding, casus: Casus, cause: Option<Cause>) {
    let ix = x.ix;
    if !open(ix, a, d) || ix.realm(a).is_none() {
        return;
    }
    let allies_a = allies_of(ix, a, d);
    let allies_d = defenders_of(ix, d, a, &allies_a);
    let levy = |house: HouseId, allies: &[HouseId]| {
        let all: i64 = allies.iter().chain([&house]).map(|h| ix.realm_levy(*h)).sum();
        all.min(i64::from(i32::MAX)) as i32
    };
    let id = WarId::new(x.new_id());
    let causes: Vec<Cause> = cause.into_iter().filter(|c| c.event_id >= 0).collect();
    let head = x.head(sal(50, goal.rank), ix.seat(goal), &causes, &[a.l(), d.l(), goal.id.l()]);
    let (joined_a, joined_d) = (allies_a.clone(), allies_d.clone());
    let war = War {
        id,
        attacker: a,
        defender: d,
        levy_start_a: levy(a, &allies_a),
        levy_start_d: levy(d, &allies_d),
        allies_a,
        allies_d,
        casus,
        goal: goal.id,
        score: 0,
        start_turn: x.turn,
        cause: cause.unwrap_or(head.cause()),
    };
    let declared = x.emit(head, Event::WarDeclared { war });
    shut(x, declared, a, &joined_a, d, true);
    shut(x, declared, d, &joined_d, a, false);
}
