//! Typed ids over dense ints. One counter (`RealmState::next_id`) hands out every realm id and every event id; lands
//! and towns come from the world.

use serde::{Deserialize, Serialize};
use std::sync::Arc;

macro_rules! ids {
    ($($(#[$doc:meta])* $name:ident),* $(,)?) => {$(
        $(#[$doc])*
        #[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash, Serialize, Deserialize)]
        pub struct $name {
            pub v: i32,
        }

        impl $name {
            pub const fn new(v: i32) -> Self {
                Self { v }
            }

            /// As a dice subject or an event's figure.
            pub fn l(self) -> i64 {
                i64::from(self.v)
            }
        }
    )*};
}

ids! {
    HouseId,
    PersonId,
    HoldingId,
    WarId,
    ArtifactId,
    GrudgeId,
    /// A place the history made.
    SiteId,
    /// A beast the history knows.
    BeastId,
    /// A figure's secret design on another house.
    PlotId,
    /// A world region; [`LandId::NONE`] for events that happen nowhere in particular.
    LandId,
    /// A settlement.
    TownId,
}

impl LandId {
    pub const NONE: LandId = LandId::new(-1);
}

/// A people's data key.
#[derive(Debug, Clone, PartialEq, Eq, PartialOrd, Ord, Hash, Serialize, Deserialize)]
pub struct CultureId {
    pub v: Arc<str>,
}

impl CultureId {
    pub fn new(v: &str) -> Self {
        Self { v: v.into() }
    }
}
