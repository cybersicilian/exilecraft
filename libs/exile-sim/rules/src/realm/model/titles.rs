//! Titles on the land, and the fixed map of those that could be.

use crate::codec::{Keyed, pairs};
use crate::realm::ids::{CultureId, HoldingId, LandId, PersonId};
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

/// Liege links always point to a strictly higher rank.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Rank {
    Barony,
    Duchy,
    Kingdom,
}

impl Rank {
    /// One rank up, capped at a kingdom.
    pub fn up(self) -> Rank {
        match self {
            Self::Barony => Self::Duchy,
            Self::Duchy | Self::Kingdom => Self::Kingdom,
        }
    }
}

/// A title on the land. A barony holds one land; a duchy or kingdom holds none directly and is made of its vassals.
/// Opinion is the holding's opinion of its liege (-100..100); `low_seasons` counts its seasons of discontent,
/// `outgrow_seasons` those it has outgrown its liege while unhappy. The tithe is permille.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Holding {
    pub id: HoldingId,
    pub rank: Rank,
    pub lands: Vec<LandId>,
    pub liege: Option<HoldingId>,
    pub holder: Option<PersonId>,
    pub culture: CultureId,
    pub opinion: i32,
    pub low_seasons: i32,
    pub tithe_rate_permille: i32,
    pub legitimacy: i32,
    pub chartered: bool,
    pub outgrow_seasons: i32,
}

impl Holding {
    pub fn with_holder(mut self, h: Option<PersonId>, legitimacy: i32) -> Self {
        self.holder = h;
        self.legitimacy = legitimacy;
        self
    }

    /// A new liege: opinion restarts, the counters reset, the tithe is the new liege's.
    pub fn with_liege(mut self, l: Option<HoldingId>, opinion: i32, rate: i32) -> Self {
        self.liege = l;
        self.opinion = opinion;
        self.tithe_rate_permille = rate;
        self.low_seasons = 0;
        self.outgrow_seasons = 0;
        self
    }

    /// Highest rank first, then by id: the order in which a holder's titles count.
    pub fn precedence(&self) -> (std::cmp::Reverse<Rank>, HoldingId) {
        (std::cmp::Reverse(self.rank), self.id)
    }
}

impl Keyed for Holding {
    type Key = HoldingId;

    fn key(&self) -> HoldingId {
        self.id
    }
}

/// The fixed map of what duchies and kingdoms could be, drawn at genesis. Its ids are reserved holding ids; a title
/// exists only once someone creates it.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DeJure {
    #[serde(with = "pairs")]
    pub duchies: BTreeMap<HoldingId, Vec<LandId>>,
    #[serde(with = "pairs")]
    pub kingdoms: BTreeMap<HoldingId, Vec<HoldingId>>,
}

impl DeJure {
    /// The lands of a de jure duchy or kingdom, sorted.
    pub fn lands(&self, title: HoldingId) -> Vec<LandId> {
        if let Some(d) = self.duchies.get(&title) {
            return d.clone();
        }
        let duchies = self.kingdoms.get(&title).into_iter().flatten();
        let mut out: Vec<LandId> = duchies.flat_map(|d| self.duchies[d].iter().copied()).collect();
        out.sort();
        out
    }

    pub fn duchy_of(&self, land: LandId) -> Option<HoldingId> {
        self.duchies.iter().find(|(_, l)| l.contains(&land)).map(|(id, _)| *id)
    }

    pub fn kingdom_of(&self, duchy: HoldingId) -> Option<HoldingId> {
        self.kingdoms.iter().find(|(_, d)| d.contains(&duchy)).map(|(id, _)| *id)
    }

    pub fn rank_of(&self, title: HoldingId) -> Rank {
        match self.kingdoms.contains_key(&title) {
            true => Rank::Kingdom,
            false => Rank::Duchy,
        }
    }

    /// Every de jure title id, duchies first.
    pub fn titles(&self) -> impl Iterator<Item = HoldingId> + '_ {
        self.duchies.keys().chain(self.kingdoms.keys()).copied()
    }
}
