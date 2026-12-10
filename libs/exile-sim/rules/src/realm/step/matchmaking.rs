//! Unmarried adult heirs, highest rank first, seek a match: score = R + 15·claim gain + 10/(1 + rank gap), wed at the
//! least score or better on a coin flip, never within one house, close kin or one given name. A marriage between houses
//! brings an alliance, a claim on the other's seat, and an end to the grudges between them.
//!
//! Players (docs/plans/ck3-layer.md C5, #2313): a player house's seated characters seek too, and its seekers wed only on
//! its order: marry names the spouse, accept takes the best match NPC houses offer (on the same score and coin as an NPC
//! match). The spouse is an NPC house's member who holds no title and is no heir, and joins the player house (a player
//! never marries into an NPC house); the player house's claim is on the spouse's parent's title.

use super::{Ctx, vitals};
use crate::realm::event::Event;
use crate::realm::ids::PersonId;
use crate::realm::index::Index;
use crate::realm::model::{ClaimKind, Pact, PactKind, Person};
use crate::realm::world::OrderKind;
use std::cmp::Reverse;
use std::collections::BTreeSet;

pub fn run(x: &mut Ctx) {
    let ix = x.ix;
    let free: Vec<&Person> = ix.s.people.values().filter(|p| single(x, p)).collect();
    let mut seekers: Vec<&Person> = free.iter().copied().filter(|p| heir(ix, p) || ix.seated(p.id)).collect();
    seekers.sort_by_key(|p| (Reverse(rank(ix, p)), p.id));
    let mut wed: BTreeSet<PersonId> = BTreeSet::new();
    for a in seekers {
        if wed.contains(&a.id) {
            continue;
        }
        let ca = ix.culture_of(a.house);
        let player = x.player(a.house);
        let order = x.order(a.house, OrderKind::Marry);
        let courted = x.order(a.house, OrderKind::Accept).is_some_and(|o| o.target == a.id.v);
        if player && order.is_none() && !courted {
            continue;
        }
        let mut best: Option<(i32, &Person)> = None;
        for b in &free {
            let fits = b.sex != a.sex && !wed.contains(&b.id) && may_wed(ix, a, b);
            if !fits || !ca.marries(ix.culture_of(b.house)) || ix.at_war(a.house, b.house) {
                continue;
            }
            if x.player(b.house) || (player && heir(ix, b)) || order.is_some_and(|o| o.target != b.id.v) {
                continue;
            }
            let gap = (rank(ix, a) - rank(ix, b)).abs();
            let score = ix.tie(a.house, b.house) + if heir(ix, b) { 15 } else { 0 } + 10 / (1 + gap);
            if best.is_none_or(|(s, _)| score > s) {
                best = Some((score, b));
            }
        }
        let Some((score, b)) = best else { continue };
        let agreed = score >= x.t.marry_score && x.chance(a.id.l(), 1, x.t.marry_permille);
        if order.is_some() || agreed {
            wed.extend([a.id, b.id]);
            marry(x, a, b);
        }
    }
}

fn marry(x: &mut Ctx, a: &Person, b: &Person) {
    let ix = x.ix;
    let at = vitals::home(ix, a.house);
    let head = x.head(25 + 5 * rank(ix, a), at, &[], &[a.id.l(), b.id.l()]);
    let cause = x.emit(head, Event::Married { a: a.id, b: b.id });
    let (ha, hb) = (a.house, b.house);
    let joins = x.player(ha) && !x.player(hb);
    if joins {
        let head = x.head(10, at, &[cause], &[b.id.l(), hb.l(), ha.l()]);
        x.emit(head, Event::HouseJoined { person: b.id, from: hb, to: ha });
    }
    if !ix.allied(ha, hb) && ix.realm(ha).is_some() && ix.realm(hb).is_some() {
        let head = x.head(25, at, &[cause], &[ha.l(), hb.l()]);
        let pact = Pact::new(ha, hb, PactKind::Alliance, x.turn + x.t.alliance_turns, true);
        x.emit(head, Event::PactMade { pact });
    }
    if let Some(h) = ix.primary(a.id) {
        x.claim(hb, h.id, ClaimKind::Marriage, 1, Some(cause));
    }
    // A spouse who left their house to wed holds nothing: the claim is on a parent's title (the father's first).
    let theirs = if joins { parents(ix, b).find_map(|k| ix.primary(k.id)) } else { ix.primary(b.id) };
    if let Some(h) = theirs {
        x.claim(ha, h.id, ClaimKind::Marriage, 1, Some(cause));
    }
    for g in ix.s.grudges.values() {
        if (g.holder == ha && g.against == hb) || (g.holder == hb && g.against == ha) {
            let head = x.head(35, at, &[cause, g.cause], &[ha.l(), hb.l()]);
            x.emit(head, Event::GrudgeSettled { grudge: g.id });
        }
    }
}

/// Not close kin, not of one house, and not of one given name (no Kestra weds a Kestra).
pub fn may_wed(ix: &Index, a: &Person, b: &Person) -> bool {
    a.given != b.given && !ix.close_kin(a, b)
}

fn single(x: &Ctx, p: &Person) -> bool {
    let ix = x.ix;
    p.alive()
        && ix.adult(p)
        && p.age(x.turn) <= x.t.marry_max_age
        && ix.house(p.house).living()
        && ix.culture_of(p.house).landed
        && p.spouse.and_then(|s| ix.living(s)).is_none()
}

/// A person's parents who are still in the records.
fn parents<'a>(ix: &Index<'a>, p: &Person) -> impl Iterator<Item = &'a Person> {
    [p.father, p.mother].into_iter().flatten().filter_map(|k| ix.person(k))
}

/// A holder, or the eldest living child of one.
fn heir(ix: &Index, p: &Person) -> bool {
    let eldest = |parent: &Person| ix.children(parent.id).iter().find(|k| k.alive()).is_some_and(|k| k.id == p.id);
    ix.titled(p.id) || parents(ix, p).any(|parent| ix.titled(parent.id) && eldest(parent))
}

/// 1 + the rank of the highest title the person or a parent holds; 0 if none.
pub fn rank(ix: &Index, p: &Person) -> i32 {
    let own = |id| ix.primary(id).map_or(0, |h| h.rank as i32 + 1);
    parents(ix, p).map(|k| own(k.id)).fold(own(p.id), i32::max)
}
