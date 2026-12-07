//! The leads the history left behind it: heirlooms lost or taken, a fallen house's blood in a living one, figures of
//! note and the children of the war dead, and the standing offers of peoples who deal with players.

use super::director::Config;
use super::hooks::{Casting, first_max_by, holder, hook, liege_of, r, realm_liege, seat_town, siege_of, victor};
use super::model::{ArcShape, Archetype, Hook, HookKind, Lead, Role};
use super::refs::Ref;
use super::world::StoryWorld;
use crate::realm::event::{Death, Event, Loss, Outcome, RealmEvent};
use crate::realm::ids::{HouseId, LandId, PersonId, TownId};
use crate::realm::model::{ArtifactForm, Person};

/// A town short of food: fed under this, permille, or stores for fewer days than [`LOW_STORES`].
const HUNGRY: i32 = 700;
const LOW_STORES: i32 = 5;

pub(super) fn find(w: &StoryWorld, cfg: &Config, out: &mut Vec<Lead>) {
    heirlooms(w, out);
    towns_in_need(w, out);
    sacked_towns(w, cfg, out);
    fallen_houses(w, out);
    figures(w, out);
    orphans(w, out);
    sackers(w, out);
    founders(w, out);
    bargains(w, cfg, out);
}

/// The lord of the land a town stands in now.
pub(super) fn lord_of<'a>(w: &StoryWorld<'a>, land: LandId) -> Option<&'a Person> {
    w.ix.realm_house(land).and_then(|h| w.ruler(h))
}

fn hook_at(kind: HookKind, e: &RealmEvent) -> Hook {
    Hook { kind, event: e.head.id, turn: e.head.turn }
}

/// The board given a reason: a hungry town's lord asks for relief.
fn towns_in_need(w: &StoryWorld, out: &mut Vec<Lead>) {
    for t in &w.w.towns {
        if t.fed_permille >= HUNGRY && t.stock_days >= LOW_STORES {
            continue;
        }
        let Some(lord) = lord_of(w, t.land) else { continue };
        let hk = Hook { kind: HookKind::TownInNeed, event: -1, turn: w.turn() };
        board(w, hk, lord, t.id, None, 45 + (HUNGRY - HUNGRY.min(t.fed_permille)) / 20, out);
    }
}

fn board(w: &StoryWorld, hk: Hook, lord: &Person, town: TownId, wronged_by: Option<HouseId>, weight: i32, out: &mut Vec<Lead>) {
    let target = wronged_by.and_then(|h| w.ruler(h)).filter(|p| p.house != lord.house).map(r);
    let k = Casting::default()
        .put(Role::Patron, r(lord))
        .put(Role::Town, Ref::town(town))
        .opt(Role::Place, w.town(town).and_then(|t| w.at_land(t.land)))
        .opt(Role::Home, seat_town(w, lord.house).filter(|t| t.v() != town.v))
        .opt(Role::Liege, realm_liege(w, lord.house))
        .opt(Role::Target, target);
    if !k.has(Role::Place) {
        return;
    }
    out.push(Lead {
        hook: hk,
        archetype: Archetype::Board,
        subject: format!("town:{}", town.v),
        cast: k.list(),
        shapes: vec![ArcShape::Restoration],
        weight,
    });
}

/// A town sacked within living memory that still stands, as its lord now asks the board for it.
fn sacked_towns(w: &StoryWorld, cfg: &Config, out: &mut Vec<Lead>) {
    // In the order each town was first sacked, holding its last sack.
    let mut last: Vec<(TownId, &RealmEvent)> = vec![];
    for e in w.history() {
        let Event::SiegeSettled { town, outcome: Outcome::Sacked, .. } = e.what else { continue };
        if !w.within(e.head.turn, cfg.memory_years) {
            continue;
        }
        match last.iter_mut().find(|(t, _)| *t == town) {
            Some(slot) => slot.1 = e,
            None => last.push((town, e)),
        }
    }
    for (town, ss) in last {
        let Some(lord) = w.town(town).and_then(|t| lord_of(w, t.land)) else { continue };
        let by = HouseId::new(ss.figure(0));
        board(w, hook_at(HookKind::TownSacked, ss), lord, town, Some(by), 25 + w.recency(ss.head.turn), out);
    }
}

