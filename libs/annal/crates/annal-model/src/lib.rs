//! Tier 2, the world-record model. So far the derived indexes ([`index`]): what the log says, arranged so a
//! question about one entity, one kind of event, one stretch of time or one cause opens a handful of chunks
//! instead of the whole history. An index is derived: it can always be thrown away and rebuilt from the log.
//! [`schema`] names the kinds of event and their roles, and brings old payloads up to each kind's current shape as
//! they are read.
#![forbid(unsafe_code)]

pub mod index;
pub mod schema;

pub use index::{why, Index};
pub use schema::{Kind, Read, Schema, SchemaError, Upcast};
