//! The one pace over people's doings (docs/exile-ai.md § The pace, #1718), ported from the Java's `story.Pacing` and
//! `Tension`: rise, peak, rest, as RimWorld's storyteller keeps it, over one [`Tension`] per place. Raid bands,
//! invasions, plots' strikes and trouble events ask before they start, and before any herald or sign is given. The pace
//! only says "not yet": it never adds, picks or cancels a threat, and storms and beasts are counted but never held.
//! Pure and deterministic; `tests/pace.rs` holds it to the traces the Java prints (`PaceGolden`).

use serde::{Deserialize, Serialize};

/// Something loud that befell a place. The pace times what people do; what the world does it only counts.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Blow {
    Raid,
    Invasion,
    Plot,
    Beast,
    Disaster,
}

impl Blow {
    pub const ALL: &'static [Blow] = &[Blow::Raid, Blow::Invasion, Blow::Plot, Blow::Beast, Blow::Disaster];

    /// People's doing, so the pace may hold it; a beast's raid or a storm comes when it comes.
    pub fn people(self) -> bool {
        matches!(self, Blow::Raid | Blow::Invasion | Blow::Plot)
    }

    /// The Java's `name()`, which the key of a blow is made from.
    pub fn name(self) -> &'static str {
        match self {
            Blow::Raid => "RAID",
            Blow::Invasion => "INVASION",
            Blow::Plot => "PLOT",
            Blow::Beast => "BEAST",
            Blow::Disaster => "DISASTER",
        }
    }
}

/// How an event lands on the one it comes to: only the last two wait for a rest to end.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Tone {
    Kindness,
    News,
    Trouble,
    Threat,
}

impl Tone {
    pub const ALL: &'static [Tone] = &[Tone::Kindness, Tone::News, Tone::Trouble, Tone::Threat];
}

/// Before any day was counted (the Java's `Long.MIN_VALUE`).
pub const NO_DAY: i64 = i64::MIN;

/// Below this a hurt is healed (rounding).
const HEALED: f64 = 1e-9;

/// What a place (a town, or a party on the road) remembers of its loud moments; [`Pacing`] reads and changes it.
/// Days are *seen days*: they count only while a player is near.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Tension {
    /// Seen days so far.
    pub seen: i32,
    /// The world day last counted, so a day counts once.
    pub last_day: i64,
    /// The seen day the rest ends on.
    pub rest_until: i32,
    /// The seen day of the blow a second one would make a peak of, or -1.
    pub first: i32,
    /// The last blow's key, so one long trouble (a herald, its night, its end) counts once.
    pub last: String,
    /// The rest that blow earned, in seen days.
    pub last_rest: i32,
    /// How badly the place was hurt, 0 to 1.
    pub hurt: f64,
    /// Relief has been met since the hurt, so it heals faster.
    pub relieved: bool,
}

impl Tension {
    fn rest(&self, until: i32) -> Tension {
        Tension { rest_until: self.rest_until.max(until), ..self.clone() }
    }

    fn with_hurt(&self, now: f64, relieved: bool) -> Tension {
        Tension { hurt: now, relieved: relieved && now > 0.0, ..self.clone() }
    }
}

/// The pace's numbers.
#[derive(Debug, Clone, Copy, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PaceConfig {
    /// Seen days of rest after a blow; a place just met starts with one.
    pub rest: i32,
    /// Seen days of rest after a second blow within `window`.
    pub long_rest: i32,
    /// Seen days within which two blows make a peak.
    pub window: i32,
    /// What each quiet seen day past the rest adds to the odds of what wants to come.
    pub rise: f64,
    /// The most the rise adds.
    pub rise_cap: f64,
    /// The share of raid pressure a full hurt takes off.
    pub cut: f64,
    /// Seen days a full hurt takes to heal.
    pub heal_days: i32,
    /// How many times faster it heals once relief is met.
    pub relief_rate: f64,
}

