//! One siege per war per season, against the goal's weakest town on land bordering the attacker, the seat last. Near
//! players it is raised and fought on-screen, with a deadline; otherwise it settles at p = A²/(A² + D²), where
//! A = 0.6·P_a·fed·e(h) (h: hops from the attacker's seat to the town) and D = (D_t + 0.4·(P_d + allies))·c, c the
//! defence of the crossing the attacker comes in by. The siege is placed at that crossing's feature, so a war over a
//! ford is fought at the ford, on the battlefield every war there returns to; a pass or ford held gets its defenders'
//! tower, a town taken by another people gets their name for it. A sacking people burns another people's village or
//! hamlet, too small to be worth the holding; its own people's, a chartered town, a player's town and one near players
//! never burn. Taking the seat ends the war.

use super::ctx::{Ctx, sal};
use super::peace;
use crate::realm::calc::{ground, power};
use crate::realm::event::{Cause, Death, Event, Head, Outcome, Side};
use crate::realm::ids::{LandId, SiteId};
use crate::realm::index::Index;
use crate::realm::model::{GrudgeTag, Holding, How, PendingSiege, Plan, SiteKind, SiteName, War};
use crate::realm::world::{FeatureKind, Link, TownRank, TownView};

/// A war's parties as the siege meets them.
#[derive(Clone, Copy)]
struct Field<'a> {
    war: &'a War,
    realm: &'a Holding,
    goal: &'a Holding,
}

pub fn season(x: &mut Ctx, war: &War, realm: &Holding, goal: &Holding) {
    let ix = x.ix;
    let f = Field { war, realm, goal };
    if let Some(p) = ix.s.pending.values().find(|p| p.war == war.id) {
        let Some(town) = ix.w.towns.iter().find(|t| t.id == p.town) else {
            peace::make(x, war, Side::None, None);
            return;
        };
        let fought = ix.w.fought.iter().find(|o| o.war == war.id && o.town == p.town);
        if let Some(won) = fought.map(|o| o.attacker_won) {
            settle(x, f, town, won);
        } else if x.turn >= p.deadline_turn {
            let won = off_screen(x, f, town);
            settle(x, f, town, won);
        }
        return;
    }
    let Some(t) = target(ix, f) else {
        peace::make(x, war, Side::Attacker, None);
        return;
    };
    if t.near_players {
        let head = x.head(sal(30, goal.rank), t.land, &[war.cause], &[war.attacker.l(), war.defender.l()]);
        let head = fought(x, f, t, head);
        let deadline_turn = x.turn + x.t.siege_deadline;
        let siege = PendingSiege { war: war.id, town: t.id, raised_turn: x.turn, deadline_turn };
        x.emit(head, Event::SiegeRaised { siege });
    } else {
        let won = off_screen(x, f, t);
        settle(x, f, t, won);
    }
}

fn target<'a>(ix: &Index<'a>, f: Field) -> Option<&'a TownView> {
    let mine = ix.lands(f.realm);
    let seat = ix.seat_town(f.goal).map(|t| t.id);
    let cu = ix.culture(&f.goal.culture);
    let mut towns: Vec<&TownView> = vec![];
    for l in ix.lands(f.goal).iter() {
        towns.extend(ix.towns(*l));
    }
    towns.into_iter().min_by_key(|t| {
        let far = !mine.iter().any(|m| ix.geo.hops(*m, t.land) <= 1);
        (seat == Some(t.id), far, power::defence(t, cu), t.id)
    })
}

/// The off-screen roll.
fn off_screen(x: &Ctx, f: Field, t: &TownView) -> bool {
    x.roll(f.war.id.l(), t.id.v) < odds(x.ix, f, t)
}

fn odds(ix: &Index, f: Field, t: &TownView) -> f64 {
    let allies = |of: &[_]| of.iter().map(|a| ix.realm_power(*a)).sum::<i64>();
    let pa = ix.power(f.realm) + allies(&f.war.allies_a);
    let pd = ix.realm_power(f.war.defender) + allies(&f.war.allies_d);
    let fed = i64::from(ix.seat_town(f.realm).map_or(1000, |t| t.fed_permille));
    let reach = power::reach(ix.geo.hops(ix.seat(f.realm), t.land));
    let attack = pa * 6 / 10 * fed / 1000 * reach / 1000;
    let held = power::defence(t, ix.culture(&f.goal.culture)) + pd * 4 / 10;
    power::siege_odds(attack, held * ground::crossing_defence(way(ix, f, t)) / 1000)
}

/// The crossing the attacker comes in by.
fn way<'i>(ix: &'i Index, f: Field, t: &TownView) -> Option<&'i Link> {
    ground::way_in(ix.geo, t.land, &ix.lands(f.realm))
}