/// An heirloom lost in a land is asked back by the last living house that held it, or sought by the lord of the land
/// it lies in; one held by a house that took it is asked back by the last living house that had it before.
fn heirlooms(w: &StoryWorld, out: &mut Vec<Lead>) {
    for a in w.s.artifacts.values() {
        let Some(latest) = a.life.last() else { continue };
        let cur = a.holder;
        let former = w.holders(a.id).iter().rev().copied().find(|h| cur != Some(*h) && w.ruler(*h).is_some());
        let mv = w.last_move(a.id);
        let weight = 25 + if a.form == ArtifactForm::Crown { 10 } else { 0 } + w.recency(latest.turn);
        let kind = if cur.is_none() { HookKind::HeirloomLost } else { HookKind::HeirloomTaken };
        let mut k = Casting::default().put(Role::Prize, Ref::artifact(a.id));
        let shapes;
        match cur {
            None => {
                let lies = a.lost_at.or_else(|| mv.map(|m| m.head.at)).filter(|l| w.land(*l).is_some());
                let asker = former.or_else(|| lies.and_then(|l| w.ix.realm_house(l)).filter(|h| w.ruler(*h).is_some()));
                let (Some(lies), Some(asker)) = (lies, asker) else { continue };
                k = k
                    .put(Role::Patron, r(w.ruler(asker).expect("an asker rules")))
                    .opt(Role::Place, w.at_land(lies))
                    .opt(Role::Home, seat_town(w, asker));
                shapes = if former.is_some() {
                    vec![ArcShape::Restoration]
                } else {
                    vec![ArcShape::Inheritance, ArcShape::Restoration]
                };
            }
            Some(cur) => {
                let (Some(former), Some(rival)) = (former, w.ruler(cur)) else { continue };
                k = k
                    .put(Role::Patron, r(w.ruler(former).expect("a former holder rules")))
                    .put(Role::Rival, r(rival))
                    .opt(Role::Place, w.at_house(cur))
                    .opt(Role::Home, seat_town(w, former));
                let plundered = mv.is_some_and(|m| matches!(m.what, Event::ArtifactMoved { how: Loss::Plundered, .. }));
                shapes = if plundered {
                    vec![ArcShape::Vengeance, ArcShape::Restoration]
                } else {
                    vec![ArcShape::Restoration, ArcShape::Betrayal]
                };
            }
        }
        if !k.has(Role::Place) {
            continue;
        }
        out.push(Lead {
            hook: hook(kind, *latest),
            archetype: Archetype::Recovery,
            subject: format!("heirloom:{}", a.id.v),
            cast: k.list(),
            shapes,
            weight,
        });
    }
}

fn from_house(w: &StoryWorld, parent: Option<PersonId>, h: HouseId) -> bool {
    parent.and_then(|p| w.house_of(p)) == Some(h)
}

/// A fallen house's blood in a living one: its eldest adult with a parent of that house, and its old seat.
fn fallen_houses(w: &StoryWorld, out: &mut Vec<Lead>) {
    for e in w.history() {
        let Event::HouseEnded { house } = e.what else { continue };
        let heir = w
            .s
            .people
            .values()
            .filter(|p| p.alive() && w.ix.adult(p) && w.living(p.house) && p.house != house)
            .filter(|p| from_house(w, p.mother, house) || from_house(w, p.father, house))
            .min_by_key(|p| (p.born_turn, p.id));
        let seat = w.ix.barony(e.head.at);
        let (Some(heir), Some(seat)) = (heir, seat) else { continue };
        let Some(holder) = holder(w, seat).filter(|p| p.house != heir.house) else { continue };
        let prize = w
            .s
            .artifacts
            .values()
            .filter(|a| a.holder.is_some())
            .filter(|a| w.last_move(a.id).is_some_and(|m| matches!(m.what, Event::ArtifactMoved { how: Loss::Extinction, .. })))
            .filter(|a| w.holders(a.id).contains(&house))
            .find(|a| a.holder != Some(heir.house))
            .map(|a| Ref::artifact(a.id));
        let liege = liege_of(w, seat).filter(|p| p.house != heir.house && p.id != holder.id);
        let k = Casting::default()
            .put(Role::Patron, r(heir))
            .put(Role::Heir, r(heir))
            .put(Role::Holder, r(holder))
            .put(Role::Goal, Ref::holding(seat.id))
            .opt(Role::Place, w.at_land(e.head.at))
            .opt(Role::Town, w.ix.seat_town(seat).map(|t| Ref::town(t.id)))
            .opt(Role::Prize, prize)
            .opt(Role::Liege, liege.map(r));
        if !k.has(Role::Place) {
            continue;
        }
        out.push(Lead {
            hook: hook_at(HookKind::HouseEnded, e),
            archetype: Archetype::Inheritance,
            subject: format!("blood:{}", house.v),
            cast: k.list(),
            shapes: vec![ArcShape::Inheritance, ArcShape::ExileAndReturn],
            weight: 40 + w.recency(e.head.turn),
        });
    }
}

