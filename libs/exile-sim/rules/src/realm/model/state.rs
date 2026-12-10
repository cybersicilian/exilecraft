//! Everything the realm layer owns.

use super::*;
use crate::codec::{Keyed, sorted};
use crate::realm::ids::{ArtifactId, BeastId, GrudgeId, HoldingId, HouseId, PersonId, PlotId, SiteId, WarId};
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

/// One snapshot of the realms. Every table is in key order, on the wire as well as here. `turn` is the season to come.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct RealmState {
    pub version: i32,
    pub turn: i32,
    pub next_id: i32,
    #[serde(with = "sorted")]
    pub holdings: BTreeMap<HoldingId, Holding>,
    #[serde(with = "sorted")]
    pub houses: BTreeMap<HouseId, House>,
    #[serde(with = "sorted")]
    pub people: BTreeMap<PersonId, Person>,
    #[serde(with = "sorted")]
    pub lineages: BTreeMap<PersonId, Lineage>,
    #[serde(with = "sorted")]
    pub claims: BTreeMap<<Claim as Keyed>::Key, Claim>,
    #[serde(with = "sorted")]
    pub grudges: BTreeMap<GrudgeId, Grudge>,
    #[serde(with = "sorted")]
    pub wars: BTreeMap<WarId, War>,
    #[serde(with = "sorted")]
    pub pacts: BTreeMap<<Pact as Keyed>::Key, Pact>,
    #[serde(with = "sorted")]
    pub pending: BTreeMap<<PendingSiege as Keyed>::Key, PendingSiege>,
    #[serde(with = "sorted")]
    pub artifacts: BTreeMap<ArtifactId, Artifact>,
    #[serde(with = "sorted")]
    pub sites: BTreeMap<SiteId, Site>,
    #[serde(with = "sorted")]
    pub beasts: BTreeMap<BeastId, Beast>,
    #[serde(with = "sorted")]
    pub plots: BTreeMap<PlotId, Plot>,
    pub de_jure: DeJure,
    /// Players' characters and companies (docs/plans/ck3-layer.md); left off the wire while empty, as the Java does.
    #[serde(default, skip_serializing_if = "BTreeMap::is_empty", with = "sorted")]
    pub seats: BTreeMap<String, Seat>,
    #[serde(default, skip_serializing_if = "BTreeMap::is_empty", with = "sorted")]
    pub companies: BTreeMap<String, CompanyHouse>,
}

impl RealmState {
    /// Refuses a state from another version of the records.
    pub fn check(&self) -> Result<(), String> {
        match self.version == crate::realm::VERSION {
            true => Ok(()),
            false => Err(format!("realm data of version {}, not {}", self.version, crate::realm::VERSION)),
        }
    }
}
