//! Annal tier 1, the store: history is an append-only log of event rows. Rows gather in a write-ahead tail and are
//! sealed into immutable columnar segments, each naming the hash of the one before it. All state is a fold of the
//! log. The store keeps bytes that can be verified; it gives them no meaning (no kinds, no people, no games).
//!
//! The event row, the sealed segment and the canonical encoding are the waist: frozen at the end of U1.
#![forbid(unsafe_code)]

pub mod dir;
pub mod fault;
pub mod fixture;
pub mod limits;
pub mod log;
pub mod marks;
pub mod prolly;
pub mod retain;
pub mod row;
pub mod segment;
pub mod tail;

#[cfg(test)]
mod branch_tests;
#[cfg(test)]
mod view_tests;

pub use dir::{Dir, MemDir, Res, StoreError};
pub use log::{Draft, Followed, Log, Manifest, SegRef, Snapshot, CANON};
pub use retain::{Audit, Compaction, CULLED};
pub use row::Row;
