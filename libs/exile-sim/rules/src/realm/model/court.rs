//! Players in the records (docs/plans/ck3-layer.md): which person stands for a player's character, and which house for
//! a players' company.

use crate::codec::Keyed;
use crate::realm::ids::{HouseId, PersonId};
use serde::{Deserialize, Serialize};

/// A player's character and the person who stands for them, so they hold titles, wed, inherit, plot and are plotted on
/// by the same rules as anyone. `character` is the game's character id, the only player detail that leaves the server.
/// A seated person never dies of age, plague, flood or a starfall.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Seat {
    pub character: String,
    pub person: PersonId,
}

impl Keyed for Seat {
    type Key = String;

    fn key(&self) -> String {
        self.character.clone()
    }
}

/// The game's company (a players' house, or `c:` and a character id for someone alone) and the house for it.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct CompanyHouse {
    pub company: String,
    pub house: HouseId,
}

impl Keyed for CompanyHouse {
    type Key = String;

    fn key(&self) -> String {
        self.company.clone()
    }
}
