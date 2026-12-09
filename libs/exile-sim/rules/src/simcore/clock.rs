//! The one clock model every system in the database follows (docs/spacetime.md § The sim core). A world's time runs
//! at the game's pace, 20 ticks a real second, whether or not anyone is playing (Ian, 2026-12-05: "time should
//! progress (as should seasons) even when players aren't around"). The game's heartbeats only move it forward
//! further (a night slept through, `/time set` ahead); a beat behind the world's time is a game that was off and
//! catches up to the world, never the world going back. What runs on that time (a slice of townsfolk steps, a factory
//! line, a dawn, a season) is a [`Cadence`] over it, so each system asks the same question, "which of my boundaries
//! did this stretch of time cross?", and gets the same answer however the stretch was cut up.

/// Game ticks a second, and in a day (Minecraft's).
pub const TICKS_PER_SECOND: i64 = 20;
pub const DAY_TICKS: i64 = 24_000;

/// How a world's simulated time follows the game's.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Pace {
    /// Simulated time moves in whole slices of this many ticks.
    pub slice: i64,
    /// How long the clock runs on from the game's last heartbeat before the world stands still; `None` runs on for
    /// good, so the world goes on while the game is off.
    pub heartbeat_ms: Option<i64>,
    /// Most ticks one run catches up (a night slept through, a server back from a pause); the rest follows next run.
    pub catch_up: i64,
    /// A step back in the game's time larger than this is a time change (`/time set`), not drift: the clock jumps.
    pub warp: i64,
}

/// What a run of the clock does with a world.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Move {
    /// Nothing: the game is quiet, or less than a slice has passed.
    Stand,
    /// The game's time went back (a clock that freezes only): simulated time is set to this slice boundary, and
    /// nothing runs.
    Jump(i64),
    /// Run the world from where it is to this time (a slice boundary).
    Run(i64),
}

impl Pace {
    /// The economy's pace: slices of 100 ticks (five seconds), running on unattended, two days of catch-up a run.
    pub const ECONOMY: Pace = Pace { slice: 100, heartbeat_ms: None, catch_up: 2 * DAY_TICKS, warp: 1_200 };
    /// A clock that stands still a minute after the game goes quiet (the economy's until 2026-12-05).
    pub const FOLLOWING: Pace = Pace { heartbeat_ms: Some(60_000), ..Pace::ECONOMY };

    /// Whether the world goes on while the game is away.
    pub fn unattended(&self) -> bool {
        self.heartbeat_ms.is_none()
    }

    /// The slice boundary at or before `t`.
    pub fn align(&self, t: i64) -> i64 {
        t.div_euclid(self.slice) * self.slice
    }

    /// The world's time now: its last heartbeat run on at the game's pace, or none once a following clock's game
    /// has gone quiet.
    pub fn now(&self, beat_time: i64, since_ms: i64) -> Option<i64> {
        let since = since_ms.max(0);
        self.heartbeat_ms.is_none_or(|grace| since <= grace).then(|| beat_time + since * TICKS_PER_SECOND / 1_000)
    }

    /// The time to keep as the last heartbeat when the game reports `reported`, the kept one being `beat_time`,
    /// `since_ms` ago. An unattended clock never goes back: a game behind it was off, and catches up to it.
    pub fn beat(&self, beat_time: i64, since_ms: i64, reported: i64) -> i64 {
        match self.now(beat_time, since_ms) {
            Some(running) if self.unattended() => reported.max(running),
            _ => reported,
        }
    }

    /// What to do with a world whose simulated time is `at`, the game's time being `now`.
    pub fn next(&self, at: i64, now: Option<i64>) -> Move {
        let Some(now) = now else { return Move::Stand };
        if now < at - self.warp {
            return if self.unattended() { Move::Stand } else { Move::Jump(self.align(now)) };
        }
        let to = self.align(now.min(at + self.catch_up));
        if to < at + self.slice { Move::Stand } else { Move::Run(to) }
    }
}

/// A recurring moment on the clock: every `every` ticks, `phase` ticks after each multiple (dawn is `every` =
/// [`DAY_TICKS`], `phase` = 0).
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Cadence {
    pub every: i64,
    pub phase: i64,
}