/// The feature of that crossing, if it has one.
fn crossing(ix: &Index, f: Field, t: &TownView) -> Option<i32> {
    way(ix, f, t).and_then(|l| l.feature)
}

/// A siege's head, at its battlefield when the attacker comes in by a crossing's feature (the field there, or a new one
/// the siege makes, its cairn in the defenders' style), else at the town.
fn fought(x: &mut Ctx, f: Field, t: &TownView, h: Head) -> Head {
    let at = crossing(x.ix, f, t);
    if at.is_none() {
        return h;
    }
    x.place(Plan::new(SiteKind::Battlefield, h.at, None, at, f.goal.culture.clone(), None), h)
}

/// A house that held a pass or ford against a siege raises a tower over it, once.
fn fortify(x: &mut Ctx, f: Field, t: &TownView, cause: Cause) {
    let Some(at) = crossing(x.ix, f, t) else { return };
    let kind = x.ix.geo.land(t.land).feature(at).kind;
    if kind != FeatureKind::Pass && kind != FeatureKind::Ford {
        return;
    }
    let house = f.war.defender;
    let tower = Plan::new(SiteKind::Watchtower, t.land, None, Some(at), f.goal.culture.clone(), Some(house));
    if x.find(&tower).is_none() {
        let id = SiteId::new(x.new_id());
        x.site(id, tower, cause, 20, &[house.l()]);
    }
}

fn settle(x: &mut Ctx, f: Field, t: &TownView, won: bool) {
    let ix = x.ix;
    let w = f.war;
    let ac = ix.culture_of(w.attacker);
    let seat = ix.seat_town(f.goal).is_some_and(|s| s.id == t.id);
    let mut outcome = Outcome::Held;
    let mut loot_copper = 0;
    let mut loot_to = None;
    let mut dead = 0;
    let mut score = w.score - 25;
    if won {
        score = if seat { 100 } else { w.score + 25 };
        outcome = Outcome::Taken;
    }
    if won && ac.sacks {
        if let Some(home) = ix.seat_town(f.realm).filter(|h| h.id != t.id) {
            loot_copper = x.purse(t) / 2;
            loot_to = Some(home.id);
        }
        dead = t.population * 15 / 100;
        let barony = ix.barony(t.land);
        let spared = t.player || t.near_players || barony.is_some_and(|b| b.chartered);
        let strangers = barony.is_none_or(|b| b.culture != ac.id);
        let burns = t.rank <= TownRank::Village && strangers && !spared;
        outcome = if burns { Outcome::Razed } else { Outcome::Sacked };
    }
    let victor = if won { ix.ruler_id(w.attacker) } else { None };
    let loud = sal(35, f.goal.rank) + if seat { 10 } else { 0 };
    let head = x.head(loud, t.land, &[w.cause], &[w.attacker.l(), w.defender.l(), t.id.l()]);
    let head = fought(x, f, t, head);
    let place = head.clone();
    let score = score.clamp(-100, 100);
    let what = Event::SiegeSettled { war: w.id, town: t.id, outcome, loot_copper, loot_to, dead, score, victor };
    let cause = x.emit(head, what);
    let here = x.town(t.land).cloned();
    match outcome {
        Outcome::Held => fortify(x, f, t, cause),
        Outcome::Taken => {
            if let Some(s) = here.filter(|s| *s.namer() != ac.id) {
                let head = x.head(15, t.land, &[cause], &[w.attacker.l()]).at_site(&s);
                let name = SiteName { people: ac.id.clone(), turn: x.turn };
                x.emit(head, Event::SiteRenamed { site: s.id, name });
            }
        }
        Outcome::Razed => {
            if let Some(s) = here {
                let head = x.head(0, t.land, &[cause], &[t.id.l()]);
                x.emit(head, Event::SiteFell { site: s.id, how: How::Razed });
            }
        }
        Outcome::Sacked => {}
    }
    if matches!(outcome, Outcome::Sacked | Outcome::Razed) {
        let wronged = ix.ruler_id(w.defender);
        x.grudge(w.defender, w.attacker, GrudgeTag::Sacked, 50, wronged, cause, t.land);
    }
    if won && x.roll(w.id.l(), 77) < 0.3 {
        slay(x, w, cause, &place, t.land);
    }
}

/// A named defender, one who holds no title (titles change hands only by succession), falls.
fn slay(x: &mut Ctx, w: &War, cause: Cause, place: &Head, at: LandId) {
    let ix = x.ix;
    let Some(fallen) = ix.untitled(w.defender).next() else { return };
    let head = x.head(30, at, &[cause], &[fallen.id.l()]).like(place);
    let cause = x.emit(head, Event::PersonDied { person: fallen.id, death: Death::War });
    let wronged = ix.ruler_id(w.defender);
    x.grudge(w.defender, w.attacker, GrudgeTag::KinSlain, 80, wronged, cause, at);
}
