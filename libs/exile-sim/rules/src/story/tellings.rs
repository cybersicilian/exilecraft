//! The ways a lead can be told: every tenor and mood its facts allow, each built and checked. Grief needs someone
//! dead, faith a pious hand, greed a greedy one (or something to keep), revenge a wrong; farce is never told over the
//! dead.

use super::arcs;
use super::checks;
use super::director::Config;
use super::model::Role::*;
use super::model::*;
use super::refs::Ref;
use super::world::StoryWorld;
use crate::realm::model::{Person, SiteKind};
use crate::realm::people::TraitTag;

const WRONGS: &[HookKind] = &[
    HookKind::KinSlain,
    HookKind::TownSacked,
    HookKind::ParentSlain,
    HookKind::PactBroken,
    HookKind::HeirloomTaken,
    HookKind::PlotAfoot,
    HookKind::MurderUnsolved,
    HookKind::PlotFound,
    HookKind::Epithet,
    HookKind::TownRuined,
    HookKind::BeastRaided,
    HookKind::Offer,
];
const ASKING: &[Role] = &[Patron, Heir, Figure, Claimant];
const MINDS: &[Role] = &[Patron, Heir, Figure, Claimant, Target, Rival, Holder, Liege];

/// Every questline this lead can become; those the checks turn down go to `rejected` if none pass.
pub(super) fn of(l: &Lead, w: &StoryWorld, cfg: &Config, rejected: &mut Vec<String>) -> Vec<Questline> {
    let (mut out, mut bad) = (vec![], vec![]);
    for &shape in &l.shapes {
        for t in tenors(l, shape, w) {
            let q = arcs::build(l, shape, t, w, cfg);
            let why = checks::check(&q, w);
            if !why.is_empty() {
                bad.push(format!("{} ({}): {}", q.id, java_name(t), why.join("; ")));
            } else {
                out.extend(moods(l, t).into_iter().map(|m| q.told(Telling::of(t, m))));
            }
        }
    }
    if out.is_empty() {
        rejected.extend(bad);
    }
    out
}

/// An enum's Java name, as the Java prints it.
pub(super) fn java_name<T: serde::Serialize>(x: T) -> String {
    serde_json::to_value(x).ok().and_then(|v| v.as_str().map(String::from)).expect("an enum name")
}

/// The tenors a lead's archetype can play and its facts allow, in tenor order.
pub(super) fn tenors(l: &Lead, shape: ArcShape, w: &StoryWorld) -> Vec<Tenor> {
    use Tenor::*;
    let plays: &[Tenor] = match l.archetype {
        Archetype::Recovery if l.has(Rival) => &[Revenge, Greed, Belonging, Mercy, Duty],
        Archetype::Recovery => &[Belonging, Greed, Debt, Duty, Grief, Faith],
        Archetype::Vengeance => &[Revenge, Duty, Mercy, Debt, Grief],
        Archetype::Investigation => &[Truth, Duty, Revenge, Ambition, Greed, Grief],
        Archetype::Succession => &[Ambition, Duty, Belonging, Truth, Greed],
        Archetype::Unrest => &[Duty, Mercy, Ambition, Belonging, Greed],
        Archetype::WarLine => &[Duty, Mercy, Ambition, Belonging, Faith],
        Archetype::Inheritance => &[Belonging, Grief, Ambition, Debt, Greed],
        Archetype::Bargain => &[Greed, Debt, Truth, Revenge, Faith],
        Archetype::Bounty => &[Duty, Mercy, Revenge, Belonging, Grief],
        Archetype::Board => &[Mercy, Duty, Debt, Belonging, Grief, Faith],
        Archetype::FigureArc if shape == ArcShape::Redemption => &[Debt, Mercy, Truth, Grief, Faith],
        Archetype::FigureArc if l.hook.kind == HookKind::HouseRaised => &[Belonging, Ambition, Duty, Debt, Faith],
        Archetype::FigureArc => &[Revenge, Mercy, Truth, Grief],
        Archetype::OrderLine => panic!("an order line is told as its crisis"),
    };
    // The Java holds them in an EnumSet: tenor order, whatever order they were named in.
    Tenor::ALL.iter().copied().filter(|t| plays.contains(t) && allowed(*t, l, w)).collect()
}