/// A living figure of note and the latest unsettled wrong between their house and another: a wrong their house did
/// makes an arc of atonement, one it suffered an arc of standing firm.
fn figures(w: &StoryWorld, out: &mut Vec<Lead>) {
    for e in w.history() {
        let Event::EpithetEarned { person, .. } = e.what else { continue };
        let Some(fig) = w.person(person).filter(|p| p.alive() && w.living(p.house)) else { continue };
        let mine = fig.house;
        let wrongs = w.wrongs().iter().filter(|g| {
            (g.against == mine || g.holder == mine)
                && g.holder != g.against
                && w.ruler(if g.against == mine { g.holder } else { g.against }).is_some()
        });
        let Some(wrong) = first_max_by(wrongs, |a, b| (a.since_turn, a.id).cmp(&(b.since_turn, b.id))) else { continue };
        let did_it = wrong.against == mine;
        let other = if did_it { wrong.holder } else { wrong.against };
        let k = Casting::default()
            .put(Role::Patron, r(fig))
            .put(Role::Figure, r(fig))
            .put(Role::Target, r(w.ruler(other).expect("the other house rules")))
            .opt(Role::Place, w.at_house(other))
            .opt(Role::Home, seat_town(w, mine));
        if !k.has(Role::Place) {
            continue;
        }
        let shapes = if did_it { vec![ArcShape::Redemption] } else { vec![ArcShape::Restoration, ArcShape::Vengeance] };
        out.push(Lead {
            hook: hook_at(HookKind::Epithet, e),
            archetype: Archetype::FigureArc,
            subject: format!("figure:{}", fig.id.v),
            cast: k.list(),
            shapes,
            weight: 45 + w.recency(e.head.turn),
        });
    }
}

/// A grown child of someone slain in war, while the one who slew them lives: the wronged figure's arc.
fn orphans(w: &StoryWorld, out: &mut Vec<Lead>) {
    for e in w.history() {
        let Event::PersonDied { person, death: Death::War } = e.what else { continue };
        let theirs = w.house_of(person);
        let killer = siege_of(w, e)
            .and_then(victor)
            .and_then(|v| w.person(v))
            .filter(|p| p.alive() && w.living(p.house) && theirs != Some(p.house));
        let Some(killer) = killer else { continue };
        for c in w.ix.children(person) {
            if !c.alive() || !w.ix.adult(c) || !w.living(c.house) || c.house == killer.house {
                continue;
            }
            let k = Casting::default()
                .put(Role::Patron, r(c))
                .put(Role::Figure, r(c))
                .put(Role::Target, r(killer))
                .put(Role::Fallen, Ref::person(person))
                .opt(Role::Place, w.at_house(killer.house))
                .opt(Role::Home, seat_town(w, c.house));
            if !k.has(Role::Place) {
                continue;
            }
            out.push(Lead {
                hook: hook_at(HookKind::ParentSlain, e),
                archetype: Archetype::FigureArc,
                subject: format!("figure:{}", c.id.v),
                cast: k.list(),
                shapes: vec![ArcShape::Vengeance, ArcShape::Restoration],
                weight: 35 + w.recency(e.head.turn),
            });
        }
    }
}

/// One who sacked a town that still stands, while its lord now is of another house: an arc of atonement.
fn sackers(w: &StoryWorld, out: &mut Vec<Lead>) {
    for e in w.history() {
        let Event::SiegeSettled { town, outcome, .. } = e.what else { continue };
        if outcome == Outcome::Held {
            continue;
        }
        let fig = victor(e).and_then(|v| w.person(v)).filter(|p| p.alive() && w.living(p.house));
        let (Some(fig), Some(t)) = (fig, w.town(town)) else { continue };
        let Some(lord) = lord_of(w, t.land).filter(|l| l.house != fig.house) else { continue };
        let k = Casting::default()
            .put(Role::Patron, r(fig))
            .put(Role::Figure, r(fig))
            .put(Role::Target, r(lord))
            .put(Role::Town, Ref::town(town))
            .opt(Role::Place, w.at_land(t.land))
            .opt(Role::Home, seat_town(w, fig.house));
        if !k.has(Role::Place) {
            continue;
        }
        out.push(Lead {
            hook: hook_at(HookKind::TownSacked, e),
            archetype: Archetype::FigureArc,
            subject: format!("figure:{}", fig.id.v),
            cast: k.list(),
            shapes: vec![ArcShape::Redemption],
            weight: 40 + w.recency(e.head.turn),
        });
    }
}

