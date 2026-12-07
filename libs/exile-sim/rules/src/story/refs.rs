//! A pointer into the ledger a questline is built from. Every role, objective, deed and reward names one, so nothing a
//! questline says can point outside the history. Refs sort by kind, then id; they print as the Java's records do,
//! since the director's reasons for turning a telling down name them.

use crate::realm::ids::*;
use serde::{Deserialize, Serialize};
use std::fmt;

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash, Serialize, Deserialize)]
#[serde(tag = "@type")]
pub enum Ref {
    PersonRef { id: PersonId },
    HouseRef { id: HouseId },
    HoldingRef { id: HoldingId },
    LandRef { id: LandId },
    TownRef { id: TownId },
    ArtifactRef { id: ArtifactId },
    WarRef { id: WarId },
    /// A place the history made: a tomb, a battlefield, a ruin, a lair.
    SiteRef { id: SiteId },
    /// A beast the history knows.
    BeastRef { id: BeastId },
}

impl Ref {
    pub fn person(id: PersonId) -> Ref {
        Ref::PersonRef { id }
    }
    pub fn house(id: HouseId) -> Ref {
        Ref::HouseRef { id }
    }
    pub fn holding(id: HoldingId) -> Ref {
        Ref::HoldingRef { id }
    }
    pub fn land(id: LandId) -> Ref {
        Ref::LandRef { id }
    }
    pub fn town(id: TownId) -> Ref {
        Ref::TownRef { id }
    }
    pub fn artifact(id: ArtifactId) -> Ref {
        Ref::ArtifactRef { id }
    }
    pub fn war(id: WarId) -> Ref {
        Ref::WarRef { id }
    }
    pub fn site(id: SiteId) -> Ref {
        Ref::SiteRef { id }
    }
    pub fn beast(id: BeastId) -> Ref {
        Ref::BeastRef { id }
    }

    /// The id's number.
    pub fn v(&self) -> i32 {
        match *self {
            Ref::PersonRef { id } => id.v,
            Ref::HouseRef { id } => id.v,
            Ref::HoldingRef { id } => id.v,
            Ref::LandRef { id } => id.v,
            Ref::TownRef { id } => id.v,
            Ref::ArtifactRef { id } => id.v,
            Ref::WarRef { id } => id.v,
            Ref::SiteRef { id } => id.v,
            Ref::BeastRef { id } => id.v,
        }
    }

    /// The person it names, if it names one.
    pub fn as_person(&self) -> Option<PersonId> {
        match *self {
            Ref::PersonRef { id } => Some(id),
            _ => None,
        }
    }

    fn names(&self) -> (&'static str, &'static str) {
        match self {
            Ref::PersonRef { .. } => ("PersonRef", "PersonId"),
            Ref::HouseRef { .. } => ("HouseRef", "HouseId"),
            Ref::HoldingRef { .. } => ("HoldingRef", "HoldingId"),
            Ref::LandRef { .. } => ("LandRef", "LandId"),
            Ref::TownRef { .. } => ("TownRef", "TownId"),
            Ref::ArtifactRef { .. } => ("ArtifactRef", "ArtifactId"),
            Ref::WarRef { .. } => ("WarRef", "WarId"),
            Ref::SiteRef { .. } => ("SiteRef", "SiteId"),
            Ref::BeastRef { .. } => ("BeastRef", "BeastId"),
        }
    }
}

/// As the Java record prints: `PersonRef[id=PersonId[v=5]]`.
impl fmt::Display for Ref {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        let (kind, id) = self.names();
        write!(f, "{kind}[id={id}[v={}]]", self.v())
    }
}