impl Default for PaceConfig {
    fn default() -> Self {
        PaceConfig { rest: 5, long_rest: 10, window: 14, rise: 0.10, rise_cap: 0.5, cut: 0.5, heal_days: 14, relief_rate: 2.0 }
    }
}

/// The pace itself: every method reads a [`Tension`] and gives a new one, never changing it in place.
#[derive(Debug, Clone, Copy, Default, PartialEq)]
pub struct Pacing {
    pub config: PaceConfig,
}

impl Pacing {
    pub fn new(config: PaceConfig) -> Pacing {
        Pacing { config }
    }

    /// A place just met: it starts with a rest.
    pub fn fresh(&self) -> Tension {
        Tension {
            seen: 0,
            last_day: NO_DAY,
            rest_until: self.config.rest,
            first: -1,
            last: String::new(),
            last_rest: 0,
            hurt: 0.0,
            relieved: false,
        }
    }

    /// A player is near on world day `day`: it counts once, and a hurt heals by it.
    pub fn seen(&self, t: &Tension, day: i64) -> Tension {
        if day == t.last_day {
            return t.clone();
        }
        let rate = if t.relieved { self.config.relief_rate } else { 1.0 };
        let healed = t.hurt - rate / f64::from(self.config.heal_days);
        Tension { seen: t.seen + 1, last_day: day, ..t.clone() }
            .with_hurt(if healed < HEALED { 0.0 } else { healed }, t.relieved)
    }

    pub fn rested(&self, t: &Tension) -> bool {
        t.seen >= t.rest_until
    }

    /// Whether `blow` may start (be heralded, be signed) here now. What the world does is never held.
    pub fn may(&self, t: &Tension, blow: Blow) -> bool {
        !blow.people() || self.rested(t)
    }

    /// Whether an event of this tone may come here now: in a rest only kindness and news do.
    pub fn may_tone(&self, t: &Tension, tone: Tone) -> bool {
        match tone {
            Tone::Kindness | Tone::News => true,
            Tone::Trouble | Tone::Threat => self.rested(t),
        }
    }

    /// Whether a kindness should come before anything else: the place is still hurt.
    pub fn kindness_first(&self, t: &Tension) -> bool {
        t.hurt > 0.0
    }

    /// A blow falls (or its herald sounds, or its sign is given). The same `id` again while its rest lasts is the
    /// same trouble going on: the rest starts over, and it counts once.
    pub fn blow(&self, t: &Tension, blow: Blow, id: &str) -> Tension {
        let key = format!("{}/{id}", blow.name());
        if key == t.last && !self.rested(t) {
            return t.rest(t.seen + t.last_rest);
        }
        let peak = t.first >= 0 && t.seen - t.first <= self.config.window;
        let rest = if peak { self.config.long_rest } else { self.config.rest };
        Tension {
            rest_until: t.rest_until.max(t.seen + rest),
            first: if peak { -1 } else { t.seen },
            last: key,
            last_rest: rest,
            ..t.clone()
        }
    }

    /// `base` odds (of what already wants to come), raised by the quiet since the rest and at most `cap`.
    pub fn odds(&self, t: &Tension, base: f64, cap: f64) -> f64 {
        let quiet = f64::from((t.seen - t.rest_until).max(0));
        cap.min(base * (1.0 + self.config.rise_cap.min(self.config.rise * quiet)))
    }

    /// A hurt of `amount` (a sack is 1); it heals from the start again, unrelieved.
    pub fn hurt(&self, t: &Tension, amount: f64) -> Tension {
        t.with_hurt(1f64.min(t.hurt + amount.max(0.0)), false)
    }

    /// Relief was met: what hurt is left heals faster.
    pub fn relieved(&self, t: &Tension) -> Tension {
        t.with_hurt(t.hurt, true)
    }

    /// Raid pressure as a hurt place feels it (#1719).
    pub fn ease(&self, t: &Tension, pressure: f64) -> f64 {
        pressure * (1.0 - self.config.cut * t.hurt)
    }
}
