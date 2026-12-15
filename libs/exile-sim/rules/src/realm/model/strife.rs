//! What stands between houses: claims, grudges, pacts and wars.

use crate::codec::Keyed;
use crate::realm::event::Cause;
use crate::realm::ids::{GrudgeId, HoldingId, HouseId, PersonId, TownId, WarId};
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ClaimKind {
    Blood,
    Marriage,
    Lost,
    DeJure,
    /// Worked up by a player house's FABRICATE order.
    Forged,
    /// A protector's right against a realm that refused it tribute or stopped paying (#1917).
    Tribute,
}

/// A house's remembered right to a holding: a reason for war. Strength 1..3.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Claim {
    pub house: HouseId,
    pub on: HoldingId,
    pub kind: ClaimKind,
    pub strength: i32,
    pub since_turn: i32,
    pub cause: Cause,
}

impl Keyed for Claim {
    type Key = (HouseId, HoldingId, ClaimKind);

    fn key(&self) -> Self::Key {
        (self.house, self.on, self.kind)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum GrudgeTag {
    Taxed,
    BledInWar,
    DisputedHeir,
    Sacked,
    Betrayed,
    KinSlain,
}

/// A house's grievance against another. Heat 0..100; it passes to the heir.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Grudge {
    pub id: GrudgeId,
    pub holder: HouseId,
    pub against: HouseId,
    pub tag: GrudgeTag,
    pub heat: i32,
    pub wronged: Option<PersonId>,
    pub since_turn: i32,
    pub cause: Cause,
}

impl Keyed for Grudge {
    type Key = GrudgeId;

    fn key(&self) -> GrudgeId {
        self.id
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum PactKind {
    Alliance,
    Truce,
    /// Open roads between two realms (#1916).
    Trade,
    /// One house renders a share of its seat's income each season for the other's protection (#1917).
    Tribute,
    /// What a gift leaves between two houses (#1918).
    Goodwill,
}

/// A standing arrangement between two houses, `a` before `b`, until a turn. Only a tribute names its `payer`, which
/// is left off the wire for the rest, as the Java does.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Pact {
    pub a: HouseId,
    pub b: HouseId,
    pub kind: PactKind,
    pub until_turn: i32,
    pub marriage: bool,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub payer: Option<HouseId>,
}

impl Pact {
    /// A pact with no payer: every kind but a tribute.
    pub fn new(x: HouseId, y: HouseId, kind: PactKind, until_turn: i32, marriage: bool) -> Self {
        let (a, b, _) = Self::key_of(x, y, kind);
        Self { a, b, kind, until_turn, marriage, payer: None }
    }

    /// A tribute: `payer` renders to `protector`, who defends it.
    pub fn tribute(payer: HouseId, protector: HouseId, until_turn: i32) -> Self {
        Self { payer: Some(payer), ..Self::new(payer, protector, PactKind::Tribute, until_turn, false) }
    }

    /// The house a tribute is rendered to; none for every other pact.
    pub fn protector(&self) -> Option<HouseId> {
        self.payer.and_then(|p| self.other(p))
    }

    pub fn key_of(x: HouseId, y: HouseId, kind: PactKind) -> (HouseId, HouseId, PactKind) {
        (x.min(y), x.max(y), kind)
    }

    /// The other house, when `h` is party to it.
    pub fn other(&self, h: HouseId) -> Option<HouseId> {
        match h {
            _ if h == self.a => Some(self.b),
            _ if h == self.b => Some(self.a),
            _ => None,
        }
    }
}

impl Keyed for Pact {
    type Key = (HouseId, HouseId, PactKind);

    fn key(&self) -> Self::Key {
        (self.a, self.b, self.kind)
    }
}

/// A siege raised near players, fought on-screen; it settles off-screen at the deadline if nobody fights it.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PendingSiege {
    pub war: WarId,
    pub town: TownId,
    pub raised_turn: i32,
    pub deadline_turn: i32,
}

impl Keyed for PendingSiege {
    type Key = (WarId, TownId);

    fn key(&self) -> Self::Key {
        (self.war, self.town)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Casus {
    Claim,
    Contest,
    Revolt,
    Conquest,
    Hostility,
}

/// A war between two houses over one goal holding. Score -100..100; positive favours the attacker.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct War {
    pub id: WarId,
    pub attacker: HouseId,
    pub defender: HouseId,
    pub allies_a: Vec<HouseId>,
    pub allies_d: Vec<HouseId>,
    pub casus: Casus,
    pub goal: HoldingId,
    pub score: i32,
    pub start_turn: i32,
    pub levy_start_a: i32,
    pub levy_start_d: i32,
    pub cause: Cause,
}

impl War {
    pub fn attacks(&self, h: HouseId) -> bool {
        self.attacker == h || self.allies_a.contains(&h)
    }

    pub fn defends(&self, h: HouseId) -> bool {
        self.defender == h || self.allies_d.contains(&h)
    }

    pub fn involves(&self, h: HouseId) -> bool {
        self.attacks(h) || self.defends(h)
    }
}

impl Keyed for War {
    type Key = WarId;

    fn key(&self) -> WarId {
        self.id
    }
}
