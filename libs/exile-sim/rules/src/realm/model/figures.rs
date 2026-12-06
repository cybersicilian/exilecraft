//! Who and what the history is about: houses, people, the long dead, heirlooms and beasts.

use crate::codec::Keyed;
use crate::realm::event::Cause;
use crate::realm::ids::{ArtifactId, BeastId, CultureId, HouseId, LandId, PersonId, SiteId};
use crate::realm::people::TraitTag;
use serde::{Deserialize, Serialize};
use std::collections::BTreeSet;

/// A family that holds (or once held) titles. Houses are never removed; an ended house keeps its row.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct House {
    pub id: HouseId,
    pub culture: CultureId,
    pub name_key: String,
    pub banner_seed: i64,
    pub player: bool,
    pub founded_turn: i32,
    pub ended_turn: i32,
}

impl House {
    pub fn living(&self) -> bool {
        self.ended_turn == 0
    }
}

impl Keyed for House {
    type Key = HouseId;

    fn key(&self) -> HouseId {
        self.id
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Sex {
    Female,
    Male,
}

/// A named member of a house. `given` is the entry picked from its people's names at birth; `ordinal` is which bearer
/// of that name in the house this is. Ages count in turns; `died_turn` 0 means living.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Person {
    pub id: PersonId,
    pub house: HouseId,
    pub given: String,
    pub ordinal: i32,
    pub born_turn: i32,
    pub died_turn: i32,
    pub sex: Sex,
    pub mother: Option<PersonId>,
    pub father: Option<PersonId>,
    pub spouse: Option<PersonId>,
    pub traits: BTreeSet<TraitTag>,
    pub deeds: Vec<String>,
    pub epithet_key: Option<String>,
}

impl Person {
    pub fn alive(&self) -> bool {
        self.died_turn == 0
    }

    pub fn age(&self, turn: i32) -> i32 {
        turn - self.born_turn
    }

    pub fn has(&self, t: TraitTag) -> bool {
        self.traits.contains(&t)
    }

    pub fn deed_count(&self, deed: &str) -> i32 {
        self.deeds.iter().filter(|d| *d == deed).count() as i32
    }

    /// The same person, now of another house (a player's character changing company).
    pub fn in_house(&self, h: HouseId) -> Person {
        Person { house: h, ..self.clone() }
    }

    /// Eldest first; the key every choice among kin sorts by.
    pub fn eldest(&self) -> (i32, PersonId) {
        (self.born_turn, self.id)
    }
}

impl Keyed for Person {
    type Key = PersonId;

    fn key(&self) -> PersonId {
        self.id
    }
}

/// A long-dead person folded down to the bones of a family tree.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Lineage {
    pub id: PersonId,
    pub house: HouseId,
    pub given: String,
    pub ordinal: i32,
    pub born_turn: i32,
    pub died_turn: i32,
    pub parent: Option<PersonId>,
}

impl Keyed for Lineage {
    type Key = PersonId;

    fn key(&self) -> PersonId {
        self.id
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ArtifactForm {
    Crown,
    Blade,
    Banner,
    Ring,
    Relic,
}

/// A made thing with a life: who made it, who holds it, where it was lost, and every event that moved it.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Artifact {
    pub id: ArtifactId,
    pub form: ArtifactForm,
    pub material_tag: String,
    pub maker: PersonId,
    pub holder: Option<HouseId>,
    pub lost_at: Option<LandId>,
    pub lost_in: Option<SiteId>,
    pub life: Vec<Cause>,
}

impl Keyed for Artifact {
    type Key = ArtifactId;

    fn key(&self) -> ArtifactId {
        self.id
    }
}

/// The hero who killed a beast, and the event.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Slain {
    pub by: PersonId,
    pub cause: Cause,
}

/// A beast the history knows: its kind, its land and lair, when it woke, the people who named it, the houses it
/// wronged and, once a hero kills it, who and when. One never slain lives on at its lair.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Beast {
    pub id: BeastId,
    pub kind: String,
    pub land: LandId,
    pub lair: SiteId,
    pub woke: i32,
    pub namer: Option<CultureId>,
    pub wronged: BTreeSet<HouseId>,
    pub slain: Option<Slain>,
}

impl Beast {
    /// The builder of a lair: no people built it.
    pub fn wild() -> CultureId {
        CultureId::new("wild")
    }

    pub fn alive(&self) -> bool {
        self.slain.is_none()
    }
}

impl Keyed for Beast {
    type Key = BeastId;

    fn key(&self) -> BeastId {
        self.id
    }
}
