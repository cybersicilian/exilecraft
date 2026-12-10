//! A player's ties and renown (docs/exile-ai.md § Relationships, #1696, #2433), ported from the Java's `Bonds`,
//! `Renown` and `Epithet`: how an ending a player chose (or an event's reply, which lands as one) warms, cools or
//! swears the figures it touches, and the one name their deeds earn them. Held to the Java's ties at the story
//! goldens' cuts (`tests/ties.rs`).
//!
//! An ending already says whose standing it raises and lowers and whose title it grants: standing gained with a house
//! warms its ruler, standing lost or a kinsman slain cools them, and a house's title swears the player to its ruler.
//! Each figure takes the ending's strongest effect once, so one deed never wrongs a figure twice. Warmth makes a
//! friend, reconciles a rival and cools a nemesis to a rival; coldness makes a rival, turns a friend or anyone close
//! into one, and a rival wronged again into a nemesis. Wronging a figure the player is sworn to is a deed of its own,
//! [`DeedKind::OathBroken`]. Players' own houses are their own business, never a tie here.

use super::adapt::successor;
use super::model::{Bond, BondKind, Deed, DeedKind, Ending, Rank, Reward};
use super::refs::Ref;
use super::world::StoryWorld;
use crate::realm::ids::{HouseId, PersonId};
use crate::realm::people::TraitTag;
use std::collections::{BTreeMap, BTreeSet};

/// The ties after an ending, and the deeds it adds to its own (an oath broken).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Tied {
    pub ties: Vec<Bond>,
    pub deeds: Vec<Deed>,
}

/// What an ending does to one figure; the later the stronger (the Java's enum order).
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord)]
enum Effect {
    Warm,
    Sworn,
    Cold,
}

/// The ties after a questline's ending.
pub fn after(player: &str, ties: &[Bond], questline: &str, e: &Ending, w: &StoryWorld) -> Tied {
    after_reply(player, ties, questline, &e.key, &e.deeds, &e.rewards, w)
}

/// The same for an event's reply (#1698), which lands as an ending does: `chosen` is its key.
pub fn after_reply(
    player: &str,
    ties: &[Bond],
    story: &str,
    chosen: &str,
    done: &[Deed],
    terms: &[Reward],
    w: &StoryWorld,
) -> Tied {
    let mut effects: BTreeMap<i32, Effect> = BTreeMap::new();
    for r in terms {
        match r {
            Reward::Standing { with: Ref::HouseRef { id }, gained } => {
                if let Some(p) = ruler(w, *id) {
                    mark(&mut effects, p, if *gained { Effect::Warm } else { Effect::Cold });
                }
            }
            Reward::Title { rank, of: Ref::HouseRef { id } } if *rank != Rank::Reeve => {
                if let Some(p) = ruler(w, *id) {
                    mark(&mut effects, p, if *rank == Rank::Friend { Effect::Warm } else { Effect::Sworn });
                }
            }
            _ => {}
        }
    }
    for d in done {
        if let (DeedKind::FigureSlain, Ref::PersonRef { id: slain }) = (d.kind, d.subject) {
            effects.remove(&slain.v);
            if let Some(k) = successor(slain, w).filter(|&k| playable(w, k)) {
                mark(&mut effects, k, Effect::Cold);
            }
        }
    }
    let mut next: BTreeMap<i32, Bond> = ties.iter().map(|b| (b.other.v, b.clone())).collect();
    let mut deeds = done.to_vec();
    for (&id, &fx) in &effects {
        let old = next.get(&id).map(|b| b.kind);
        if old == Some(BondKind::Sworn) && fx == Effect::Cold {
            deeds.push(Deed { kind: DeedKind::OathBroken, subject: Ref::person(PersonId::new(id)), object: None });
        }
        match step(old, fx) {
            None => {
                next.remove(&id);
            }
            Some(k) if old != Some(k) => {
                let bond = Bond {
                    player: player.to_string(),
                    other: PersonId::new(id),
                    kind: k,
                    questline: story.to_string(),
                    ending: chosen.to_string(),
                    turn: w.turn(),
                };
                next.insert(id, bond);
            }
            Some(_) => {}
        }
    }
    Tied { ties: next.into_values().collect(), deeds }
}

/// The tie a player has with a figure, if any.
pub fn with(ties: &[Bond], other: PersonId) -> Option<&Bond> {
    ties.iter().find(|b| b.other == other)
}

fn step(old: Option<BondKind>, fx: Effect) -> Option<BondKind> {
    use BondKind::*;
    let Some(k) = old else {
        return Some(match fx {
            Effect::Warm => Friend,
            Effect::Sworn => Sworn,
            Effect::Cold => Rival,
        });
    };
    match fx {
        Effect::Warm => match k {
            Rival => None,
            Nemesis => Some(Rival),
            _ => Some(k),
        },
        Effect::Sworn => Some(match k {
            Nemesis => Rival,
            Couple | Mentor | Apprentice => k,
            _ => Sworn,
        }),
        Effect::Cold => Some(if matches!(k, Rival | Nemesis) { Nemesis } else { Rival }),
    }
}

