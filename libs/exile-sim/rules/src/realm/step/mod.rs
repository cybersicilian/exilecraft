//! The season's steps, in their fixed order. Each runs against a frozen state and emits its events into the context.

mod beasts;
mod claims;
mod court;
mod ctx;
mod founding;
mod heirs;
mod making;
mod matchmaking;
mod opinion;
mod peace;
mod places;
mod plots;
mod purses;
mod relate;
mod siege;
mod succession;
pub mod telling;
mod tithe;
mod titles;
mod unrest;
mod vitals;
mod wars;

pub use ctx::Ctx;
pub use purses::Purses;

/// The order is part of the rules: a step's place is its salt in every roll.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Step {
    Vitals,
    Plots,
    Tithe,
    Opinion,
    Relate,
    Succession,
    Unrest,
    Matchmaking,
    Claims,
    Wars,
    Beasts,
    Titles,
    Founding,
    Making,
    Places,
    Telling,
    Court,
}

impl Step {
    pub const ALL: [Step; 17] = [
        Self::Vitals,
        Self::Plots,
        Self::Tithe,
        Self::Opinion,
        Self::Relate,
        Self::Succession,
        Self::Unrest,
        Self::Matchmaking,
        Self::Claims,
        Self::Wars,
        Self::Beasts,
        Self::Titles,
        Self::Founding,
        Self::Making,
        Self::Places,
        Self::Telling,
        Self::Court,
    ];

    pub fn run(self, x: &mut Ctx) {
        match self {
            Self::Vitals => vitals::run(x),
            Self::Plots => plots::run(x),
            Self::Tithe => tithe::run(x),
            Self::Opinion => opinion::run(x),
            Self::Relate => relate::run(x),
            Self::Succession => succession::run(x),
            Self::Unrest => unrest::run(x),
            Self::Matchmaking => matchmaking::run(x),
            Self::Claims => claims::run(x),
            Self::Wars => wars::run(x),
            Self::Beasts => beasts::run(x),
            Self::Titles => titles::run(x),
            Self::Founding => founding::run(x),
            Self::Making => making::run(x),
            Self::Places => places::run(x),
            Self::Telling => telling::run(x),
            Self::Court => court::run(x),
        }
    }
}
