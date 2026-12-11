//! Manifold core: a factory line nobody is near, as any automation game could hand it over. A line is **stores**
//! (what one place holds of one good, in whole units: items, millibuckets, joules) and **stages** (one component as
//! it was measured running: so much a tick out of some stores, so much a tick into others). Fractions are carried at
//! the stage's edges, never in a store, and every flow of a stage moves its rate times the same ticks run, so a stage
//! that moves a good at one rate in and out neither creates nor loses any of it.
//!
//! Fidelities (the paper's Table 5): **F1 measured** steps every 20 ticks, limited by inputs and room
//! ([`Line::advance`]); **F2 next-event** jumps over stretches where nothing changes and lands on exactly F1's
//! state ([`Line::advance_by_events`]). F0 (live, in the game) is the game's own; F3 (steady state) comes with the
//! ledger coupling: [`steady`] solves it exactly in rationals by a linear programme.
//!
//! [`belt`] is the conveyor: stacks in transit between two stores, a gap apart, with their own conservation.
//!
//! [`link`] joins stores of one good that level out: fluid segments and power networks.
//!
//! [`adapter`] is the record a game fills in, in its own names, to hand a line over and read it back.
//!
//! [`handover`] is the protocol that moves a line between the game and the engine with one owner at a time.
//!
//! Depends on `annal-det` alone: fixed point and seeded draws. No ledger, no game, no host.
#![forbid(unsafe_code)]

pub mod adapter;
pub mod belt;
pub mod event;
pub mod handover;
pub mod line;
pub mod link;
pub mod sample;
pub mod steady;
pub mod vectors;

pub use belt::{Belt, Draw, Lane, Parcel};
pub use line::{Flow, Line, LineError, Stage, Store, STEP_TICKS};
pub use link::{Link, Medium};
pub use adapter::{AdaptError, Record};
