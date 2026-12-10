//! Tier 2, the world-record model. So far the derived indexes ([`index`]): what the log says, arranged so a
//! question about one entity, one kind of event, one stretch of time or one cause opens a handful of chunks
//! instead of the whole history. An index is derived: it can always be thrown away and rebuilt from the log.
#![forbid(unsafe_code)]

pub mod index;

pub use index::{why, Index};
