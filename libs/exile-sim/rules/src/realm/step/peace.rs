//! A war's season: settle at |score| ≥ 100; white peace with a truce when, after its first season, both sides' levies
//! fall below 40% of their start (55% with a landless order witnessing), or the war outlasts its people's patience, or
//! it is moot (its goal gone, the attacker landless, the goal's realm no longer the defender's); otherwise one siege.
//! Terms, in order: cede the goal, tribute, surrender an artifact.

use super::ctx::{Ctx, sal};
use super::{heirs, siege, tithe};
use crate::realm::event::{Cause, Event, Loss, Side, Term, Why};
use crate::realm::ids::{HouseId, LandId};
use crate::realm::model::{Casus, ClaimKind, GrudgeTag, Holding, War};

pub fn progress(x: &mut Ctx, w: &War) {
    let ix = x.ix;
    let goal = ix.holding(w.goal).filter(|g| ix.house_of(ix.top(g)) == Some(w.defender));
    let (Some(goal), Some(realm)) = (goal, ix.realm(w.attacker)) else {
        make(x, w, Side::None, None);
        return;
    };
    let witness = witness(x, w);
    if w.score.abs() >= 100 {
        make(x, w, if w.score > 0 { Side::Attacker } else { Side::Defender }, witness);
        return;
    }
    let left = if witness.is_some() { x.t.witness_permille } else { x.t.exhaust_permille };
    let low = |levy: i64, start: i32| levy * 1000 < i64::from(start) * i64::from(left);
    // A war is spent only after a season of fighting: levies lost to the same season's revolts are not exhaustion.
    let spent = x.turn > w.start_turn
        && low(ix.levy(realm), w.levy_start_a)
        && low(ix.realm_levy(w.defender), w.levy_start_d);
    let old = x.turn - w.start_turn > ix.culture_of(w.attacker).max_war_turns;
    match spent || old {
        true => make(x, w, Side::None, witness),
        false => siege::season(x, w, realm, goal),
    }
}

/// A landless house standing well (tie ≥ 40) with both sides.
fn witness(x: &Ctx, w: &War) -> Option<HouseId> {
    let ix = x.ix;
    let orders = ix.s.houses.values().filter(|h| !ix.culture(&h.culture).landed && h.living());
    let mut free = orders.map(|h| h.id).filter(|h| !ix.members(*h).is_empty());
    free.find(|h| ix.tie(*h, w.attacker) >= 40 && ix.tie(*h, w.defender) >= 40)
}

pub fn make(x: &mut Ctx, w: &War, winner: Side, witness: Option<HouseId>) {
    let ix = x.ix;
    let goal = ix.holding(w.goal);
    let at = goal.map_or(LandId::NONE, |g| ix.seat(g));
    let (victor, loser) = match winner {
        Side::Attacker => (w.attacker, w.defender),
        Side::Defender | Side::None => (w.defender, w.attacker),
    };
    let mut terms = vec![];
    let mut tribute = None;
    let mut prize = None;
    if winner == Side::None {
        terms.push(Term::White);
    } else {
        if winner == Side::Attacker {
            terms.push(Term::Cede);
        }
        if let (Some(pay), Some(get)) = (ix.home_town(loser), ix.home_town(victor))
            && winner == Side::Defender
            && pay.id != get.id
        {
            tribute = Some((x.purse(pay) / 4, pay.id, get.id)).filter(|(copper, _, _)| *copper > 0);
        }
        if tribute.is_some() {
            terms.push(Term::Tribute);
        }
        prize = ix.s.artifacts.values().find(|a| a.holder == Some(loser));
        if prize.is_some() {
            terms.push(Term::Artifact);
        }
    }
    let loud = goal.map_or(45, |g| sal(45, g.rank));
    let head = x.head(loud, at, &[w.cause], &[w.attacker.l(), w.defender.l()]);
    let what = Event::PeaceMade {
        war: w.id,
        casus: w.casus,
        winner,
        terms,
        tribute_copper: tribute.map_or(0, |(copper, _, _)| copper),
        tribute_from: tribute.map(|(_, from, _)| from),
        tribute_to: tribute.map(|(_, _, to)| to),
        truce_until: x.turn + x.t.truce_turns,
    };
    let cause = x.emit(head, what);
    if winner == Side::None {
        if let Some(h) = witness {
            let head = x.head(30, at, &[cause], &[h.l()]);
            x.emit(head, Event::Witnessed { war: w.id, witness: h });
        }
        return;
    }
    if let Some(a) = prize {
        let head = x.head(40, at, &[cause], &[a.id.l(), victor.l()]);
        let how = Loss::Surrendered;
        x.emit(head, Event::ArtifactMoved { artifact: a.id, to: Some(victor), lost_at: None, how });
    }
    for g in ix.s.grudges.values().filter(|g| g.holder == victor && g.against == loser) {
        let head = x.head(35, at, &[cause, g.cause], &[victor.l(), loser.l()]);
        x.emit(head, Event::GrudgeSettled { grudge: g.id });
    }
    x.grudge(loser, victor, GrudgeTag::BledInWar, 40, ix.ruler_id(loser), cause, at);
    if let Some(goal) = goal.filter(|_| winner == Side::Attacker) {
        cede(x, w, goal, cause);
    }
}

fn cede(x: &mut Ctx, w: &War, goal: &Holding, cause: Cause) {
    let ix = x.ix;
    let Some(top) = ix.realm(w.attacker).filter(|t| t.id != ix.top(goal).id) else { return };
    let under = goal.rank < top.rank;
    let keep = w.casus == Casus::Revolt && under;
    let cadet = if under { heirs::cadet(ix, w.attacker, top).map(|p| p.id) } else { None };
    let what = Event::HoldingChangedHands {
        holding: goal.id,
        holder: if keep { goal.holder } else { cadet.or(top.holder) },
        liege: under.then_some(top.id),
        opinion: match (keep, cadet) {
            (true, _) => -10,
            (false, Some(_)) => 30,
            (false, None) => 0,
        },
        rate: if under { tithe::rate_for(ix, top, ix.culture(&goal.culture)) } else { 0 },
        legitimacy: if keep { goal.legitimacy } else { 60 },
        why: Why::Ceded,
    };
    let head = x.head(sal(40, goal.rank), ix.seat(goal), &[cause], &[goal.id.l(), w.attacker.l()]);
    x.emit(head, what);
    if let Some(old) = ix.house_of(goal).filter(|old| !keep && *old != w.attacker) {
        x.claim(old, goal.id, ClaimKind::Lost, 2, Some(cause));
    }
}
