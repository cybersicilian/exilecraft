//! Ledger-backed pasts for newcomers (#1721): where they came from, what befell it during their life,
//! and the trait lean, lasting memory and tie it gives them.

use super::world::{StoryWorld, TURNS_A_YEAR};
use crate::dice;
use crate::realm::event::{Death, Event, Outcome, RealmEvent};
use crate::realm::ids::{CultureId, HouseId, LandId, SiteId};
use crate::realm::model::{How, Site, SiteKind};
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum OriginKind {
    StandingTown,
    BurnedHamlet,
    FallenHall,
    BeastRuin,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum BefellKind {
    Sack,
    Battle,
    BeastRaid,
    Plague,
    Wedding,
    LordServed,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash, Serialize, Deserialize)]
#[serde(tag = "kind", content = "id", rename_all = "SCREAMING_SNAKE_CASE")]
pub enum PastTie {
    WrongedByHouse(HouseId),
    KinInTown(SiteId),
    SiteToTell(SiteId),
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PastFacts {
    pub origin: SiteId,
    pub origin_kind: OriginKind,
    pub origin_event: i64,
    pub befell: BefellKind,
    pub experience_event: i64,
    pub tie: PastTie,
}

impl BefellKind {
    /// The Legends trait id this past leans a newcomer toward (mods/exile-legends `traits.json`).
    pub fn trait_lean(self) -> &'static str {
        match self {
            BefellKind::Sack => "homesick",
            BefellKind::Battle | BefellKind::BeastRaid => "watchful",
            BefellKind::Plague => "solitary",
            BefellKind::Wedding => "gregarious",
            BefellKind::LordServed => "house_proud",
        }
    }

    /// Lasting memory weight (`-3` or `+3`, reaching `SAID = 3` when nothing louder is on their mind).
    pub fn memory_weight(self) -> i32 {
        match self {
            BefellKind::Wedding | BefellKind::LordServed => 3,
            BefellKind::Sack | BefellKind::Battle | BefellKind::BeastRaid | BefellKind::Plague => -3,
        }
    }
}

pub fn classify_origin(site: &Site) -> OriginKind {
    match &site.fell {
        None => OriginKind::StandingTown,
        Some(fall) => match fall.how {
            How::Ravaged => OriginKind::BeastRuin,
            How::Razed if site.kind != SiteKind::Seat => OriginKind::BurnedHamlet,
            _ => OriginKind::FallenHall,
        },
    }
}

pub fn classify_befell(event: &RealmEvent) -> Option<BefellKind> {
    match &event.what {
        Event::SiegeSettled { outcome, .. } => match outcome {
            Outcome::Sacked | Outcome::Razed => Some(BefellKind::Sack),
            Outcome::Held | Outcome::Taken => Some(BefellKind::Battle),
        },
        Event::SiteFell { how, .. } => Some(match how {
            How::Ravaged => BefellKind::BeastRaid,
            _ => BefellKind::Sack,
        }),
        Event::BeastRaided { .. } => Some(BefellKind::BeastRaid),
        Event::PersonDied { death: Death::Plague, .. } => Some(BefellKind::Plague),
        Event::Married { .. } => Some(BefellKind::Wedding),
        Event::HouseRaised { .. } | Event::HeirSucceeded { .. } => Some(BefellKind::LordServed),
        _ => None,
    }
}

fn at_site(e: &RealmEvent, site: &Site) -> bool {
    e.head.site == Some(site.id) || matches!(e.what, Event::SiteFell { site: fall, .. } if fall == site.id)
}

fn tie_for(world: &StoryWorld, site: &Site, origin_kind: OriginKind, event: &RealmEvent) -> PastTie {
    if let Event::SiegeSettled { war, outcome, .. } = event.what
        && matches!(outcome, Outcome::Sacked | Outcome::Razed | Outcome::Taken)
        && let Some(w) = world.war(war)
        && site.house.is_none_or(|h| h != w.attacker)
    {
        return PastTie::WrongedByHouse(w.attacker);
    }
    match origin_kind {
        OriginKind::StandingTown => PastTie::KinInTown(site.id),
        _ => PastTie::SiteToTell(site.id),
    }
}

/// Picks a nearby settlement of `people` that stood at birth and an event there during `age_years` of life.
pub fn pick(world: &StoryWorld, home: LandId, people: &CultureId, age_years: i32, seed: u64) -> Option<PastFacts> {
    if age_years < 0 {
        return None;
    }
    let land = world.land(home)?;
    let birth = world.turn() - age_years * TURNS_A_YEAR;
    let mut nearby: Vec<LandId> = land.neighbours().collect();
    nearby.push(home);

    let mut candidates = Vec::new();
    for s in world.s.sites.values() {
        if !s.settlement() || !nearby.contains(&s.land) || &s.builder != people {
            continue;
        }
        if s.made.turn > birth || s.fell.as_ref().is_some_and(|f| f.by.turn < birth) {
            continue;
        }
        if world.event(s.made.event_id).is_none() {
            continue;
        }
        let ok = classify_origin(s);
        let max_turn = s.fell.as_ref().map_or(world.turn(), |f| f.by.turn);
        for e in world.history() {
            if e.head.turn < birth || e.head.turn > world.turn() || e.head.turn > max_turn {
                continue;
            }
            if !at_site(e, s) {
                continue;
            }
            let Some(befell) = classify_befell(e) else {
                continue;
            };
            candidates.push(PastFacts {
                origin: s.id,
                origin_kind: ok,
                origin_event: s.made.event_id,
                befell,
                experience_event: e.head.id,
                tie: tie_for(world, s, ok, e),
            });
        }
    }
    if candidates.is_empty() {
        return None;
    }
    let idx = dice::pick(seed as i64, world.turn(), 0x7061_7374, home.l(), age_years, candidates.len() as i32) as usize;
    Some(candidates[idx])
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::realm::event::{Cause, Head};

    fn dummy_head(id: i64, turn: i32, site: SiteId) -> Head {
        Head {
            id,
            turn,
            causes: vec![],
            at: LandId::new(0),
            figures: vec![],
            salience: 50,
            feature: None,
            site: Some(site),
        }
    }

    #[test]
    fn classifications_map_traits_and_memory_weights() {
        let s_id = SiteId::new(1);
        let site = Site {
            id: s_id,
            kind: SiteKind::Hamlet,
            land: LandId::new(0),
            to: None,
            slot: Some(0),
            feature: None,
            builder: CultureId::new("settlers"),
            house: None,
            made: Cause { event_id: 1, turn: 1 },
            fell: None,
            names: vec![],
        };
        assert_eq!(classify_origin(&site), OriginKind::StandingTown);

        let plague = RealmEvent {
            what: Event::PersonDied { person: crate::realm::ids::PersonId::new(1), death: Death::Plague },
            head: dummy_head(2, 10, s_id),
        };
        assert_eq!(classify_befell(&plague), Some(BefellKind::Plague));
        assert_eq!(BefellKind::Plague.trait_lean(), "solitary");
        assert_eq!(BefellKind::Plague.memory_weight(), -3);
        assert_eq!(BefellKind::Wedding.trait_lean(), "gregarious");
        assert_eq!(BefellKind::Wedding.memory_weight(), 3);
    }
}
