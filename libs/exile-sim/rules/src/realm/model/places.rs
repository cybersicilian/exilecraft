//! The places the history made.

use crate::codec::Keyed;
use crate::realm::event::Cause;
use crate::realm::ids::{CultureId, HouseId, LandId, SiteId};
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum SiteKind {
    /// A founding house's seat.
    Seat,
    /// A settlement founded in the history.
    Hamlet,
    /// Workings on the ore body a settlement stands at.
    Mine,
    /// Where a siege was fought, at the crossing the attacker came in by.
    Battlefield,
    /// A house's crypt by its seat.
    Tomb,
    /// A tower over a crossing held against a siege.
    Watchtower,
    /// A landless order's house.
    OrderHouse,
    /// A road between two settlements whose towns trade.
    Road,
    /// A road's bridge, where the crossing between the lands is one.
    Bridge,
    /// Where a house that died out with no heir sealed its heirlooms.
    Vault,
    /// A people's holy place.
    Shrine,
    /// The camp of a house driven from the town it built.
    Camp,
    /// A beast's lair.
    Lair,
}

impl SiteKind {
    /// Whether two houses' sites of this kind at one place are two sites (crypts) or one (a tower).
    pub fn per_house(self) -> bool {
        matches!(self, Self::Tomb | Self::Vault | Self::Camp)
    }

    /// Whether its people give it a name.
    pub fn named(self) -> bool {
        matches!(self, Self::Seat | Self::Hamlet | Self::OrderHouse | Self::Shrine)
    }

    /// A seat or hamlet.
    pub fn settlement(self) -> bool {
        matches!(self, Self::Seat | Self::Hamlet)
    }
}

/// A name a site bore: the people who gave it and when. Readers spell it from the world seed and its place.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SiteName {
    pub people: CultureId,
    pub turn: i32,
}

/// How a site fell.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum How {
    /// Sacked and burnt to the ground.
    Razed,
    /// An exiles' camp left when its house holds land again or dies out.
    Abandoned,
    /// Ravaged by a beast.
    Ravaged,
    /// A lair whose beast was slain.
    Cleared,
}

/// The event that ended a site, and how.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Fall {
    pub by: Cause,
    pub how: How,
}

/// A place the history made: what it is, the land and where in it, who built it, the event that made it and, once it
/// falls, the one that ended it. A road or bridge runs from `land` to `to`.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Site {
    pub id: SiteId,
    pub kind: SiteKind,
    pub land: LandId,
    pub to: Option<LandId>,
    pub slot: Option<i32>,
    pub feature: Option<i32>,
    pub builder: CultureId,
    pub house: Option<HouseId>,
    pub made: Cause,
    pub fell: Option<Fall>,
    pub names: Vec<SiteName>,
}

impl Site {
    pub fn standing(&self) -> bool {
        self.fell.is_none()
    }

    /// A seat or hamlet.
    pub fn settlement(&self) -> bool {
        self.kind.settlement()
    }

    /// A settlement that stands.
    pub fn lived_in(&self) -> bool {
        self.settlement() && self.standing()
    }

    /// Where a land's events happen when they have no closer place: a standing settlement, else a standing order's
    /// house, else a settlement's ruin. Lower is likelier; None is never.
    pub fn dwelling(&self) -> Option<i32> {
        match (self.settlement(), self.standing()) {
            (true, true) => Some(0),
            (true, false) => Some(2),
            (false, true) if self.kind == SiteKind::OrderHouse => Some(1),
            _ => None,
        }
    }

    /// The people whose name for it is current: the last to name it, else its builder.
    pub fn namer(&self) -> &CultureId {
        self.names.last().map_or(&self.builder, |n| &n.people)
    }
}

impl Keyed for Site {
    type Key = SiteId;

    fn key(&self) -> SiteId {
        self.id
    }
}

/// A site before it is made. Two plans for the same kind, land and feature (and house, for kinds dug per house) are
/// one place: a second battle at a ford returns to its battlefield.
#[derive(Debug, Clone)]
pub struct Plan {
    pub kind: SiteKind,
    pub land: LandId,
    pub to: Option<LandId>,
    pub slot: Option<i32>,
    pub feature: Option<i32>,
    pub builder: CultureId,
    pub house: Option<HouseId>,
}

impl Plan {
    pub fn new(
        kind: SiteKind,
        land: LandId,
        slot: Option<i32>,
        feature: Option<i32>,
        builder: CultureId,
        house: Option<HouseId>,
    ) -> Self {
        Self { kind, land, to: None, slot, feature, builder, house }
    }

    /// The site, named by its builder in the season it was made when its kind is named.
    pub fn make(&self, id: SiteId, made: Cause) -> Site {
        let names = match self.kind.named() {
            true => vec![SiteName { people: self.builder.clone(), turn: made.turn }],
            false => vec![],
        };
        Site {
            id,
            kind: self.kind,
            land: self.land,
            to: self.to,
            slot: self.slot,
            feature: self.feature,
            builder: self.builder.clone(),
            house: self.house,
            made,
            fell: None,
            names,
        }
    }

    pub fn is(&self, s: &Site) -> bool {
        s.kind == self.kind
            && s.land == self.land
            && s.to == self.to
            && s.feature == self.feature
            && (!self.kind.per_house() || s.house == self.house)
    }
}
