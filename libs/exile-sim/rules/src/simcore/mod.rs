//! The sim core (docs/spacetime.md § The sim core): what every system the database runs shares, whatever its rules.
//!
//! - [`clock`]: one model of how a world's simulated time follows the game's, and of cadences on it.
//! - [`calendar`]: the reckoning the realm's seasons turn on, over the economy's clock (#2322).
//! - [`harness`]: the determinism a system owes (any cut of time, a trip through rows, a second run), as checks.
//! - [`contract`]: the boundary with the game as data: its version and every system, its driver and its rows.
//! - [`realm_towns`]: the first system moved into the core: realm seasons on the economy's own towns (#1845).
//!
//! A new system joins by putting its rules in this crate as a [`harness::Stepper`] (or a pure turn), passing the
//! harness in `simcore::tests`, and adding a [`contract::System`] row; the module only maps rows and schedules it.

pub mod calendar;
pub mod clock;
pub mod contract;
pub mod harness;
pub mod realm_towns;

#[cfg(test)]
mod tests;
