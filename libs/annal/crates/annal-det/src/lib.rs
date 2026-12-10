//! Annal tier 1, the deterministic primitives: fixed-point numbers, exact share splitting, counter-based
//! randomness, a sorted merge, the canonical encoding and the hash. The same seed and inputs give the same bits on
//! every build, native or WebAssembly. Nothing here knows about storage, worlds or games.
#![forbid(unsafe_code)]

pub mod enc;
pub mod fixed;
pub mod hash;
pub mod merge;
pub mod rng;
pub mod share;

pub use enc::{EncError, Map, Reader, Value};
pub use fixed::Fix;
pub use hash::{Hash, Hasher};
pub use rng::Stream;
