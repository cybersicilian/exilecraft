//! A figure's secret design on another house.

use crate::codec::Keyed;
use crate::realm::event::Cause;
use crate::realm::ids::{ArtifactId, HouseId, PersonId, PlotId};
use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum PlotKind {
    Murder,
    Theft,
    /// An heir taken to be raised as a ward in the plotter's house (#2315).
    Abduct,
}

/// Blades on the road or at the gate, poison at a feast, a knife in the night, a thief's hand.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Method {
    Blades,
    Poison,
    Knife,
    Hand,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Motive {
    Grudge,
    Claim,
    Heirloom,
}

/// What warns a player: a friend's letter, a rumour, a stranger watching the house, a taster taken ill.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Sign {
    WarningLetter,
    Rumour,
    Watcher,
    TasterIll,
}

/// How a plot comes to light.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Exposure {
    Rumour,
    LetterTaken,
    Confession,
    Caught,
}

/// A plot hatches from a motive the ledger holds, ripens at `ripe_turn`, and strikes unless it is found first. One
/// that struck and was never found stays as a secret while its plotter lives. A plot on a player's house signs first,
/// a season ahead at least, and its strike is the play side's to stage.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Plot {
    pub id: PlotId,
    pub kind: PlotKind,
    pub method: Method,
    pub motive: Motive,
    pub plotter: PersonId,
    pub house: HouseId,
    pub against: HouseId,
    /// Who a murder is for, or the heir an abduction takes.
    pub victim: Option<PersonId>,
    /// What a theft takes.
    pub prize: Option<ArtifactId>,
    pub start_turn: i32,
    pub ripe_turn: i32,
    pub sign: Option<Sign>,
    /// The season the sign came (0: none yet).
    pub sign_turn: i32,
    /// The season it struck (0: not yet).
    pub struck_turn: i32,
    /// The fact behind the motive.
    pub cause: Cause,
}

impl Plot {
    pub fn struck(&self) -> bool {
        self.struck_turn > 0
    }

    pub fn signed(&self) -> bool {
        self.sign.is_some()
    }
}

impl Sign {
    /// How a sign, followed up, brings its plot to light (the expose order, #2315): a friend's letter names the
    /// hireling's letter, a rumour is traced, a watcher is caught, an ill taster's cook confesses.
    pub fn exposure(self) -> Exposure {
        match self {
            Self::WarningLetter => Exposure::LetterTaken,
            Self::Rumour => Exposure::Rumour,
            Self::Watcher => Exposure::Caught,
            Self::TasterIll => Exposure::Confession,
        }
    }
}

impl Method {
    /// The sign that suits the method: poison shows in a taster, a knife in a watcher, blades in talk.
    pub fn sign(self, friend_near: bool) -> Sign {
        match self {
            _ if friend_near => Sign::WarningLetter,
            Self::Poison => Sign::TasterIll,
            Self::Knife | Self::Hand => Sign::Watcher,
            Self::Blades => Sign::Rumour,
        }
    }
}

impl Keyed for Plot {
    type Key = PlotId;

    fn key(&self) -> PlotId {
        self.id
    }
}
