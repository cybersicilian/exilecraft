//! The realms: who holds what land, who wed, plotted, fought and died, and what the history left in the world
//! (docs/realms.md, docs/lore-generation.md). [`turn::run`] is one season; [`history::run`] is the deep past.

pub mod calc;
pub mod config;
pub mod event;
pub mod history;
pub mod ids;
pub mod index;
mod ledger;
pub mod model;
pub mod people;
mod relations;
pub mod step;
pub mod turn;
pub mod world;

/// The realm records' schema version.
pub const VERSION: i32 = 6;
