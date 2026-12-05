//! The rules' inputs that are not state: the seed, the peoples, the tuning and the beasts' roster.

use super::ids::CultureId;
use super::people::{BeastKind, Culture};
use crate::codec::{pairs, sorted};
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

/// Every threshold the world turn uses that is not a people's own. Rates are permille, spans are turns (seasons).
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Tuning {
    /// Share of the gap to its target that opinion closes each season, percent.
    pub opinion_pct: i32,
    pub alliance_turns: i32,
    /// The truce after a peace.
    pub truce_turns: i32,
    /// Turns an on-screen siege waits for players before it settles off-screen.
    pub siege_deadline: i32,
    pub artifacts_per_year: i32,
    /// Most major (told) events per realm per season.
    pub majors_per_realm: i32,
    /// Salience at or above which an event is major.
    pub major_salience: i32,
    /// Turns after death a person folds into the lineage.
    pub lineage_after: i32,
    pub adult_turns: i32,
    pub marry_max_age: i32,
    /// Seasons a vassal must outgrow its liege, unhappy, before it is elevated.
    pub outgrow_turns: i32,
    /// Chance a season a small free barony swears to a strong neighbour.
    pub fealty_permille: i32,
    pub marry_permille: i32,
    /// Least match score.
    pub marry_score: i32,
    /// War score above which a ruler declares.
    pub declare_permille: i32,
    /// Levy share below which both sides make white peace.
    pub exhaust_permille: i32,
    /// The same, when a landless order witnesses.
    pub witness_permille: i32,
    /// Turns a blood claim lasts.
    pub blood_lapse: i32,
    /// Farthest a war goal may lie from the attacker's land.
    pub reach_hops: i32,
    /// A seat's treasury, copper, below which its ruler commissions nothing.
    pub commission_treasury: i64,
    pub commission_permille: i32,
    /// Chance a year that a kept heirloom is lost to a mishap.
    pub loss_permille: i32,
    /// Chance a sacked house's heirloom is carried off.
    pub plunder_permille: i32,
    /// Chance a titled couple names a child for a dead grandparent of the house.
    pub regnal_permille: i32,
    /// Opinion at or below which a vassal counts its seasons of discontent toward revolt.
    pub low_opinion: i32,
    /// Opinion at or below which a vassal joins a faction.
    pub faction_opinion: i32,
}

impl Default for Tuning {
    fn default() -> Self {
        Self {
            opinion_pct: 15,
            alliance_turns: 40,
            truce_turns: 8,
            siege_deadline: 2,
            artifacts_per_year: 1,
            majors_per_realm: 1,
            major_salience: 50,
            lineage_after: 120,
            adult_turns: 64,
            marry_max_age: 200,
            outgrow_turns: 8,
            fealty_permille: 100,
            marry_permille: 500,
            marry_score: 40,
            declare_permille: 200,
            exhaust_permille: 400,
            witness_permille: 550,
            blood_lapse: 300,
            reach_hops: 2,
            commission_treasury: 20_000,
            commission_permille: 450,
            loss_permille: 2,
            plunder_permille: 300,
            regnal_permille: 350,
            low_opinion: -25,
            faction_opinion: -10,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct TurnConfig {
    pub version: i32,
    pub seed: i64,
    #[serde(with = "pairs")]
    pub cultures: BTreeMap<CultureId, Culture>,
    pub tuning: Tuning,
    #[serde(with = "sorted")]
    pub beasts: BTreeMap<String, BeastKind>,
}

impl TurnConfig {
    /// The people's data. A state and its config are checked against each other when a world is made, so a people
    /// the config lacks is a fault.
    pub fn culture(&self, id: &CultureId) -> &Culture {
        self.cultures.get(id).unwrap_or_else(|| panic!("unknown people {}", id.v))
    }

    pub fn beast(&self, id: &str) -> &BeastKind {
        self.beasts.get(id).unwrap_or_else(|| panic!("unknown beast {id}"))
    }

    /// A stable 64-bit FNV-1a hash of the whole config, as it travels. (The Java hashes its own printed form, so the
    /// two differ; nothing compares them.)
    pub fn hash(&self) -> i64 {
        let text = serde_json::to_string(self).expect("a config is plain data");
        text.bytes().fold(0xcbf2_9ce4_8422_2325u64, |h, b| (h ^ u64::from(b)).wrapping_mul(0x100_0000_01b3)) as i64
    }

    /// Refuses a config the rules cannot run on.
    pub fn check(&self) -> Result<(), String> {
        for (id, c) in &self.cultures {
            if c.names.house_heads.is_empty() || c.names.house_tails.is_empty() {
                return Err(format!("the people {} coins no house names", id.v));
            }
        }
        Ok(())
    }
}