impl Cadence {
    pub const fn new(every: i64, phase: i64) -> Cadence {
        Cadence { every, phase }
    }

    /// The moments in `(from, to]`, in order. Cutting the stretch anywhere gives the same moments, each once.
    pub fn crossed(&self, from: i64, to: i64) -> impl Iterator<Item = i64> + use<> {
        let (every, phase) = (self.every.max(1), self.phase);
        let first = (from - phase).div_euclid(every) + 1;
        let last = (to - phase).div_euclid(every);
        (first..=last).map(move |k| k * every + phase)
    }

    /// The index of the moment at or before `t` (day number, season number).
    pub fn index(&self, t: i64) -> i64 {
        (t - self.phase).div_euclid(self.every.max(1))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const P: Pace = Pace::FOLLOWING;
    const U: Pace = Pace::ECONOMY;

    #[test]
    fn a_following_clocks_quiet_game_stands_still() {
        assert_eq!(P.now(5_000, 60_001), None);
        assert_eq!(P.next(5_000, None), Move::Stand);
        assert_eq!(P.now(5_000, 10_000), Some(5_200), "ten seconds at twenty ticks a second");
    }

    #[test]
    fn the_world_goes_on_while_nobody_plays() {
        let two_days_off = 2 * 24 * 3_600 * 1_000;
        let now = U.now(5_000, two_days_off).expect("an unattended clock never stops");
        assert_eq!(now, 5_000 + 2 * 24 * 3_600 * TICKS_PER_SECOND, "a Minecraft day every twenty real minutes");
        assert_eq!(U.next(5_000, Some(now)), Move::Run(5_000 + 2 * DAY_TICKS), "caught up two days a run");
    }

    #[test]
    fn a_game_back_from_being_off_catches_up_and_the_world_never_goes_back() {
        let hour = 3_600 * 1_000;
        let running = U.now(5_000, hour).unwrap();
        assert_eq!(U.beat(5_000, hour, 5_100), running, "the game's old time is behind: the world keeps its own");
        assert_eq!(U.beat(5_000, hour, running + 12_000), running + 12_000, "a night slept through moves it on");
        assert_eq!(U.next(running, Some(1_234)), Move::Stand, "never back");
        assert_eq!(P.beat(5_000, hour, 5_100), 5_100, "a following clock takes the game's word");
    }

    #[test]
    fn less_than_a_slice_waits_and_more_runs_to_a_boundary() {
        assert_eq!(P.next(1_000, Some(1_099)), Move::Stand);
        assert_eq!(P.next(1_000, Some(1_250)), Move::Run(1_200));
    }

    #[test]
    fn catch_up_is_capped_and_the_rest_follows() {
        assert_eq!(P.next(0, Some(10 * DAY_TICKS)), Move::Run(2 * DAY_TICKS));
        assert_eq!(P.next(2 * DAY_TICKS, Some(10 * DAY_TICKS)), Move::Run(4 * DAY_TICKS));
    }

    #[test]
    fn a_following_clock_jumps_back_with_the_game_but_not_for_drift() {
        assert_eq!(P.next(50_000, Some(49_000)), Move::Stand, "a beat a little behind is drift");
        assert_eq!(P.next(50_000, Some(1_234)), Move::Jump(1_200));
    }

    #[test]
    fn cadences_cross_each_moment_once_however_time_is_cut() {
        let dawn = Cadence::new(DAY_TICKS, 0);
        let whole: Vec<i64> = dawn.crossed(-1, 3 * DAY_TICKS).collect();
        assert_eq!(whole, vec![0, DAY_TICKS, 2 * DAY_TICKS, 3 * DAY_TICKS]);
        let mut cut = vec![];
        let mut at = -1;
        for to in [7, 23_999, 24_000, 50_000, 3 * DAY_TICKS] {
            cut.extend(dawn.crossed(at, to));
            at = to;
        }
        assert_eq!(cut, whole);
        let noon = Cadence::new(DAY_TICKS, 6_000);
        assert_eq!(noon.crossed(0, DAY_TICKS).collect::<Vec<_>>(), vec![6_000]);
        assert_eq!(noon.index(5_999), -1);
        assert_eq!(noon.index(6_000), 0);
    }
}