/// The founder of a house raised on a masterless seat, still living: a lord of no birth, whose arc is to be accepted.
fn founders(w: &StoryWorld, out: &mut Vec<Lead>) {
    for e in w.history() {
        let Event::HouseRaised { house, founder } = &e.what else { continue };
        let mine = house.id;
        let Some(fig) = w.person(founder.id).filter(|p| p.alive() && w.living(mine)) else { continue };
        let seat = w.home(mine);
        let culture = w.ix.culture_of(mine);
        let matched = w
            .s
            .houses
            .values()
            .filter(|h| h.living() && h.id != mine && w.ruler(h.id).is_some())
            .filter(|h| culture.marries(w.ix.culture(&h.culture)) && w.land(w.home(h.id)).is_some())
            .min_by_key(|h| (w.ix.geo.hops(seat, w.home(h.id)), h.id))
            .and_then(|h| w.ruler(h.id));
        let old = w
            .history()
            .iter()
            .filter_map(|x| match x.what {
                Event::HouseEnded { house } if x.head.at == seat && x.head.turn <= e.head.turn => Some(house),
                _ => None,
            })
            .last();
        let relic = old.and_then(|o| {
            w.s.artifacts
                .values()
                .find(|a| a.holder.is_none() && a.lost_at.is_some() && w.holders(a.id).contains(&o))
                .map(|a| Ref::artifact(a.id))
        });
        let k = Casting::default()
            .put(Role::Patron, r(fig))
            .put(Role::Figure, r(fig))
            .opt(Role::Target, matched.map(r))
            .opt(Role::Town, seat_town(w, mine))
            .opt(Role::Place, w.at_land(seat))
            .opt(Role::Goal, w.realm(mine).map(|x| Ref::holding(x.id)))
            .opt(Role::Prize, relic);
        if !k.has(Role::Target) || !k.has(Role::Town) || !k.has(Role::Place) || !k.has(Role::Goal) {
            continue;
        }
        out.push(Lead {
            hook: hook_at(HookKind::HouseRaised, e),
            archetype: Archetype::FigureArc,
            subject: format!("figure:{}", fig.id.v),
            cast: k.list(),
            shapes: vec![ArcShape::Succession, ArcShape::Restoration],
            weight: 30 + w.recency(e.head.turn),
        });
    }
}

/// A people who deal with players offers its relic (or a plot in its land and coin from its seat) for a deed against
/// its enemy: a house it is at war with, the house it last swore a wrong on, or the strongest house of a people it is
/// always at odds with.
fn bargains(w: &StoryWorld, cfg: &Config, out: &mut Vec<Lead>) {
    for h in w.s.houses.values() {
        if !cfg.bargainers.contains(&h.culture) {
            continue;
        }
        let patron = w.ruler(h.id);
        let relic = w.s.artifacts.values().find(|a| a.holder == Some(h.id) && !a.life.is_empty());
        let enemy = w
            .s
            .wars
            .values()
            .filter(|x| x.involves(h.id))
            .map(|x| if x.attacker == h.id { x.defender } else { x.attacker })
            .find(|o| w.ruler(*o).is_some())
            .or_else(|| {
                let sworn = w.wrongs().iter().filter(|g| g.holder == h.id && g.against != h.id && w.ruler(g.against).is_some());
                first_max_by(sworn, |a, b| (a.since_turn, a.id).cmp(&(b.since_turn, b.id))).map(|g| g.against)
            })
            .or_else(|| {
                let foes = w.s.houses.values().filter(|o| {
                    o.living()
                        && w.ruler(o.id).is_some()
                        && w.realm(o.id).is_some()
                        && w.ix.culture(&o.culture).hostile_to(w.ix.culture(&h.culture))
                });
                let power = |o: &&crate::realm::model::House| w.ix.power(w.realm(o.id).expect("a realm"));
                first_max_by(foes, |a, b| power(a).cmp(&power(b)).then(b.id.cmp(&a.id))).map(|o| o.id)
            });
        let (Some(patron), Some(enemy)) = (patron, enemy) else { continue };
        let k = Casting::default()
            .put(Role::Patron, r(patron))
            .opt(Role::Prize, relic.map(|a| Ref::artifact(a.id)))
            .put(Role::Target, r(w.ruler(enemy).expect("an enemy rules")))
            .opt(Role::Place, w.at_house(enemy))
            .opt(Role::Home, seat_town(w, h.id));
        if !k.has(Role::Place) || (!k.has(Role::Prize) && (!k.has(Role::Home) || w.at_house(h.id).is_none())) {
            continue;
        }
        let hk = match relic {
            Some(a) => hook(HookKind::Offer, *a.life.last().expect("a relic with a life")),
            None => Hook { kind: HookKind::Offer, event: -1, turn: w.turn() },
        };
        out.push(Lead {
            hook: hk,
            archetype: Archetype::Bargain,
            subject: format!("offer:{}", h.id.v),
            cast: k.list(),
            shapes: vec![ArcShape::Betrayal, ArcShape::Vengeance],
            weight: 30 + w.recency(w.turn()),
        });
    }
}
