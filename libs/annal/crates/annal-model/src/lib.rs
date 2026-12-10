//! Tier 2, the world-record model. So far the derived indexes ([`index`]): what the log says, arranged so a
//! question about one entity, one kind of event, one stretch of time or one cause opens a handful of chunks
//! instead of the whole history. An index is derived: it can always be thrown away and rebuilt from the log.
//! [`claims`] is fact and claim: what the record says, what each holder believes, and questions with three answers.
//! [`schema`] names the kinds of event and their roles, and brings old payloads up to each kind's current shape as
//! they are read.
#![forbid(unsafe_code)]

pub mod claims;
pub mod index;
pub mod legend;
pub mod provenance;
pub mod schema;

pub use claims::{ask, believed, held, Answer, Claim, ClaimKind, ModelError, Rank};
pub use index::{why, Index};
pub use legend::{legend, Legend};
pub use provenance::{trace, verify_record, Provenance, Root, Step};
pub use schema::{Kind, Read, Schema, SchemaError, Upcast};
