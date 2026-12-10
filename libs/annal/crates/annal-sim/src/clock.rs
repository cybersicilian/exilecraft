//! A world's time. It runs at the game's pace, 20 ticks a real second, whether or not anyone is playing, and never
//! goes back. What runs on that time is a [`Cadence`] over it: every system asks "which of my moments did this
//! stretch cross?" and gets the same answer however the stretch is cut up.

/// Game ticks a real second, in an in-game hour, and in an in-game day.
pub const TICKS_PER_SECOND: u64 = 20;
pub const HOUR_TICKS: u64 = 1_000;
pub const DAY_TICKS: u64 = 24_000;

/// The world's time `since_ms` of wall clock after it stood at `at`.
pub fn run_on(at: u64, since_ms: u64) -> u64 {
    let ticks = u128::from(since_ms) * u128::from(TICKS_PER_SECOND) / 1_000;
    at.saturating_add(u64::try_from(ticks).unwrap_or(u64::MAX))
}

/// A recurring moment: every `every` ticks, `phase` ticks after each multiple (dawn is every [`DAY_TICKS`], phase 0).
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Cadence {
    pub every: u64,
    pub phase: u64,
}

impl Cadence {
    pub const fn new(every: u64, phase: u64) -> Cadence {
        Cadence { every, phase }
    }

    /// The moments in `(from, to]`, in order. Cutting the stretch anywhere gives the same moments, each once.
    pub fn crossed(&self, from: u64, to: u64) -> impl Iterator<Item = u64> + use<> {
        let (every, phase) = (self.every.max(1), self.phase);
        // Moments are k * every + phase: the first past `from`, the last at or before `to`.
        let first = if from < phase { 0 } else { (from - phase) / every + 1 };
        let end = if to < phase || to <= from { first } else { ((to - phase) / every + 1).max(first) };
        (first..end).map(move |k| k * every + phase)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_second_is_twenty_ticks_and_time_never_goes_back() {
        assert_eq!(run_on(500, 1_000), 520);
        assert_eq!(run_on(500, 49), 500);
        assert_eq!(run_on(500, 0), 500);
        assert_eq!(run_on(u64::MAX - 3, 86_400_000), u64::MAX);
    }

    #[test]
    fn a_stretch_holds_its_moments_however_it_is_cut() {
        let dawn = Cadence::new(DAY_TICKS, 0);
        assert_eq!(dawn.crossed(0, 72_000).collect::<Vec<_>>(), vec![24_000, 48_000, 72_000]);
        assert_eq!(dawn.crossed(24_000, 24_000).count() + dawn.crossed(30_000, 7).count(), 0);
        let noon = Cadence::new(DAY_TICKS, 6_000);
        assert_eq!(noon.crossed(0, 30_000).collect::<Vec<_>>(), vec![6_000, 30_000]);
        for cadence in [dawn, noon, Cadence::new(7, 3), Cadence::new(1, 0)] {
            for (a, b, c) in [(0u64, 5_999, 6_000), (6_000, 6_001, 100_000), (17, 17, 90_000), (3, 4, 5)] {
                let whole: Vec<u64> = cadence.crossed(a, c).collect();
                let cut: Vec<u64> = cadence.crossed(a, b).chain(cadence.crossed(b, c)).collect();
                assert_eq!(cut, whole, "{cadence:?} over {a}..{c} cut at {b}");
                assert!(whole.iter().all(|t| *t > a && *t <= c));
            }
        }
    }
}