fn mark(effects: &mut BTreeMap<i32, Effect>, p: PersonId, fx: Effect) {
    let e = effects.entry(p.v).or_insert(fx);
    *e = (*e).max(fx);
}

fn ruler(w: &StoryWorld, h: HouseId) -> Option<PersonId> {
    w.ruler(h).map(|p| p.id).filter(|&p| playable(w, p))
}

/// A living figure of a house no player keeps.
fn playable(w: &StoryWorld, p: PersonId) -> bool {
    w.alive(p) && w.house_of(p).and_then(|h| w.house(h)).is_some_and(|h| !h.player)
}

/// The one name a player's deeds earn them (Ian's card, 2026-12-01: "Earned epithets"): "the Kinslayer", "the
/// Merciful", "Oathbreaker". It carries the realm's traits, so figures read it as they read each other's
/// ([`Epithet::regard`]); `weight` is how heavily it sits, and only a weightier one replaces it ([`Renown`]). `key` is
/// a lang key the play side tells.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Epithet {
    pub key: String,
    pub traits: BTreeSet<TraitTag>,
    pub weight: i32,
}

impl Epithet {
    /// How a figure of these traits regards the bearer, -2..2: a just reeve cools to a cruel name, a crafty one warms.
    pub fn regard(&self, figure: &BTreeSet<TraitTag>) -> i32 {
        TraitTag::affinity(figure, &self.traits)
    }
}

/// An epithet earned once the player has done `count` deeds of these kinds, all told.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Rule {
    pub epithet: Epithet,
    pub deeds: BTreeSet<DeedKind>,
    pub count: i32,
}

impl Rule {
    fn met(&self, tally: &BTreeMap<DeedKind, i32>) -> bool {
        self.deeds.iter().map(|k| tally.get(k).copied().unwrap_or(0)).sum::<i32>() >= self.count
    }

    /// The pack's table, lightest first; the play side may load its own in the same shape.
    pub fn defaults() -> Vec<Rule> {
        use DeedKind::*;
        use TraitTag::*;
        vec![
            rule("faithful", 30, 3, &[Pious], &[ArtifactReturned, ArtifactLaid]),
            rule("beastslayer", 30, 2, &[Proud], &[BeastSlain]),
            rule("generous", 30, 3, &[Generous], &[TownRelieved, TitheRemitted]),
            rule("grasping", 35, 2, &[Greedy], &[ArtifactKept, ArtifactRansomed]),
            rule("peacemaker", 35, 2, &[Humble], &[PeaceCarried, PactOffered]),
            rule("merciful", 40, 2, &[Just, Generous], &[FigureAtoned, WeregildPaid]),
            rule("just", 45, 2, &[Just], &[BetrayerExposed, ClaimProven]),
            rule("sly", 45, 2, &[Crafty, Greedy], &[ProofBuried, BargainKept]),
            rule("kingmaker", 50, 3, &[Ambitious], &[ClaimBacked, ClaimPressed]),
            rule("kinslayer", 60, 3, &[Cruel], &[FigureSlain]),
            rule("oathbreaker", 80, 1, &[Crafty, Cruel], &[OathBroken]),
        ]
    }
}

fn rule(name: &str, weight: i32, count: i32, traits: &[TraitTag], deeds: &[DeedKind]) -> Rule {
    let epithet = Epithet { key: format!("epithet.player.{name}"), traits: traits.iter().copied().collect(), weight };
    Rule { epithet, deeds: deeds.iter().copied().collect(), count }
}

/// What a player's character is known for: the tally of their deeds and the one epithet it has earned them. After each
/// ending, the heaviest [`Rule`] the tally meets is the name, unless the name they bear already weighs as much: a
/// weightier deed replaces it, a lighter one never does.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Renown {
    pub player: String,
    pub tally: BTreeMap<DeedKind, i32>,
    pub epithet: Option<Epithet>,
}

impl Renown {
    pub fn none(player: &str) -> Renown {
        Renown { player: player.to_string(), tally: BTreeMap::new(), epithet: None }
    }

    pub fn after(&self, deeds: &[Deed], table: &[Rule]) -> Renown {
        let mut tally = self.tally.clone();
        for d in deeds {
            *tally.entry(d.kind).or_insert(0) += 1;
        }
        // The heaviest met; between equals, the first key in order (the Java's max with the key reversed).
        let best = table
            .iter()
            .filter(|r| r.met(&tally))
            .map(|r| &r.epithet)
            .max_by(|a, b| a.weight.cmp(&b.weight).then_with(|| b.key.cmp(&a.key)));
        let epithet = match (best, &self.epithet) {
            (Some(b), Some(c)) if b.weight <= c.weight => Some(c.clone()),
            (Some(b), _) => Some(b.clone()),
            (None, c) => c.clone(),
        };
        Renown { player: self.player.clone(), tally, epithet }
    }
}
