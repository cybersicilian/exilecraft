//! The story director in Rust (docs/exile-ai.md, docs/spacetime.md § Phases 4, #1756), ported from `libs/exile-rules`'
//! `story` package: a history's ledger in, questlines out. [`director::plan`] finds every lead the ledger offers,
//! builds and checks each way it can be told, keeps the plan varied and wraps the strongest houses' crises in order
//! lines. Pure and seeded: the same history, seed and ties give the same plan as the Java (`tests/story.rs`).
//!
//! [`pace`] is the one pace over people's doings (the Java's `Pacing`), held to traces the Java prints (`tests/pace.rs`).
//!
//! [`adapt`] reads open questlines against the world as it changes (the Java's `Adapt`), held to the Java's
//! adaptations at the same cuts (`tests/adapt.rs`).
//!
//! [`ties`] is a player's ties and renown after an ending (the Java's `Bonds`, `Renown`, `Epithet`), held to the Java's
//! ties at the same cuts (`tests/ties.rs`).
//!
//! Not ported yet: events and letters (`Storyteller`, `Happenings`, `Circle`, and the event finders that read ties:
//! `Rivalries`, `Passings`, `Echoes`), delves and the facts' wording. The Java is still the truth for those.

pub mod adapt;
mod arcs;
mod build;
pub mod checks;
pub mod director;
mod hooks;
mod intrigues;
mod legacies;
pub mod pace;
pub mod past;
pub mod model;
mod places;
pub mod refs;
mod tellings;
pub mod ties;
pub mod variety;
pub mod world;

pub use director::{Choices, Config, Plan, Seeded, plan, plan_for};
pub use model::*;
pub use refs::Ref;
pub use variety::{Memory, Signature};
pub use world::StoryWorld;
