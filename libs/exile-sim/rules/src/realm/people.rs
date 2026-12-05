//! The peoples and beasts, as data: every difference between them is a value here, and no step switches on a people.

use super::ids::CultureId;
use super::model::Rank;
use super::world::FeatureKind;
use crate::codec::{Keyed, pairs};
use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, BTreeSet};

/// How a people passes a title on. Landless peoples never hold one.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum SuccessionLaw {
    EldestChild,
    EldestKin,
    Partition,
    Elective,
    Appointed,
    Landless,
}

/// A ruler's leanings. Each biases a choice the rules make.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum TraitTag {
    Greedy,
    Generous,
    Ambitious,
    Content,
    Proud,
    Humble,
    Just,
    Cruel,
    Pious,
    Crafty,
}

impl TraitTag {
    pub const ALL: [TraitTag; 10] = [
        Self::Greedy,
        Self::Generous,
        Self::Ambitious,
        Self::Content,
        Self::Proud,
        Self::Humble,
        Self::Just,
        Self::Cruel,
        Self::Pious,
        Self::Crafty,
    ];

    /// The trait this one clashes with.
    pub fn opposite(self) -> Option<TraitTag> {
        Some(match self {
            Self::Greedy => Self::Generous,
            Self::Generous => Self::Greedy,
            Self::Ambitious => Self::Content,
            Self::Content => Self::Ambitious,
            Self::Proud => Self::Humble,
            Self::Humble => Self::Proud,
            Self::Just => Self::Cruel,
            Self::Cruel => Self::Just,
            Self::Pious | Self::Crafty => return None,
        })
    }

    /// How well `a`'s leanings sit with `b`'s, -2..2: one up for each trait they share, one down for each of `a`'s
    /// that `b` clashes with.
    pub fn affinity(a: &BTreeSet<TraitTag>, b: &BTreeSet<TraitTag>) -> i32 {
        let mut score = 0;
        for t in a {
            if b.contains(t) {
                score += 1;
            } else if t.opposite().is_some_and(|o| b.contains(&o)) {
                score -= 1;
            }
        }
        score.clamp(-2, 2)
    }
}

/// A people's words for its titles and its naming stock. The core picks entries by seeded index and stores the picked
/// entry itself, so a later change to these lists never renames anyone.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct RankNames {
    pub barony: String,
    pub duchy: String,
    pub kingdom: String,
    pub baron: String,
    pub duke: String,
    pub king: String,
    pub given: Vec<String>,
    pub houses: Vec<String>,
    pub house_heads: Vec<String>,
    pub house_tails: Vec<String>,
}

impl RankNames {
    pub fn title(&self, r: Rank) -> &str {
        match r {
            Rank::Barony => &self.barony,
            Rank::Duchy => &self.duchy,
            Rank::Kingdom => &self.kingdom,
        }
    }

    pub fn ruler(&self, r: Rank) -> &str {
        match r {
            Rank::Barony => &self.baron,
            Rank::Duchy => &self.duke,
            Rank::Kingdom => &self.king,
        }
    }

    /// The given name at a seeded pick, wrapped onto the list; "" when the people has none.
    pub fn given_at(&self, pick: i32) -> &str {
        if self.given.is_empty() {
            return "";
        }
        &self.given[pick.rem_euclid(self.given.len() as i32) as usize]
    }

    /// The first given name, walking on from the pick, that no `living` member bears: a name the house has never
    /// `borne` first, then one it has, then the pick itself.
    pub fn given_free(&self, pick: i32, living: &BTreeSet<&str>, borne: impl Fn(&str) -> bool) -> &str {
        for fresh in [true, false] {
            for i in 0..self.given.len() as i32 {
                let g = self.given_at(pick.wrapping_add(i));
                if !living.contains(g) && !(fresh && borne(g)) {
                    return g;
                }
            }
        }
        self.given_at(pick)
    }

