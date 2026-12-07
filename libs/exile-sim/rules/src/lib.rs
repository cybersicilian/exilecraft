//! The pack's world simulation rules (docs/spacetime.md), ported from `libs/exile-rules`. Pure and deterministic:
//! a snapshot in, events out, every roll a counter hash. It knows nothing of SpacetimeDB, Minecraft, files or clocks.
#![forbid(unsafe_code)]

pub mod codec;
pub mod dice;
pub mod econ;
pub mod factory;
pub mod realm;
pub mod simcore;
pub mod story;