fn allowed(t: Tenor, l: &Lead, w: &StoryWorld) -> bool {
    match t {
        Tenor::Grief => l.has(Fallen) || l.hook.kind == HookKind::HouseEnded || tomb(l, w),
        Tenor::Faith => minds(l, MINDS, w).iter().any(|p| p.has(TraitTag::Pious)),
        Tenor::Greed => {
            l.has(Prize) || l.archetype == Archetype::Bargain || minds(l, MINDS, w).iter().any(|p| p.has(TraitTag::Greedy))
        }
        Tenor::Revenge => WRONGS.contains(&l.hook.kind),
        _ => true,
    }
}

/// The moods that can tell this lead in this tenor.
pub(super) fn moods(l: &Lead, t: Tenor) -> Vec<Mood> {
    t.moods()
        .into_iter()
        .filter(|m| match m {
            Mood::Farce => {
                !l.has(Fallen) && !l.has(War) && l.archetype != Archetype::Vengeance && l.archetype != Archetype::Bounty
            }
            Mood::Grand => l.has(Goal) || l.has(War) || l.has(Beast) || l.has(Liege) || l.has(Prize),
            Mood::Eerie => {
                l.has(Site)
                    || l.has(Fallen)
                    || l.has(Beast)
                    || l.archetype == Archetype::Bargain
                    || l.archetype == Archetype::Investigation
            }
            _ => true,
        })
        .collect()
}

/// How well a tenor suits who asks, 0..1: the share of their traits that lean to it.
pub(super) fn fit(l: &Lead, t: Tenor, w: &StoryWorld) -> f64 {
    let mut traits: Vec<TraitTag> = vec![];
    for p in minds(l, ASKING, w) {
        for x in &p.traits {
            if !traits.contains(x) {
                traits.push(*x);
            }
        }
    }
    if traits.is_empty() {
        return 0.0;
    }
    traits.iter().filter(|x| Tenor::of(**x) == t).count() as f64 / traits.len() as f64
}

/// The moods a shape can close in, best first.
pub(super) fn closes(s: ArcShape) -> [Mood; 3] {
    use Mood::*;
    match s {
        ArcShape::Restoration => [Hopeful, Tender, Grand],
        ArcShape::Betrayal => [Bitter, Grim, Wry],
        ArcShape::Succession => [Grand, Bitter, Hopeful],
        ArcShape::Vengeance => [Grim, Bitter, Tender],
        ArcShape::Redemption => [Tender, Hopeful, Bitter],
        ArcShape::Curse => [Eerie, Grim, Hopeful],
        ArcShape::ExileAndReturn => [Hopeful, Grand, Bitter],
        ArcShape::Inheritance => [Tender, Grand, Wry],
        ArcShape::Investigation => [Bitter, Hopeful, Wry],
    }
}

fn tomb(l: &Lead, w: &StoryWorld) -> bool {
    matches!(l.role(Site), Some(Ref::SiteRef { id }) if w.site(*id).is_some_and(|s| s.kind == SiteKind::Tomb))
}

/// The people cast in these roles, each once, in cast order.
fn minds<'a>(l: &Lead, roles: &[Role], w: &StoryWorld<'a>) -> Vec<&'a Person> {
    let mut out: Vec<&Person> = vec![];
    for c in l.cast.iter().filter(|c| roles.contains(&c.role)) {
        if let Some(p) = c.reference.as_person().and_then(|id| w.person(id))
            && !out.iter().any(|x| x.id == p.id)
        {
            out.push(p);
        }
    }
    out
}