    /// A house key `house.<name>` no house in `used` bears: a founding name walking on from the pick, else a coined
    /// head-and-tail name, else two coined names joined.
    pub fn house_key(&self, pick: i32, used: &BTreeSet<&str>) -> String {
        let n = self.houses.len() as i32;
        for i in 0..n {
            let key = format!("house.{}", self.houses[pick.wrapping_add(i).rem_euclid(n) as usize]);
            if !used.contains(key.as_str()) {
                return key;
            }
        }
        let pairs = (self.house_heads.len() * self.house_tails.len()) as i32;
        for i in 0..pairs {
            // A stride coprime with most tables walks every pair.
            let k = pick.wrapping_add(i.wrapping_mul(7919)).rem_euclid(pairs);
            let key = format!("house.{}", self.coin(k));
            if !used.contains(key.as_str()) {
                return key;
            }
        }
        let wide = i64::from(pairs);
        let mut i = 0i64;
        loop {
            let a = (i64::from(pick) + i).rem_euclid(wide) as i32;
            let b = (i64::from(pick) + i / wide + 1).rem_euclid(wide) as i32;
            let key = format!("house.{}-{}", self.coin(a), self.coin(b));
            if !used.contains(key.as_str()) {
                return key;
            }
            i += 1;
        }
    }

    fn coin(&self, pair: i32) -> String {
        let (pair, tails) = (pair as usize, self.house_tails.len());
        format!("{}{}", self.house_heads[pair / tails], self.house_tails[pair % tails])
    }
}

/// A people. Rates are permille, spans are turns.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Culture {
    pub id: CultureId,
    pub law: SuccessionLaw,
    /// The tithe its vassals think fair.
    pub fair_tithe: i32,
    /// How many of a town's people answer a levy.
    pub levy_share: i32,
    /// Resting opinion of its vassals for their liege.
    pub baseline: i32,
    /// Weight on the war score.
    pub aggression: i32,
    /// Declares on neighbours without a claim.
    pub conquest: bool,
    /// A won siege sacks rather than takes.
    pub sacks: bool,
    /// Turns a lost or marriage claim is remembered.
    pub claim_memory: i32,
    /// Heat lost per turn.
    pub grudge_decay: i32,
    /// A war older than this ends in white peace.
    pub max_war_turns: i32,
    /// Chance per season a fed couple has a child.
    pub fertility: i32,
    pub max_children: i32,
    /// May hold titles at all.
    pub landed: bool,
    pub marries_with: BTreeSet<CultureId>,
    pub always_hostile: BTreeSet<CultureId>,
    /// Land kinds it founds on first.
    pub prefers: Vec<String>,
    #[serde(with = "pairs")]
    pub ruler_trait_weights: BTreeMap<TraitTag, i32>,
    pub names: RankNames,
    /// What its artifacts are made of.
    pub materials: Vec<String>,
    /// Features it settles by, most wanted first.
    pub settles_by: Vec<FeatureKind>,
}

impl Culture {
    pub fn marries(&self, other: &Culture) -> bool {
        self.marries_with.contains(&other.id) && other.marries_with.contains(&self.id)
    }

    /// How much this people wants a site on `k`: 0 for none, more for earlier in `settles_by`.
    pub fn wants(&self, k: FeatureKind) -> i32 {
        let n = self.settles_by.len();
        self.settles_by.iter().position(|x| *x == k).map_or(0, |i| (n - i) as i32)
    }

    pub fn hostile_to(&self, other: &Culture) -> bool {
        self.always_hostile.contains(&other.id) || other.always_hostile.contains(&self.id)
    }

    /// The trait at a pick over the weights, the last of them when the pick runs past.
    pub fn trait_at(&self, pick: i32) -> Option<TraitTag> {
        let mut r = pick;
        for (t, w) in &self.ruler_trait_weights {
            r -= w;
            if r < 0 {
                return Some(*t);
            }
        }
        self.ruler_trait_weights.keys().next_back().copied()
    }

    pub fn total_weight(&self) -> i32 {
        self.ruler_trait_weights.values().sum()
    }
}

/// A kind of beast: where it dens, how hard it is to kill, how far it raids, how often it wakes and raids (permille a
/// season) and the epithet its slayer earns.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct BeastKind {
    pub id: String,
    pub dens: Vec<FeatureKind>,
    pub ruins: bool,
    pub might: i32,
    pub reach: i32,
    pub wake_permille: i32,
    pub raid_permille: i32,
    pub epithet: String,
}

impl Keyed for BeastKind {
    type Key = String;

    fn key(&self) -> String {
        self.id.clone()
    }
}
